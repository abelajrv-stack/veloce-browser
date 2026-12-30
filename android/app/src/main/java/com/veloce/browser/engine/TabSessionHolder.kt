package com.veloce.browser.engine

import android.util.Log
import com.veloce.browser.data.BrowserPromptRequest
import com.veloce.browser.data.SecurityState
import com.veloce.browser.data.TranslateLanguage
import com.veloce.browser.data.TranslationState
import com.veloce.browser.util.FocusModeHelper
import com.veloce.browser.util.TextSegment
import com.veloce.browser.util.UrlUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebResponse
import java.util.UUID

data class BrowserTabState(
    val id: String,
    val url: String = UrlUtils.HOME_URL,
    val title: String = "Nueva pestaña",
    val isPrivate: Boolean = false,
    val workspaceId: String = "personal",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val forcedDarkEnabled: Boolean = false,
    val readerModeActive: Boolean = false,
    val isFullScreen: Boolean = false,
    val blockedTrackersOnPage: Int = 0,
    val blockedPopupsOnPage: Int = 0,
    val security: SecurityState = SecurityState(),
    val translation: TranslationState = TranslationState()
) {
    val isHomePage: Boolean
        get() = UrlUtils.isHomeUrl(url)
}

interface TabHostCallbacks {
    fun shouldBlockPopups(): Boolean
    fun isAdBlockEnabled(): Boolean
    fun isGlobalForcedDarkEnabled(): Boolean
    fun isAnnoyancesPackEnabled(): Boolean
    fun isFocusModeActive(): Boolean
    fun getCustomCosmeticSelectors(): List<String>
    fun getWhitelistedDomains(): List<String>
    fun onRecordHistory(url: String, title: String)
    fun onTrackerOrAdBlocked(tabId: String)
    fun onFocusBlockedSite(host: String)
    fun onOpenNewTabFromWeb(uri: String, isPrivate: Boolean): GeckoSession
    fun onExternalDownload(url: String, mimeType: String, contentDisposition: String?)
    fun onExternalUriIntent(uri: String)
    fun onPromptRequest(request: BrowserPromptRequest)
    fun onTranslateSegmentsRequested(tabId: String, targetLang: TranslateLanguage, segments: List<TextSegment>)
    fun onArticleTextForTts(tabId: String, title: String, text: String)
}

/**
 * Owns a single live GeckoSession (normal or real private/incognito), wires all GeckoView
 * delegates, and exposes reactive tab state to Compose.
 */
