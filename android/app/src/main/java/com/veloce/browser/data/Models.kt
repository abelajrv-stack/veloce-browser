package com.veloce.browser.data

import com.veloce.browser.util.FilterPack
import com.veloce.browser.util.SearchEngine

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Sistema"),
    DARK("dark", "Oscuro"),
    LIGHT("light", "Claro");

    companion object {
        fun fromId(id: String?): AppThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class TranslateLanguage(val code: String, val displayName: String) {
    SPANISH("es", "Español"),
    ENGLISH("en", "Inglés"),
    PORTUGUESE("pt", "Portugués"),
    FRENCH("fr", "Francés"),
    GERMAN("de", "Alemán"),
    ITALIAN("it", "Italiano");

    companion object {
        fun fromCode(code: String?): TranslateLanguage =
            entries.firstOrNull { it.code == code } ?: SPANISH
    }
}

data class TranslationState(
    val isTranslating: Boolean = false,
    val isTranslated: Boolean = false,
    val targetLanguage: TranslateLanguage = TranslateLanguage.SPANISH,
    val translatedCount: Int = 0
)

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val adBlockEnabled: Boolean = true,
    val httpsOnlyMode: Boolean = true,
    val blockPopups: Boolean = true,
    val forcedDarkWeb: Boolean = false,
    val clearOnExit: Boolean = false,
    val biometricIncognitoLock: Boolean = false,
    val dynamicColors: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val enabledFilterPacks: Set<String> = FilterPack.DEFAULT_IDS,
    val defaultTranslateLanguage: TranslateLanguage = TranslateLanguage.SPANISH
)

data class SecurityState(
    val isSecure: Boolean = false,
    val host: String = "",
    val issuer: String = "",
    val isMixedContent: Boolean = false
)

data class FindInPageState(
    val isVisible: Boolean = false,
    val query: String = "",
    val currentMatch: Int = 0,
    val totalMatches: Int = 0
)

sealed class BrowserPromptRequest {
    data class Alert(
        val title: String,
        val message: String,
        val onDismiss: () -> Unit
    ) : BrowserPromptRequest()

    data class Confirm(
        val title: String,
        val message: String,
        val onResult: (Boolean) -> Unit
    ) : BrowserPromptRequest()

    data class TextInput(
        val title: String,
        val message: String,
        val defaultValue: String,
        val onResult: (String?) -> Unit
    ) : BrowserPromptRequest()

    data class Permission(
        val origin: String,
        val permissionLabel: String,
        val onResult: (Boolean) -> Unit
    ) : BrowserPromptRequest()
}

data class WorkspaceModel(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    companion object {
        val DEFAULTS = listOf(
            WorkspaceModel("personal", "Personal", 0xFF38BDF8),
            WorkspaceModel("work", "Trabajo", 0xFF818CF8),
            WorkspaceModel("study", "Estudio", 0xFF34D399),
            WorkspaceModel("media", "Ocio", 0xFFFB923C)
        )
    }
}

data class PomodoroState(
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isBreak: Boolean = false,
    val completedSessions: Int = 0
)

data class TtsReadState(
    val isSpeaking: Boolean = false,
    val title: String = ""
)

