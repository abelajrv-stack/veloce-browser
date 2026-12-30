package com.veloce.browser.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.veloce.browser.util.FilterPack
import com.veloce.browser.util.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.veloceDataStore: DataStore<Preferences> by preferencesDataStore(name = "veloce_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
        val HTTPS_ONLY = booleanPreferencesKey("https_only")
        val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
        val FORCED_DARK_WEB = booleanPreferencesKey("forced_dark_web")
        val CLEAR_ON_EXIT = booleanPreferencesKey("clear_on_exit")
        val BIOMETRIC_INCOGNITO_LOCK = booleanPreferencesKey("biometric_incognito_lock")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ENABLED_FILTER_PACKS = stringSetPreferencesKey("enabled_filter_packs")
        val TRANSLATE_LANG = stringPreferencesKey("translate_lang")
        val TOTAL_BLOCKED_COUNT = intPreferencesKey("total_blocked_count")
    }

    val settingsFlow: Flow<BrowserSettings> = context.veloceDataStore.data.map { prefs ->
        BrowserSettings(
            searchEngine = SearchEngine.fromId(prefs[Keys.SEARCH_ENGINE]),
            adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: true,
            httpsOnlyMode = prefs[Keys.HTTPS_ONLY] ?: true,
            blockPopups = prefs[Keys.BLOCK_POPUPS] ?: true,
            forcedDarkWeb = prefs[Keys.FORCED_DARK_WEB] ?: false,
            clearOnExit = prefs[Keys.CLEAR_ON_EXIT] ?: false,
            biometricIncognitoLock = prefs[Keys.BIOMETRIC_INCOGNITO_LOCK] ?: false,
            dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
            themeMode = AppThemeMode.fromId(prefs[Keys.THEME_MODE]),
            enabledFilterPacks = prefs[Keys.ENABLED_FILTER_PACKS] ?: FilterPack.DEFAULT_IDS,
            defaultTranslateLanguage = TranslateLanguage.fromCode(prefs[Keys.TRANSLATE_LANG])
        )
    }

    val totalBlockedFlow: Flow<Int> = context.veloceDataStore.data.map { prefs ->
        prefs[Keys.TOTAL_BLOCKED_COUNT] ?: 0
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.veloceDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.id }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.veloceDataStore.edit { it[Keys.ADBLOCK_ENABLED] = enabled }
    }

    suspend fun setHttpsOnlyMode(enabled: Boolean) {
        context.veloceDataStore.edit { it[Keys.HTTPS_ONLY] = enabled }
    }

    suspend fun setBlockPopups(enabled: Boolean) {
        context.veloceDataStore.edit { it[Keys.BLOCK_POPUPS] = enabled }
    }

    suspend fun setForcedDarkWeb(enabled: Boolean) {
        context.veloceDataStore.edit { it[Keys.FORCED_DARK_WEB] = enabled }
    }

    suspend fun setClearOnExit(enabled: Boolean) {
        context.veloceDataStore.edit { it[Keys.CLEAR_ON_EXIT] = enabled }
    }

    suspend fun setBiometricIncognitoLock(enabled: Boolean) {
        context.veloceDataStore.edit { it[Keys.BIOMETRIC_INCOGNITO_LOCK] = enabled }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        context.veloceDataStore.edit { it[Keys.DYNAMIC_COLORS] = enabled }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.veloceDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun toggleFilterPack(packId: String, enabled: Boolean) {
        context.veloceDataStore.edit { prefs ->
            val current = (prefs[Keys.ENABLED_FILTER_PACKS] ?: FilterPack.DEFAULT_IDS).toMutableSet()
            if (enabled) current.add(packId) else current.remove(packId)
            prefs[Keys.ENABLED_FILTER_PACKS] = current
        }
    }

    suspend fun setDefaultTranslateLanguage(language: TranslateLanguage) {
        context.veloceDataStore.edit { it[Keys.TRANSLATE_LANG] = language.code }
    }

    suspend fun incrementBlockedCount(delta: Int = 1) {
        if (delta <= 0) return
        context.veloceDataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_BLOCKED_COUNT] ?: 0
            prefs[Keys.TOTAL_BLOCKED_COUNT] = current + delta
        }
    }

    suspend fun applyRemoteSettings(remote: BrowserSettings) {
        context.veloceDataStore.edit { prefs ->
            prefs[Keys.SEARCH_ENGINE] = remote.searchEngine.id
            prefs[Keys.ADBLOCK_ENABLED] = remote.adBlockEnabled
            prefs[Keys.HTTPS_ONLY] = remote.httpsOnlyMode
            prefs[Keys.BLOCK_POPUPS] = remote.blockPopups
            prefs[Keys.FORCED_DARK_WEB] = remote.forcedDarkWeb
            prefs[Keys.CLEAR_ON_EXIT] = remote.clearOnExit
            prefs[Keys.BIOMETRIC_INCOGNITO_LOCK] = remote.biometricIncognitoLock
            prefs[Keys.DYNAMIC_COLORS] = remote.dynamicColors
            prefs[Keys.THEME_MODE] = remote.themeMode.id
            prefs[Keys.ENABLED_FILTER_PACKS] = remote.enabledFilterPacks
            prefs[Keys.TRANSLATE_LANG] = remote.defaultTranslateLanguage.code
        }
    }

    suspend fun resetBlockedCount() {
        context.veloceDataStore.edit { it[Keys.TOTAL_BLOCKED_COUNT] = 0 }
    }
}