class TabSessionHolder(
    val id: String = UUID.randomUUID().toString(),
    val isPrivate: Boolean,
    private val runtime: GeckoRuntime,
    private val callbacks: TabHostCallbacks,
    initialForcedDark: Boolean = false,
    initialWorkspaceId: String = "personal"
) {
    companion object {
        private const val TAG = "VeloceTabSession"
    }

    private val _state = MutableStateFlow(
        BrowserTabState(
            id = id,
            isPrivate = isPrivate,
            workspaceId = initialWorkspaceId,
            title = if (isPrivate) "Incógnito" else "Nueva pestaña",
            forcedDarkEnabled = initialForcedDark
        )
    )
    val state: StateFlow<BrowserTabState> = _state.asStateFlow()

    val session: GeckoSession = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(true)
            .userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .build()
    )

    @Volatile
    private var contentPort: WebExtension.Port? = null

    init {
        attachDelegates()
        session.open(runtime)
        attachContentWebExtensionBridge()
    }

    fun loadUrl(url: String) {
        if (UrlUtils.isHomeUrl(url)) {
            _state.update {
                it.copy(
                    url = UrlUtils.HOME_URL,
                    title = if (isPrivate) "Incógnito" else "Nueva pestaña",
                    isLoading = false,
                    progress = 0,
                    readerModeActive = false,
                    blockedTrackersOnPage = 0,
                    blockedPopupsOnPage = 0,
                    security = SecurityState(),
                    translation = TranslationState()
                )
            }
            session.stop()
            return
        }
        _state.update {
            it.copy(
                url = url,
                readerModeActive = false,
                blockedTrackersOnPage = 0,
                blockedPopupsOnPage = 0,
                translation = TranslationState()
            )
        }
        session.loadUri(url)
    }

    fun reload() {
        if (!_state.value.isHomePage) {
            _state.update { it.copy(translation = TranslationState()) }
            session.reload()
        }
    }

    fun stop() {
        session.stop()
    }

    fun goBack(): Boolean {
        if (_state.value.canGoBack) {
            session.goBack()
            return true
        }
        if (!_state.value.isHomePage) {
            loadUrl(UrlUtils.HOME_URL)
            return true
        }
        return false
    }

    fun goForward() {
        if (_state.value.canGoForward) {
            session.goForward()
        }
    }

    fun setDesktopMode(enabled: Boolean) {
        session.settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (enabled) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
        _state.update { it.copy(desktopMode = enabled) }
        if (!_state.value.isHomePage) {
            session.reload()
        }
    }

    fun setForcedDark(enabled: Boolean) {
        _state.update { it.copy(forcedDarkEnabled = enabled) }
        sendToContentScript(
            JSONObject().apply {
                put("type", "setDarkMode")
                put("enabled", enabled)
            }
        )
    }

    fun toggleReaderMode() {
        val next = !_state.value.readerModeActive
        _state.update { it.copy(readerModeActive = next) }
        sendToContentScript(
            JSONObject().apply {
                put("type", "setReaderMode")
                put("enabled", next)
            }
        )
    }

    fun syncContentShieldConfig() {
        syncStateToContentScript()
    }

    fun requestPageTranslation(targetLanguage: TranslateLanguage) {
        if (_state.value.isHomePage) return
        _state.update {
            it.copy(
                translation = TranslationState(
                    isTranslating = true,
                    isTranslated = false,
                    targetLanguage = targetLanguage
                )
            )
        }
        sendToContentScript(
            JSONObject().apply {
                put("type", "collectTranslatableText")
                put("targetLang", targetLanguage.code)
            }
        )
    }

    fun applyTranslatedSegments(targetLanguage: TranslateLanguage, translated: List<TextSegment>) {
        if (translated.isEmpty()) {
            _state.update {
                it.copy(
                    translation = TranslationState(
                        isTranslating = false,
                        isTranslated = false,
                        targetLanguage = targetLanguage
                    )
                )
            }
            return
        }
        val array = JSONArray()
        translated.forEach { seg ->
            array.put(
                JSONObject().apply {
                    put("id", seg.id)
                    put("text", seg.text)
                }
            )
        }
        sendToContentScript(
            JSONObject().apply {
                put("type", "applyTranslations")
                put("translations", array)
            }
        )
        _state.update {
            it.copy(
                translation = TranslationState(
                    isTranslating = false,
                    isTranslated = true,
                    targetLanguage = targetLanguage,
                    translatedCount = translated.size
                )
            )
        }
    }

    fun restoreOriginalTranslation() {
        sendToContentScript(JSONObject().apply { put("type", "restoreOriginalText") })
        _state.update {
            it.copy(
                translation = it.translation.copy(
                    isTranslating = false,
                    isTranslated = false,
                    translatedCount = 0
                )
            )
        }
    }

    fun findInPage(query: String, backwards: Boolean = false, onResult: (Int, Int) -> Unit) {
        if (query.isBlank()) {
            session.finder.clear()
            onResult(0, 0)
            return
        }
        val flags = if (backwards) {
            GeckoSession.FINDER_FIND_BACKWARDS or GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL
        } else {
            GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL
        }
        session.finder.find(query, flags).accept(
            { result ->
                if (result != null && result.found) {
                    onResult(result.current, result.total)
                } else {
                    onResult(0, 0)
                }
            },
            { onResult(0, 0) }
        )
    }

    fun clearFindInPage() {
        session.finder.clear()
    }

    fun moveToWorkspace(newWorkspaceId: String) {
        _state.update { it.copy(workspaceId = newWorkspaceId) }
    }

    fun requestArticleTextForTts() {
        if (_state.value.isHomePage) return
        sendToContentScript(JSONObject().apply { put("type", "extractArticleForTts") })
    }

    fun incrementExternalAdBlockCounter() {
        _state.update { it.copy(blockedTrackersOnPage = it.blockedTrackersOnPage + 1) }
    }

    fun close() {
        try {
            contentPort?.disconnect()
        } catch (_: Exception) {
        }
        contentPort = null
        session.close()
    }

    private fun attachContentWebExtensionBridge() {
        GeckoEngineManager.onExtensionReady { extension ->
            session.webExtensionController.setMessageDelegate(
                extension,
                object : WebExtension.MessageDelegate {
                    override fun onConnect(port: WebExtension.Port) {
                        contentPort = port
                        port.setDelegate(object : WebExtension.PortDelegate {
                            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                val json = message as? JSONObject ?: return
                                when (json.optString("type")) {
                                    "contentReady" -> syncStateToContentScript()
                                    "readerState" -> {
                                        val active = json.optBoolean("active", false)
                                        _state.update { it.copy(readerModeActive = active) }
                                    }
                                    "cosmeticHidden" -> {
                                        val count = json.optInt("count", 0)
                                        if (count > 0) {
                                            _state.update {
                                                it.copy(blockedTrackersOnPage = it.blockedTrackersOnPage + count)
                                            }
                                            repeat(count.coerceAtMost(5)) {
                                                callbacks.onTrackerOrAdBlocked(id)
                                            }
                                        }
                                    }
                                    "translatableSegments" -> {
                                        val lang = TranslateLanguage.fromCode(json.optString("targetLang"))
                                        val rawList = json.optJSONArray("segments")
                                        val segments = mutableListOf<TextSegment>()
                                        if (rawList != null) {
                                            for (i in 0 until rawList.length()) {
                                                val item = rawList.optJSONObject(i) ?: continue
                                                segments.add(
                                                    TextSegment(
                                                        id = item.optInt("id"),
                                                        text = item.optString("text")
                                                    )
                                                )
                                            }
                                        }
                                        callbacks.onTranslateSegmentsRequested(id, lang, segments)
                                    }
                                    "translationRestored" -> {
                                        _state.update {
                                            it.copy(
                                                translation = it.translation.copy(
                                                    isTranslating = false,
                                                    isTranslated = false,
                                                    translatedCount = 0
                                                )
                                            )
                                        }
                                    }
                                    "articleTextForTts" -> {
                                        val title = json.optString("title", _state.value.title)
                                        val text = json.optString("text", "")
                                        callbacks.onArticleTextForTts(id, title, text)
                                    }
                                }
                            }

                            override fun onDisconnect(port: WebExtension.Port) {
                                if (contentPort == port) {
                                    contentPort = null
                                }
                            }
                        })
                        syncStateToContentScript()
                    }
                },
                GeckoEngineManager.SHIELD_NATIVE_APP
            )
        }
    }

    private fun syncStateToContentScript() {
        val current = _state.value
        sendToContentScript(
            JSONObject().apply {
                put("type", "syncState")
                put("darkMode", current.forcedDarkEnabled || callbacks.isGlobalForcedDarkEnabled())
                put("adBlock", callbacks.isAdBlockEnabled())
                put("annoyances", callbacks.isAnnoyancesPackEnabled())
                put("customCosmeticSelectors", JSONArray(callbacks.getCustomCosmeticSelectors()))
                put("allowDomains", JSONArray(callbacks.getWhitelistedDomains()))
            }
        )
    }

    private fun sendToContentScript(payload: JSONObject) {
        val port = contentPort ?: return
        try {
            port.postMessage(payload)
        } catch (e: Exception) {
            Log.w(TAG, "Failed posting message to content script", e)
        }
    }

    private fun attachDelegates() {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val resolvedUrl = url ?: return
                if (resolvedUrl == "about:blank") return
                _state.update {
                    it.copy(
                        url = resolvedUrl,
                        readerModeActive = false,
                        translation = TranslationState()
                    )
                }
                if (!isPrivate && !UrlUtils.isHomeUrl(resolvedUrl)) {
                    callbacks.onRecordHistory(resolvedUrl, _state.value.title)
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                _state.update { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                _state.update { it.copy(canGoForward = canGoForward) }
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val uri = request.uri
                if (uri.startsWith("tel:") ||
                    uri.startsWith("mailto:") ||
                    uri.startsWith("intent:") ||
                    uri.startsWith("market:") ||
                    uri.startsWith("sms:")
                ) {
                    callbacks.onExternalUriIntent(uri)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                if (callbacks.isFocusModeActive() && FocusModeHelper.isBlockedUrl(uri)) {
                    callbacks.onFocusBlockedSite(FocusModeHelper.extractHost(uri))
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                if (request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW &&
                    !request.hasUserGesture &&
                    callbacks.shouldBlockPopups()
                ) {
                    _state.update { it.copy(blockedPopupsOnPage = it.blockedPopupsOnPage + 1) }
                    callbacks.onTrackerOrAdBlocked(id)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                val newSession = callbacks.onOpenNewTabFromWeb(uri, isPrivate)
                return GeckoResult.fromValue(newSession)
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (url == "about:blank") return
                _state.update {
                    it.copy(
                        url = url,
                        isLoading = true,
                        progress = 10,
                        blockedTrackersOnPage = 0,
                        blockedPopupsOnPage = 0,
                        translation = TranslationState()
                    )
                }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                _state.update { it.copy(isLoading = false, progress = 100) }
                syncStateToContentScript()
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                _state.update { it.copy(progress = progress, isLoading = progress in 1..99) }
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                val certIssuer = securityInfo.certificate?.issuerX500Principal?.name
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.firstOrNull { it.startsWith("O=") || it.startsWith("CN=") }
                    ?.substringAfter("=")
                    .orEmpty()
                _state.update {
                    it.copy(
                        security = SecurityState(
                            isSecure = securityInfo.isSecure,
                            host = securityInfo.host ?: UrlUtils.extractDisplayHost(it.url),
                            issuer = certIssuer,
                            isMixedContent = securityInfo.mixedModeActive !=
                                GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_UNKNOWN
                        )
                    )
                }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                val cleanTitle = title?.takeIf { it.isNotBlank() } ?: return
                _state.update { it.copy(title = cleanTitle) }
                val currentUrl = _state.value.url
                if (!isPrivate && !UrlUtils.isHomeUrl(currentUrl)) {
                    callbacks.onRecordHistory(currentUrl, cleanTitle)
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                _state.update { it.copy(isFullScreen = fullScreen) }
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val mimeType = response.headers["Content-Type"] ?: "application/octet-stream"
                val disposition = response.headers["Content-Disposition"]
                callbacks.onExternalDownload(response.uri, mimeType, disposition)
            }

            override fun onCrash(session: GeckoSession) {
                Log.w(TAG, "GeckoSession crashed; recovering session")
                session.open(runtime)
                val lastUrl = _state.value.url
                if (!UrlUtils.isHomeUrl(lastUrl)) {
                    session.loadUri(lastUrl)
                }
            }
        }

        session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent
            ) {
                _state.update { it.copy(blockedTrackersOnPage = it.blockedTrackersOnPage + 1) }
                callbacks.onTrackerOrAdBlocked(id)
            }
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                callbacks.onPromptRequest(
                    BrowserPromptRequest.Alert(
                        title = prompt.title ?: "Aviso del sitio",
                        message = prompt.message ?: "",
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                callbacks.onPromptRequest(
                    BrowserPromptRequest.Confirm(
                        title = prompt.title ?: "Confirmación",
                        message = prompt.message ?: "",
                        onResult = { confirmed ->
                            val type = if (confirmed) {
                                GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE
                            } else {
                                GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE
                            }
                            result.complete(prompt.confirm(type))
                        }
                    )
                )
                return result
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                callbacks.onPromptRequest(
                    BrowserPromptRequest.TextInput(
                        title = prompt.title ?: "Entrada requerida",
                        message = prompt.message ?: "",
                        defaultValue = prompt.defaultValue ?: "",
                        onResult = { text ->
                            if (text != null) {
                                result.complete(prompt.confirm(text))
                            } else {
                                result.complete(prompt.dismiss())
                            }
                        }
                    )
                )
                return result
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val result = GeckoResult<Int>()
                val label = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "Ubicación"
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "Notificaciones"
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> {
                        result.complete(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
                        return result
                    }
                    else -> "Permiso del sitio"
                }
                callbacks.onPromptRequest(
                    BrowserPromptRequest.Permission(
                        origin = UrlUtils.extractDisplayHost(perm.uri),
                        permissionLabel = label,
                        onResult = { allow ->
                            result.complete(
                                if (allow) {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                } else {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                }
                            )
                        }
                    )
                )
                return result
            }
        }
    }
}
