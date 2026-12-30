package com.veloce.browser.sync

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.veloce.browser.BuildConfig
import com.veloce.browser.R
import com.veloce.browser.data.AppThemeMode
import com.veloce.browser.data.BookmarkEntity
import com.veloce.browser.data.BrowserSettings
import com.veloce.browser.data.FilterRuleEntity
import com.veloce.browser.data.HistoryEntity
import com.veloce.browser.data.QuickAccessEntity
import com.veloce.browser.data.SettingsRepository
import com.veloce.browser.data.TranslateLanguage
import com.veloce.browser.data.VeloceDatabase
import com.veloce.browser.util.FilterPack
import com.veloce.browser.util.FilterRuleType
import com.veloce.browser.util.SearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class CloudAccountState(
    val isSignedIn: Boolean = false,
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val statusNote: String = ""
)

/**
 * Manages Google Sign-In via Android Credential Manager + Firebase Auth, and
 * bidirectional per-user Cloud Firestore sync (database: veloce-sync-db) for
 * settings, bookmarks, normal browsing history, quick-access shortcuts, and
 * custom EasyList/uBlock filter rules.
 */
class CloudSyncManager(
    private val context: Context,
    private val database: VeloceDatabase,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        private const val TAG = "VeloceCloudSync"

        private val VALID_RULE_TYPES = FilterRuleType.entries.map { it.name }.toSet()

        internal fun docIdFor(key: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
            return digest.take(16).joinToString("") { "%02x".format(it) }
        }

        internal fun isSyncableHttpUrl(url: String): Boolean =
            url.length in 8..2048 && (url.startsWith("https://") || url.startsWith("http://"))
    }

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)
    }

    private val _accountState = MutableStateFlow(snapshotUser(auth.currentUser))
    val accountState: StateFlow<CloudAccountState> = _accountState.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _accountState.update { prev ->
            if (user == null) {
                CloudAccountState()
            } else {
                prev.copy(
                    isSignedIn = true,
                    uid = user.uid,
                    email = user.email.orEmpty(),
                    displayName = user.displayName.orEmpty().ifBlank { user.email.orEmpty() },
                    photoUrl = user.photoUrl?.toString().orEmpty()
                )
            }
        }
    }

    init {
        try {
            auth.addAuthStateListener(authListener)
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseAuth unavailable at init", e)
        }
    }

    suspend fun signInWithGoogle(activity: Activity): Result<String> {
        return try {
            val webClientId = activity.getString(R.string.default_web_client_id)
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val response = credentialManager.getCredential(activity, request)
            val googleCred = GoogleIdTokenCredential.createFrom(response.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)

            auth.signInWithCredential(firebaseCred).await()
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException("No se pudo obtener la sesión de Google"))

            _accountState.value = snapshotUser(user)
            val syncResult = syncAll()
            val welcomeName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email.orEmpty()
            syncResult.fold(
                onSuccess = { Result.success("Sesión iniciada como $welcomeName y datos sincronizados") },
                onFailure = { err ->
                    Result.success("Sesión iniciada como $welcomeName (sincronización pendiente: ${err.localizedMessage ?: "sin red"})")
                }
            )
        } catch (_: GetCredentialCancellationException) {
            Result.failure(Exception("Inicio de sesión cancelado"))
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            Result.failure(Exception("Error al iniciar sesión con Google: ${e.localizedMessage ?: "verifica tu cuenta"}"))
        }
    }

    suspend fun signOut(): Result<String> {
        return try {
            auth.signOut()
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
            }
            _accountState.value = CloudAccountState()
            Result.success("Sesión cerrada. Tus datos locales se mantienen en este dispositivo.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Full bidirectional sync: pulls remote cloud state and merges with local Room/DataStore,
     * then pushes local additions back to Firestore.
     */
    suspend fun syncAll(): Result<String> = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext Result.failure(IllegalStateException("No has iniciado sesión"))
        _accountState.update { it.copy(isSyncing = true, statusNote = "Sincronizando...") }

        try {
            val userDocRef = firestore.collection("users").document(user.uid)

            // 1. Settings & Profile
            val remoteProfile = userDocRef.get().await()
            val localSettings = settingsRepository.settingsFlow.first()
            val effectiveSettings = if (remoteProfile.exists()) {
                val restored = parseRemoteSettings(remoteProfile.data, localSettings)
                settingsRepository.applyRemoteSettings(restored)
                restored
            } else {
                localSettings
            }
            userDocRef.set(buildUserProfilePayload(user, effectiveSettings)).await()

            // 2. Bookmarks merge
            val bookmarksCol = userDocRef.collection("bookmarks")
            val remoteBookmarks = bookmarksCol.get().await()
            val localBookmarks = database.bookmarkDao().getAllOnce()
            val localBookmarkUrls = localBookmarks.map { it.url }.toMutableSet()
            var importedBookmarks = 0

            for (doc in remoteBookmarks.documents) {
                val url = doc.getString("url") ?: continue
                if (isSyncableHttpUrl(url) && localBookmarkUrls.add(url)) {
                    database.bookmarkDao().insert(
                        BookmarkEntity(
                            url = url,
                            title = doc.getString("title").orEmpty().ifBlank { url }.take(300),
                            folder = doc.getString("folder").orEmpty().ifBlank { "General" }.take(100),
                            createdAt = (doc.getLong("createdAt") ?: System.currentTimeMillis()).coerceAtLeast(0L)
                        )
                    )
                    importedBookmarks++
                }
            }
            for (bm in localBookmarks) {
                if (isSyncableHttpUrl(bm.url)) {
                    bookmarksCol.document(docIdFor(bm.url)).set(buildBookmarkPayload(bm)).await()
                }
            }

            // 3. History merge (normal browsing only, capped to latest 100 items)
            val historyCol = userDocRef.collection("history")
            val remoteHistory = historyCol.get().await()
            val localHistory = database.historyDao().getRecentOnce()
            val localHistoryUrls = localHistory.map { it.url }.toMutableSet()

            for (doc in remoteHistory.documents) {
                val url = doc.getString("url") ?: continue
                if (isSyncableHttpUrl(url) && localHistoryUrls.add(url)) {
                    database.historyDao().insert(
                        HistoryEntity(
                            url = url,
                            title = doc.getString("title").orEmpty().ifBlank { url }.take(300),
                            visitedAt = (doc.getLong("visitedAt") ?: System.currentTimeMillis()).coerceAtLeast(0L)
                        )
                    )
                }
            }
            for (item in localHistory.distinctBy { it.url }.take(100)) {
                if (isSyncableHttpUrl(item.url)) {
                    historyCol.document(docIdFor(item.url)).set(buildHistoryPayload(item)).await()
                }
            }

            // 4. Quick Access shortcuts merge
            val qaCol = userDocRef.collection("quick_access")
            val remoteQa = qaCol.get().await()
            val localQa = database.quickAccessDao().getAllOnce()
            val localQaUrls = localQa.map { it.url }.toMutableSet()

            for (doc in remoteQa.documents) {
                val url = doc.getString("url") ?: continue
                if (isSyncableHttpUrl(url) && localQaUrls.add(url)) {
                    database.quickAccessDao().insert(
                        QuickAccessEntity(
                            title = doc.getString("title").orEmpty().ifBlank { url }.take(120),
                            url = url,
                            badgeColor = doc.getLong("badgeColor") ?: 0xFF38BDF8,
                            position = (doc.getLong("position") ?: 0L).toInt().coerceIn(0, 200)
                        )
                    )
                }
            }
            for (qa in localQa) {
                if (isSyncableHttpUrl(qa.url)) {
                    qaCol.document(docIdFor(qa.url)).set(buildQuickAccessPayload(qa)).await()
                }
            }

            // 5. Custom Filter Rules merge
            val rulesCol = userDocRef.collection("filter_rules")
            val remoteRules = rulesCol.get().await()
            val localRules = database.filterRuleDao().getAllOnce()
            val localRawRules = localRules.map { it.rawRule }.toMutableSet()

            for (doc in remoteRules.documents) {
                val rawRule = doc.getString("rawRule")?.take(500) ?: continue
                val ruleType = doc.getString("ruleType") ?: continue
                val value = doc.getString("value")?.take(300) ?: continue
                if (rawRule.isNotBlank() && value.isNotBlank() && ruleType in VALID_RULE_TYPES && localRawRules.add(rawRule)) {
                    database.filterRuleDao().insert(
                        FilterRuleEntity(
                            rawRule = rawRule,
                            ruleType = ruleType,
                            value = value,
                            source = doc.getString("source").orEmpty().ifBlank { "Nube" }.take(120),
                            enabled = doc.getBoolean("enabled") ?: true,
                            createdAt = (doc.getLong("createdAt") ?: System.currentTimeMillis()).coerceAtLeast(0L)
                        )
                    )
                }
            }
            for (rule in localRules.take(200)) {
                if (rule.rawRule.isNotBlank() && rule.value.isNotBlank() && rule.ruleType in VALID_RULE_TYPES) {
                    rulesCol.document(docIdFor(rule.rawRule)).set(buildFilterRulePayload(rule)).await()
                }
            }

            val now = System.currentTimeMillis()
            _accountState.update {
                it.copy(
                    isSyncing = false,
                    lastSyncedAt = now,
                    statusNote = "Sincronizado"
                )
            }
            Result.success("Sincronización completada ($importedBookmarks marcadores nuevos)")
        } catch (e: Exception) {
            Log.e(TAG, "Cloud sync error", e)
            _accountState.update {
                it.copy(
                    isSyncing = false,
                    statusNote = "Error de sincronización"
                )
            }
            Result.failure(Exception("No se pudo sincronizar: ${e.localizedMessage ?: "error de red"}"))
        }
    }

    suspend fun pushSettings(settings: BrowserSettings) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .set(buildUserProfilePayload(user, settings))
                .await()
        }.onFailure { Log.w(TAG, "pushSettings failed", it) }
    }

    suspend fun pushBookmark(bookmark: BookmarkEntity) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        if (!isSyncableHttpUrl(bookmark.url)) return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .collection("bookmarks").document(docIdFor(bookmark.url))
                .set(buildBookmarkPayload(bookmark))
                .await()
        }.onFailure { Log.w(TAG, "pushBookmark failed", it) }
    }

    suspend fun deleteRemoteBookmark(url: String) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        if (!isSyncableHttpUrl(url)) return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .collection("bookmarks").document(docIdFor(url))
                .delete()
                .await()
        }.onFailure { Log.w(TAG, "deleteRemoteBookmark failed", it) }
    }

    suspend fun pushHistoryItem(item: HistoryEntity) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        if (!isSyncableHttpUrl(item.url)) return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .collection("history").document(docIdFor(item.url))
                .set(buildHistoryPayload(item))
                .await()
        }.onFailure { Log.w(TAG, "pushHistoryItem failed", it) }
    }

    suspend fun clearRemoteHistory() = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        runCatching {
            val docs = firestore.collection("users").document(user.uid)
                .collection("history").get().await()
            val batch = firestore.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }.onFailure { Log.w(TAG, "clearRemoteHistory failed", it) }
    }

    suspend fun pushQuickAccess(item: QuickAccessEntity) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        if (!isSyncableHttpUrl(item.url)) return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .collection("quick_access").document(docIdFor(item.url))
                .set(buildQuickAccessPayload(item))
                .await()
        }.onFailure { Log.w(TAG, "pushQuickAccess failed", it) }
    }

    suspend fun deleteRemoteQuickAccess(url: String) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        if (!isSyncableHttpUrl(url)) return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .collection("quick_access").document(docIdFor(url))
                .delete()
                .await()
        }.onFailure { Log.w(TAG, "deleteRemoteQuickAccess failed", it) }
    }

    suspend fun pushFilterRule(rule: FilterRuleEntity) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        if (rule.rawRule.isBlank() || rule.value.isBlank() || rule.ruleType !in VALID_RULE_TYPES) return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .collection("filter_rules").document(docIdFor(rule.rawRule))
                .set(buildFilterRulePayload(rule))
                .await()
        }.onFailure { Log.w(TAG, "pushFilterRule failed", it) }
    }

    suspend fun deleteRemoteFilterRule(rawRule: String) = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        if (rawRule.isBlank()) return@withContext
        runCatching {
            firestore.collection("users").document(user.uid)
                .collection("filter_rules").document(docIdFor(rawRule))
                .delete()
                .await()
        }.onFailure { Log.w(TAG, "deleteRemoteFilterRule failed", it) }
    }

    fun cleanup() {
        try {
            auth.removeAuthStateListener(authListener)
        } catch (_: Exception) {
        }
    }

    private fun snapshotUser(user: FirebaseUser?): CloudAccountState {
        if (user == null) return CloudAccountState()
        return CloudAccountState(
            isSignedIn = true,
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = user.displayName.orEmpty().ifBlank { user.email.orEmpty() },
            photoUrl = user.photoUrl?.toString().orEmpty()
        )
    }

    private fun buildUserProfilePayload(user: FirebaseUser, s: BrowserSettings): Map<String, Any> {
        val safePacks = s.enabledFilterPacks
            .filter { id -> FilterPack.entries.any { it.id == id } }
            .take(10)
        val photo = user.photoUrl?.toString().orEmpty()
        return mapOf(
            "uid" to user.uid,
            "email" to user.email.orEmpty().take(320),
            "displayName" to user.displayName.orEmpty().take(120),
            "photoUrl" to if (isSyncableHttpUrl(photo)) photo else "",
            "searchEngine" to s.searchEngine.id,
            "adBlockEnabled" to s.adBlockEnabled,
            "httpsOnlyMode" to s.httpsOnlyMode,
            "blockPopups" to s.blockPopups,
            "forcedDarkWeb" to s.forcedDarkWeb,
            "clearOnExit" to s.clearOnExit,
            "biometricIncognitoLock" to s.biometricIncognitoLock,
            "dynamicColors" to s.dynamicColors,
            "themeMode" to s.themeMode.id,
            "enabledFilterPacks" to safePacks,
            "defaultTranslateLanguage" to s.defaultTranslateLanguage.code,
            "updatedAt" to System.currentTimeMillis()
        )
    }

    private fun parseRemoteSettings(data: Map<String, Any>?, fallback: BrowserSettings): BrowserSettings {
        if (data == null) return fallback
        @Suppress("UNCHECKED_CAST")
        val remotePacks = (data["enabledFilterPacks"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { id -> FilterPack.entries.any { it.id == id } }
            ?.toSet()
            ?: fallback.enabledFilterPacks

        return BrowserSettings(
            searchEngine = SearchEngine.fromId(data["searchEngine"] as? String),
            adBlockEnabled = data["adBlockEnabled"] as? Boolean ?: fallback.adBlockEnabled,
            httpsOnlyMode = data["httpsOnlyMode"] as? Boolean ?: fallback.httpsOnlyMode,
            blockPopups = data["blockPopups"] as? Boolean ?: fallback.blockPopups,
            forcedDarkWeb = data["forcedDarkWeb"] as? Boolean ?: fallback.forcedDarkWeb,
            clearOnExit = data["clearOnExit"] as? Boolean ?: fallback.clearOnExit,
            biometricIncognitoLock = data["biometricIncognitoLock"] as? Boolean ?: fallback.biometricIncognitoLock,
            dynamicColors = data["dynamicColors"] as? Boolean ?: fallback.dynamicColors,
            themeMode = AppThemeMode.fromId(data["themeMode"] as? String),
            enabledFilterPacks = remotePacks,
            defaultTranslateLanguage = TranslateLanguage.fromCode(data["defaultTranslateLanguage"] as? String)
        )
    }

    private fun buildBookmarkPayload(bm: BookmarkEntity): Map<String, Any> = mapOf(
        "url" to bm.url.take(2048),
        "title" to bm.title.take(300),
        "folder" to bm.folder.ifBlank { "General" }.take(100),
        "createdAt" to bm.createdAt.coerceAtLeast(0L)
    )

    private fun buildHistoryPayload(item: HistoryEntity): Map<String, Any> = mapOf(
        "url" to item.url.take(2048),
        "title" to item.title.take(300),
        "visitedAt" to item.visitedAt.coerceAtLeast(0L)
    )

    private fun buildQuickAccessPayload(qa: QuickAccessEntity): Map<String, Any> = mapOf(
        "title" to qa.title.take(120),
        "url" to qa.url.take(2048),
        "badgeColor" to qa.badgeColor,
        "position" to qa.position.coerceIn(0, 200)
    )

    private fun buildFilterRulePayload(rule: FilterRuleEntity): Map<String, Any> = mapOf(
        "rawRule" to rule.rawRule.take(500),
        "ruleType" to rule.ruleType,
        "value" to rule.value.take(300),
        "source" to rule.source.take(120),
        "enabled" to rule.enabled,
        "createdAt" to rule.createdAt.coerceAtLeast(0L)
    )
}
