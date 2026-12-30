package com.veloce.browser.viewmodel

import android.app.Activity
import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veloce.browser.VeloceApplication
import com.veloce.browser.data.AppThemeMode
import com.veloce.browser.data.BookmarkEntity
import com.veloce.browser.data.BrowserPromptRequest
import com.veloce.browser.data.BrowserSettings
import com.veloce.browser.data.DownloadEntity
import com.veloce.browser.data.FilterRuleEntity
import com.veloce.browser.data.FindInPageState
import com.veloce.browser.data.HistoryEntity
import com.veloce.browser.data.NoteEntity
import com.veloce.browser.data.PomodoroState
import com.veloce.browser.data.QuickAccessEntity
import com.veloce.browser.data.TodoEntity
import com.veloce.browser.data.TranslateLanguage
import com.veloce.browser.data.TtsReadState
import com.veloce.browser.data.WorkspaceModel
import com.veloce.browser.engine.BrowserTabState
import com.veloce.browser.engine.GeckoEngineManager
import com.veloce.browser.engine.TabHostCallbacks
import com.veloce.browser.engine.TabSessionHolder
import com.veloce.browser.sync.CloudAccountState
import com.veloce.browser.util.FilterPack
import com.veloce.browser.util.FilterRuleParser
import com.veloce.browser.util.FilterRuleType
import com.veloce.browser.util.PageSpeaker
import com.veloce.browser.util.PageTranslator
import com.veloce.browser.util.SearchEngine
import com.veloce.browser.util.TextSegment
import com.veloce.browser.util.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession

enum class SplitPane { PRIMARY, SECONDARY }

data class OmniboxSuggestion(
    val title: String,
    val url: String,
    val isBookmark: Boolean
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VeloceApplication
    private val db = app.database
    private val settingsRepo = app.settingsRepository
    private val cloudSync = app.cloudSyncManager

    val cloudAccount: StateFlow<CloudAccountState> = cloudSync.accountState

    private val runtime: GeckoRuntime = GeckoEngineManager.getOrCreateRuntime(application)

    val settings: StateFlow<BrowserSettings> = settingsRepo.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        BrowserSettings()
    )

    val totalBlockedCount: StateFlow<Int> = settingsRepo.totalBlockedFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = db.bookmarkDao().observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val history: StateFlow<List<HistoryEntity>> = db.historyDao().observeRecent().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val downloads: StateFlow<List<DownloadEntity>> = db.downloadDao().observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val quickAccessItems: StateFlow<List<QuickAccessEntity>> = db.quickAccessDao().observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val filterRules: StateFlow<List<FilterRuleEntity>> = db.filterRuleDao().observeAll().stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    val notes: StateFlow<List<NoteEntity>> = db.noteDao().observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val todos: StateFlow<List<TodoEntity>> = db.todoDao().observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _workspaces = MutableStateFlow(WorkspaceModel.DEFAULTS)
    val workspaces: StateFlow<List<WorkspaceModel>> = _workspaces.asStateFlow()

    private val _activeWorkspaceId = MutableStateFlow("personal")
    val activeWorkspaceId: StateFlow<String> = _activeWorkspaceId.asStateFlow()

    private val _focusModeActive = MutableStateFlow(false)
    val focusModeActive: StateFlow<Boolean> = _focusModeActive.asStateFlow()

    private val _pomodoroState = MutableStateFlow(PomodoroState())
    val pomodoroState: StateFlow<PomodoroState> = _pomodoroState.asStateFlow()

    private val pageSpeaker = PageSpeaker(application)
    val ttsState: StateFlow<TtsReadState> = pageSpeaker.state

    private var pomodoroJob: Job? = null

    private val _holders = MutableStateFlow<List<TabSessionHolder>>(emptyList())
    private val _primaryTabId = MutableStateFlow<String>("")
    private val _secondaryTabId = MutableStateFlow<String?>(null)
    private val _splitEnabled = MutableStateFlow(false)
    private val _focusedPane = MutableStateFlow(SplitPane.PRIMARY)
    private val _inPipMode = MutableStateFlow(false)
    private val _incognitoLocked = MutableStateFlow(false)

    val splitEnabled: StateFlow<Boolean> = _splitEnabled.asStateFlow()
    val focusedPane: StateFlow<SplitPane> = _focusedPane.asStateFlow()
    val inPipMode: StateFlow<Boolean> = _inPipMode.asStateFlow()
    val incognitoLocked: StateFlow<Boolean> = _incognitoLocked.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allTabStates: StateFlow<List<BrowserTabState>> = _holders.flatMapLatest { list ->
        if (list.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(list.map { it.state }) { states -> states.toList() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val primaryTabHolder: StateFlow<TabSessionHolder?> =
        combine(_holders, _primaryTabId) { list, id ->
            list.firstOrNull { it.id == id } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val secondaryTabHolder: StateFlow<TabSessionHolder?> =
        combine(_holders, _secondaryTabId) { list, id ->
            if (id == null) null else list.firstOrNull { it.id == id }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val focusedTabHolder: StateFlow<TabSessionHolder?> =
        combine(primaryTabHolder, secondaryTabHolder, _splitEnabled, _focusedPane) { primary, secondary, split, pane ->
            if (split && pane == SplitPane.SECONDARY && secondary != null) secondary else primary
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeTabState: StateFlow<BrowserTabState> = focusedTabHolder.flatMapLatest { holder ->
        holder?.state ?: flowOf(BrowserTabState(id = "empty"))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BrowserTabState(id = "empty"))

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val primaryTabState: StateFlow<BrowserTabState?> = primaryTabHolder.flatMapLatest { holder ->
        holder?.state ?: flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val secondaryTabState: StateFlow<BrowserTabState?> = secondaryTabHolder.flatMapLatest { holder ->
        holder?.state ?: flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isActiveBookmarked: StateFlow<Boolean> =
        combine(activeTabState, bookmarks) { tab, list ->
            !tab.isHomePage && list.any { it.url == tab.url }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isCurrentSiteWhitelisted: StateFlow<Boolean> =
        combine(activeTabState, filterRules) { tab, rules ->
            if (tab.isHomePage) false else {
                val host = UrlUtils.extractDisplayHost(tab.url).lowercase()
                rules.any { it.enabled && it.ruleType == FilterRuleType.ALLOW_DOMAIN.name && it.value == host }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isAnyPrivateTabVisible: StateFlow<Boolean> =
        combine(primaryTabState, secondaryTabState, _splitEnabled) { p, s, split ->
            (p?.isPrivate == true) || (split && s?.isPrivate == true)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _findInPage = MutableStateFlow(FindInPageState())
    val findInPage: StateFlow<FindInPageState> = _findInPage.asStateFlow()

    private val _suggestions = MutableStateFlow<List<OmniboxSuggestion>>(emptyList())
    val suggestions: StateFlow<List<OmniboxSuggestion>> = _suggestions.asStateFlow()

    private val _activePrompt = MutableStateFlow<BrowserPromptRequest?>(null)
    val activePrompt: StateFlow<BrowserPromptRequest?> = _activePrompt.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private var suggestionJob: Job? = null
    private var lastRecordedHistoryUrl: String = ""

    private val adBlockedListener: (String) -> Unit = {
        focusedTabHolder.value?.incrementExternalAdBlockCounter()
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepo.incrementBlockedCount(1)
        }
    }

    private val tabCallbacks = object : TabHostCallbacks {
        override fun shouldBlockPopups(): Boolean = settings.value.blockPopups
        override fun isAdBlockEnabled(): Boolean = settings.value.adBlockEnabled
        override fun isGlobalForcedDarkEnabled(): Boolean = settings.value.forcedDarkWeb
        override fun isAnnoyancesPackEnabled(): Boolean =
            settings.value.enabledFilterPacks.contains(FilterPack.COOKIE_ANNOYANCES.id)
        override fun isFocusModeActive(): Boolean = _focusModeActive.value

        override fun getCustomCosmeticSelectors(): List<String> =
            filterRules.value
                .filter { it.enabled && it.ruleType == FilterRuleType.COSMETIC_SELECTOR.name }
                .map { it.value }

        override fun getWhitelistedDomains(): List<String> =
            filterRules.value
                .filter { it.enabled && it.ruleType == FilterRuleType.ALLOW_DOMAIN.name }
                .map { it.value }

        override fun onRecordHistory(url: String, title: String) {
            if (url == lastRecordedHistoryUrl) return
            lastRecordedHistoryUrl = url
            val entry = HistoryEntity(
                url = url,
                title = title.ifBlank { UrlUtils.extractDisplayHost(url) }
            )
            viewModelScope.launch(Dispatchers.IO) {
                db.historyDao().insert(entry)
                cloudSync.pushHistoryItem(entry)
            }
        }

        override fun onTrackerOrAdBlocked(tabId: String) {
            viewModelScope.launch(Dispatchers.IO) {
                settingsRepo.incrementBlockedCount(1)
            }
        }

        override fun onFocusBlockedSite(host: String) {
            emitMessage("Modo Concentración bloqueó $host")
        }

        override fun onOpenNewTabFromWeb(uri: String, isPrivate: Boolean): GeckoSession {
            val newHolder = createNewTabInternal(isPrivate = isPrivate, initialUrl = null, select = true)
            return newHolder.session
        }

        override fun onExternalDownload(url: String, mimeType: String, contentDisposition: String?) {
            enqueueDownload(url, mimeType, contentDisposition)
        }

        override fun onExternalUriIntent(uri: String) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                getApplication<Application>().startActivity(intent)
            } catch (_: Exception) {
                emitMessage("No se encontró una app para abrir este enlace")
            }
        }

        override fun onPromptRequest(request: BrowserPromptRequest) {
            _activePrompt.value = request
        }

        override fun onTranslateSegmentsRequested(
            tabId: String,
            targetLang: TranslateLanguage,
            segments: List<TextSegment>
        ) {
            viewModelScope.launch {
                val holder = _holders.value.firstOrNull { it.id == tabId } ?: return@launch
                if (segments.isEmpty()) {
                    holder.applyTranslatedSegments(targetLang, emptyList())
                    emitMessage("No se encontró texto traducible en esta página")
                    return@launch
                }
                val translated = PageTranslator.translateSegments(segments, targetLang.code)
                holder.applyTranslatedSegments(targetLang, translated)
                if (translated.isNotEmpty()) {
                    emitMessage("Página traducida al ${targetLang.displayName}")
                } else {
                    emitMessage("No se pudo traducir la página (verifica tu conexión)")
                }
            }
        }

        override fun onArticleTextForTts(tabId: String, title: String, text: String) {
            if (text.isBlank()) {
                emitMessage("No se encontró texto legible en esta página")
                return
            }
            val started = pageSpeaker.speak(title, text)
            if (started) {
                emitMessage("Leyendo página en voz alta")
            } else {
                emitMessage("No se pudo iniciar la lectura en voz alta")
            }
        }
    }

    init {
        GeckoEngineManager.addAdBlockedListener(adBlockedListener)

        // Sync runtime, filter packs, custom EasyList/uBlock rules, and live tabs
        viewModelScope.launch {
            combine(settings, filterRules) { currentSettings, rules ->
                currentSettings to rules
            }.collect { (currentSettings, rules) ->
                GeckoEngineManager.applySettings(currentSettings)
                val activeRules = rules.filter { it.enabled }
                GeckoEngineManager.updateFilterConfig(
                    enabledPacks = currentSettings.enabledFilterPacks,
                    customBlockDomains = activeRules
                        .filter { it.ruleType == FilterRuleType.BLOCK_DOMAIN.name }
                        .map { it.value },
                    allowDomains = activeRules
                        .filter { it.ruleType == FilterRuleType.ALLOW_DOMAIN.name }
                        .map { it.value },
                    customUrlPatterns = activeRules
                        .filter { it.ruleType == FilterRuleType.URL_PATTERN.name }
                        .map { it.value }
                )
                _holders.value.forEach { holder ->
                    holder.setForcedDark(currentSettings.forcedDarkWeb)
                    holder.syncContentShieldConfig()
                }
            }
        }

        createNewTab(isPrivate = false)
    }

    fun dismissPrompt() {
        _activePrompt.value = null
    }

    fun setInPipMode(inPip: Boolean) {
        _inPipMode.value = inPip
    }

    // --- Biometric Incognito Lock ---
    fun lockIncognitoIfEnabled() {
        val hasPrivateTabs = _holders.value.any { it.isPrivate }
        if (settings.value.biometricIncognitoLock && hasPrivateTabs) {
            _incognitoLocked.value = true
        }
    }

    fun unlockIncognito() {
        _incognitoLocked.value = false
    }

    fun switchBackToNormalTab() {
        val normalTab = _holders.value.firstOrNull { !it.isPrivate }
        if (normalTab != null) {
            _primaryTabId.value = normalTab.id
            if (_splitEnabled.value && secondaryTabHolder.value?.isPrivate == true) {
                _splitEnabled.value = false
                _secondaryTabId.value = null
            }
            _focusedPane.value = SplitPane.PRIMARY
        } else {
            createNewTab(isPrivate = false)
        }
    }

    // --- Tabs & Swipe Gesture Switching ---
    fun createNewTab(isPrivate: Boolean = false, initialUrl: String? = null, inSecondaryPane: Boolean = false): String {
        if (isPrivate) {
            // Creating a fresh incognito tab while already in-app unlocks the session
            _incognitoLocked.value = false
        }
        val holder = createNewTabInternal(
            isPrivate = isPrivate,
            initialUrl = initialUrl,
            select = !inSecondaryPane
        )
        if (inSecondaryPane) {
            _secondaryTabId.value = holder.id
            _splitEnabled.value = true
            _focusedPane.value = SplitPane.SECONDARY
        }
        return holder.id
    }

    private fun createNewTabInternal(
        isPrivate: Boolean,
        initialUrl: String?,
        select: Boolean,
        workspaceId: String = _activeWorkspaceId.value
    ): TabSessionHolder {
        val holder = TabSessionHolder(
            isPrivate = isPrivate,
            runtime = runtime,
            callbacks = tabCallbacks,
            initialForcedDark = settings.value.forcedDarkWeb,
            initialWorkspaceId = workspaceId
        )
        _holders.update { it + holder }
        if (select) {
            if (_splitEnabled.value && _focusedPane.value == SplitPane.SECONDARY) {
                _secondaryTabId.value = holder.id
            } else {
                _primaryTabId.value = holder.id
            }
        }
        if (!initialUrl.isNullOrBlank()) {
            holder.loadUrl(initialUrl)
        }
        return holder
    }

    fun selectTab(tabId: String) {
        val targetHolder = _holders.value.firstOrNull { it.id == tabId }
        if (targetHolder != null && !targetHolder.isPrivate) {
            _activeWorkspaceId.value = targetHolder.state.value.workspaceId
        }
        if (_splitEnabled.value && _focusedPane.value == SplitPane.SECONDARY) {
            if (tabId == _primaryTabId.value) {
                _focusedPane.value = SplitPane.PRIMARY
            } else {
                _secondaryTabId.value = tabId
            }
        } else {
            if (tabId == _secondaryTabId.value && _splitEnabled.value) {
                _focusedPane.value = SplitPane.SECONDARY
            } else {
                _primaryTabId.value = tabId
            }
        }
        closeFindInPage()
    }

    /**
     * Switches to the previous (-1) or next (+1) tab in the same normal workspace or private group
     * when the user swipes horizontally on the bottom omnibox bar.
     */
    fun switchAdjacentTab(direction: Int): Boolean {
        val current = focusedTabHolder.value ?: return false
        val currentWorkspace = current.state.value.workspaceId
        val group = _holders.value.filter {
            it.isPrivate == current.isPrivate && (it.isPrivate || it.state.value.workspaceId == currentWorkspace)
        }
        if (group.size <= 1) return false
        val idx = group.indexOfFirst { it.id == current.id }
        if (idx == -1) return false
        val targetIdx = (idx + direction).mod(group.size)
        val target = group[targetIdx]
        if (target.id == current.id) return false
        selectTab(target.id)
        return true
    }

    fun closeTab(tabId: String) {
        val list = _holders.value
        val target = list.firstOrNull { it.id == tabId } ?: return
        target.close()

        val remaining = list.filterNot { it.id == tabId }
        _holders.value = remaining

        if (remaining.none { it.isPrivate }) {
            _incognitoLocked.value = false
        }

        if (_secondaryTabId.value == tabId) {
            _secondaryTabId.value = null
            _splitEnabled.value = false
            _focusedPane.value = SplitPane.PRIMARY
        }

        if (remaining.isEmpty()) {
            createNewTab(isPrivate = false)
            return
        }

        if (_primaryTabId.value == tabId) {
            _primaryTabId.value = remaining.last().id
        }
    }

    fun closeAllTabs(privateOnly: Boolean) {
        val toClose = _holders.value.filter { !privateOnly || it.isPrivate }
        toClose.forEach { it.close() }
        val remaining = _holders.value.filter { privateOnly && !it.isPrivate }
        _holders.value = remaining

        if (remaining.none { it.isPrivate }) {
            _incognitoLocked.value = false
        }

        if (_secondaryTabId.value != null && remaining.none { it.id == _secondaryTabId.value }) {
            _secondaryTabId.value = null
            _splitEnabled.value = false
            _focusedPane.value = SplitPane.PRIMARY
        }

        if (remaining.isEmpty()) {
            createNewTab(isPrivate = false)
        } else if (remaining.none { it.id == _primaryTabId.value }) {
            _primaryTabId.value = remaining.last().id
        }
        emitMessage(if (privateOnly) "Pestañas de incógnito cerradas" else "Todas las pestañas cerradas")
    }

    // --- Split View ---
    fun toggleSplitView() {
        if (_splitEnabled.value) {
            _splitEnabled.value = false
            _secondaryTabId.value = null
            _focusedPane.value = SplitPane.PRIMARY
            emitMessage("Vista dividida desactivada")
        } else {
            val primaryId = _primaryTabId.value
            val candidate = _holders.value.firstOrNull { it.id != primaryId }
            if (candidate != null) {
                _secondaryTabId.value = candidate.id
                _splitEnabled.value = true
                _focusedPane.value = SplitPane.SECONDARY
            } else {
                createNewTab(isPrivate = false, inSecondaryPane = true)
            }
            emitMessage("Vista dividida activada")
        }
    }

    fun openTabInSplitView(tabId: String) {
        if (tabId == _primaryTabId.value) {
            toggleSplitView()
            return
        }
        _secondaryTabId.value = tabId
        _splitEnabled.value = true
        _focusedPane.value = SplitPane.SECONDARY
    }

    fun swapSplitPanes() {
        val p = _primaryTabId.value
        val s = _secondaryTabId.value ?: return
        _primaryTabId.value = s
        _secondaryTabId.value = p
    }

    fun focusPane(pane: SplitPane) {
        _focusedPane.value = pane
    }

    // --- Navigation ---
    fun submitOmniboxInput(rawInput: String) {
        val url = UrlUtils.toNavigableUrl(rawInput, settings.value.searchEngine)
        loadUrlInActiveTab(url)
    }

    fun loadUrlInActiveTab(url: String) {
        focusedTabHolder.value?.loadUrl(url)
    }

    fun openExternalUrl(url: String) {
        val current = focusedTabHolder.value
        if (current != null && current.state.value.isHomePage) {
            current.loadUrl(url)
        } else {
            createNewTab(isPrivate = false, initialUrl = url)
        }
    }

    fun goBack(): Boolean = focusedTabHolder.value?.goBack() ?: false
    fun goForward() = focusedTabHolder.value?.goForward()
    fun reloadOrStop() {
        val holder = focusedTabHolder.value ?: return
        if (holder.state.value.isLoading) holder.stop() else holder.reload()
    }
    fun goHome() = focusedTabHolder.value?.loadUrl(UrlUtils.HOME_URL)

    fun toggleDesktopMode() {
        val holder = focusedTabHolder.value ?: return
        val next = !holder.state.value.desktopMode
        holder.setDesktopMode(next)
        emitMessage(if (next) "Modo escritorio activado" else "Modo móvil activado")
    }

    fun toggleTabForcedDark() {
        val holder = focusedTabHolder.value ?: return
        val next = !holder.state.value.forcedDarkEnabled
        holder.setForcedDark(next)
        emitMessage(if (next) "Modo oscuro web activado" else "Modo oscuro web desactivado")
    }

    fun toggleReaderMode() {
        val holder = focusedTabHolder.value ?: return
        if (holder.state.value.isHomePage) {
            emitMessage("Abre un artículo primero para usar el modo lector")
            return
        }
        holder.toggleReaderMode()
    }

    // --- Integrated Page Translation ---
    fun translateCurrentPage(targetLanguage: TranslateLanguage) {
        val holder = focusedTabHolder.value ?: return
        if (holder.state.value.isHomePage) {
            emitMessage("Abre una página web para traducirla")
            return
        }
        viewModelScope.launch { settingsRepo.setDefaultTranslateLanguage(targetLanguage) }
        holder.requestPageTranslation(targetLanguage)
    }

    fun restoreCurrentPageOriginalLanguage() {
        focusedTabHolder.value?.restoreOriginalTranslation()
        emitMessage("Idioma original restaurado")
    }

    // --- EasyList / uBlock Filter Lists & Per-Site Whitelist ---
    fun toggleFilterPack(pack: FilterPack, enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.toggleFilterPack(pack.id, enabled)
        }
    }

    fun addCustomFilterRule(rawRule: String) {
        val parsed = FilterRuleParser.parseLine(rawRule)
        if (parsed == null) {
            emitMessage("Regla no válida. Usa formato ej: ||ads.ejemplo.com^ o ##.banner")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.filterRuleDao().insert(
                FilterRuleEntity(
                    rawRule = parsed.rawRule,
                    ruleType = parsed.type.name,
                    value = parsed.value,
                    source = "Manual"
                )
            )
            emitMessage("Regla añadida: ${parsed.value}")
        }
    }

    fun importFilterRulesBulk(rawText: String, sourceLabel: String = "Importada") {
        val parsed = FilterRuleParser.parseBulk(rawText, maxRules = 500)
        if (parsed.isEmpty()) {
            emitMessage("No se encontraron reglas EasyList/uBlock válidas")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.filterRuleDao().insertAll(
                parsed.map {
                    FilterRuleEntity(
                        rawRule = it.rawRule,
                        ruleType = it.type.name,
                        value = it.value,
                        source = sourceLabel
                    )
                }
            )
            emitMessage("Se importaron ${parsed.size} reglas de filtro")
        }
    }

    fun importFilterListFromUrl(url: String) {
        viewModelScope.launch {
            emitMessage("Descargando lista de filtros...")
            val result = PageTranslator.fetchRemoteFilterList(url)
            result.fold(
                onSuccess = { body ->
                    importFilterRulesBulk(body, sourceLabel = UrlUtils.extractDisplayHost(url))
                },
                onFailure = { err ->
                    emitMessage("Error al importar lista: ${err.localizedMessage ?: "conexión fallida"}")
                }
            )
        }
    }

    fun toggleCurrentSiteWhitelist() {
        val tab = activeTabState.value
        if (tab.isHomePage) return
        val host = UrlUtils.extractDisplayHost(tab.url).lowercase()
        val alreadyWhitelisted = isCurrentSiteWhitelisted.value
        viewModelScope.launch(Dispatchers.IO) {
            if (alreadyWhitelisted) {
                db.filterRuleDao().deleteWhitelistDomain(host)
                emitMessage("Escudo reactivado en $host")
            } else {
                db.filterRuleDao().insert(
                    FilterRuleEntity(
                        rawRule = "@@||$host^",
                        ruleType = FilterRuleType.ALLOW_DOMAIN.name,
                        value = host,
                        source = "Lista blanca"
                    )
                )
                emitMessage("Escudo pausado en $host (lista blanca)")
            }
        }
    }

    fun toggleFilterRuleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { db.filterRuleDao().setEnabled(id, enabled) }
    }

    fun deleteFilterRule(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { db.filterRuleDao().deleteById(id) }
    }

    fun clearCustomFilterRules() {
        viewModelScope.launch(Dispatchers.IO) {
            db.filterRuleDao().clearAll()
            emitMessage("Reglas personalizadas borradas")
        }
    }

    // --- Find in page ---
    fun openFindInPage() {
        if (activeTabState.value.isHomePage) {
            emitMessage("Abre una página web para buscar texto")
            return
        }
        _findInPage.value = FindInPageState(isVisible = true)
    }

    fun updateFindQuery(query: String) {
        _findInPage.update { it.copy(query = query) }
        focusedTabHolder.value?.findInPage(query, backwards = false) { current, total ->
            _findInPage.update { it.copy(currentMatch = current, totalMatches = total) }
        }
    }

    fun findNext() {
        val q = _findInPage.value.query
        focusedTabHolder.value?.findInPage(q, backwards = false) { current, total ->
            _findInPage.update { it.copy(currentMatch = current, totalMatches = total) }
        }
    }

    fun findPrevious() {
        val q = _findInPage.value.query
        focusedTabHolder.value?.findInPage(q, backwards = true) { current, total ->
            _findInPage.update { it.copy(currentMatch = current, totalMatches = total) }
        }
    }

    fun closeFindInPage() {
        focusedTabHolder.value?.clearFindInPage()
        _findInPage.value = FindInPageState(isVisible = false)
    }

    // --- Omnibox Suggestions ---
    fun updateOmniboxQuery(query: String) {
        suggestionJob?.cancel()
        val clean = query.trim()
        if (clean.length < 2) {
            _suggestions.value = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch(Dispatchers.IO) {
            val bm = db.bookmarkDao().search(clean).map {
                OmniboxSuggestion(it.title, it.url, isBookmark = true)
            }
            val hist = db.historyDao().search(clean).map {
                OmniboxSuggestion(it.title, it.url, isBookmark = false)
            }
            val merged = (bm + hist).distinctBy { it.url }.take(8)
            _suggestions.value = merged
        }
    }

    // --- Google Account & Cloud Sync ---
    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            val result = cloudSync.signInWithGoogle(activity)
            result.fold(
                onSuccess = { emitMessage(it) },
                onFailure = { emitMessage(it.localizedMessage ?: "Error al iniciar sesión") }
            )
        }
    }

    fun signOutFromGoogle() {
        viewModelScope.launch {
            val result = cloudSync.signOut()
            result.fold(
                onSuccess = { emitMessage(it) },
                onFailure = { emitMessage("Error al cerrar sesión") }
            )
        }
    }

    fun syncCloudNow() {
        viewModelScope.launch {
            val result = cloudSync.syncAll()
            result.fold(
                onSuccess = { emitMessage(it) },
                onFailure = { emitMessage(it.localizedMessage ?: "No se pudo sincronizar") }
            )
        }
    }

    // --- Bookmarks, History, Quick Access, Downloads ---
    fun toggleBookmarkCurrentPage() {
        val tab = activeTabState.value
        if (tab.isHomePage) return
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.bookmarkDao().findByUrl(tab.url)
            if (existing != null) {
                db.bookmarkDao().deleteByUrl(tab.url)
                cloudSync.deleteRemoteBookmark(tab.url)
                emitMessage("Marcador eliminado")
            } else {
                val entity = BookmarkEntity(
                    url = tab.url,
                    title = tab.title.ifBlank { UrlUtils.extractDisplayHost(tab.url) }
                )
                db.bookmarkDao().insert(entity)
                cloudSync.pushBookmark(entity)
                emitMessage("Guardado en marcadores")
            }
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = bookmarks.value.firstOrNull { it.id == id }
            db.bookmarkDao().deleteById(id)
            target?.let { cloudSync.deleteRemoteBookmark(it.url) }
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { db.historyDao().deleteById(id) }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            db.historyDao().clearAll()
            cloudSync.clearRemoteHistory()
            emitMessage("Historial borrado")
        }
    }

    fun addQuickAccess(title: String, rawUrl: String) {
        val normalized = UrlUtils.toNavigableUrl(rawUrl, settings.value.searchEngine)
        val palette = listOf(0xFF38BDF8, 0xFF818CF8, 0xFF34D399, 0xFFFB923C, 0xFFF472B6, 0xFFA78BFA)
        val color = palette[(title.hashCode().and(0x7FFFFFFF)) % palette.size]
        val entity = QuickAccessEntity(
            title = title.trim().ifBlank { UrlUtils.extractDisplayHost(normalized) },
            url = normalized,
            badgeColor = color
        )
        viewModelScope.launch(Dispatchers.IO) {
            db.quickAccessDao().insert(entity)
            cloudSync.pushQuickAccess(entity)
            emitMessage("Acceso rápido añadido")
        }
    }

    fun removeQuickAccess(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = quickAccessItems.value.firstOrNull { it.id == id }
            db.quickAccessDao().deleteById(id)
            target?.let { cloudSync.deleteRemoteQuickAccess(it.url) }
        }
    }

    fun enqueueDownload(url: String, mimeType: String, contentDisposition: String?) {
        try {
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(fileName)
                .setDescription("Descargando con Veloce")
                .setMimeType(mimeType)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

            val downloadId = dm.enqueue(request)
            viewModelScope.launch(Dispatchers.IO) {
                db.downloadDao().insert(
                    DownloadEntity(
                        systemDownloadId = downloadId,
                        fileName = fileName,
                        url = url,
                        mimeType = mimeType,
                        status = "Descargando"
                    )
                )
            }
            emitMessage("Descargando $fileName")
        } catch (e: Exception) {
            emitMessage("Error al iniciar descarga: ${e.localizedMessage ?: "URL no soportada"}")
        }
    }

    fun markDownloadComplete(systemDownloadId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.downloadDao().updateStatus(systemDownloadId, "Completado")
        }
    }

    fun deleteDownloadRecord(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { db.downloadDao().deleteById(id) }
    }

    fun clearDownloadRecords() {
        viewModelScope.launch(Dispatchers.IO) { db.downloadDao().clearAll() }
    }

    // --- Quick Burn ---
    fun burnAllBrowsingData() {
        closeFindInPage()
        _splitEnabled.value = false
        _secondaryTabId.value = null
        _focusedPane.value = SplitPane.PRIMARY
        _incognitoLocked.value = false

        _holders.value.forEach { it.close() }
        _holders.value = emptyList()

        viewModelScope.launch(Dispatchers.IO) {
            db.historyDao().clearAll()
        }

        GeckoEngineManager.clearAllBrowsingData {
            viewModelScope.launch(Dispatchers.Main) {
                if (_holders.value.isEmpty()) {
                    createNewTab(isPrivate = false)
                }
                emitMessage("Datos incinerados: cookies, caché, historial y pestañas borrados")
            }
        }
    }

    // --- Settings mutators (auto-synced to cloud when signed in) ---
    private fun pushUpdatedSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            cloudSync.pushSettings(settings.value)
        }
    }

    fun setSearchEngine(engine: SearchEngine) = viewModelScope.launch {
        settingsRepo.setSearchEngine(engine)
        pushUpdatedSettings()
    }
    fun setAdBlockEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setAdBlockEnabled(enabled)
        pushUpdatedSettings()
    }
    fun setHttpsOnlyMode(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setHttpsOnlyMode(enabled)
        pushUpdatedSettings()
    }
    fun setBlockPopups(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setBlockPopups(enabled)
        pushUpdatedSettings()
    }
    fun setForcedDarkWeb(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setForcedDarkWeb(enabled)
        pushUpdatedSettings()
    }
    fun setClearOnExit(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setClearOnExit(enabled)
        pushUpdatedSettings()
    }
    fun setBiometricIncognitoLock(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setBiometricIncognitoLock(enabled)
        if (!enabled) _incognitoLocked.value = false
        pushUpdatedSettings()
    }
    fun setDynamicColors(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setDynamicColors(enabled)
        pushUpdatedSettings()
    }
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch {
        settingsRepo.setThemeMode(mode)
        pushUpdatedSettings()
    }

    // --- Workspaces (v1.2) ---
    fun switchWorkspace(workspaceId: String) {
        if (_workspaces.value.none { it.id == workspaceId }) return
        _activeWorkspaceId.value = workspaceId
        val wsName = _workspaces.value.firstOrNull { it.id == workspaceId }?.name ?: workspaceId
        val existing = _holders.value.firstOrNull { !it.isPrivate && it.state.value.workspaceId == workspaceId }
        if (existing != null) {
            selectTab(existing.id)
        } else {
            createNewTabInternal(isPrivate = false, initialUrl = null, select = true, workspaceId = workspaceId)
        }
        emitMessage("Espacio activo: $wsName")
    }

    // --- Focus Mode & Pomodoro Timer (v1.2) ---
    fun setFocusMode(enabled: Boolean) {
        _focusModeActive.value = enabled
        emitMessage(
            if (enabled) "Modo Concentración activado (redes bloqueadas)"
            else "Modo Concentración desactivado"
        )
    }

    fun toggleFocusMode() {
        setFocusMode(!_focusModeActive.value)
    }

    fun startPomodoro() {
        if (_pomodoroState.value.isRunning) return
        if (!_pomodoroState.value.isBreak && !_focusModeActive.value) {
            _focusModeActive.value = true
        }
        _pomodoroState.update { it.copy(isRunning = true) }
        pomodoroJob?.cancel()
        pomodoroJob = viewModelScope.launch {
            while (_pomodoroState.value.isRunning) {
                delay(1000L)
                val current = _pomodoroState.value
                if (!current.isRunning) break
                if (current.remainingSeconds > 1) {
                    _pomodoroState.update { it.copy(remainingSeconds = it.remainingSeconds - 1) }
                } else {
                    val finishedBreak = current.isBreak
                    val nextBreak = !finishedBreak
                    val nextDuration = if (nextBreak) 5 * 60 else 25 * 60
                    val nextCompleted = if (!finishedBreak) current.completedSessions + 1 else current.completedSessions
                    _pomodoroState.value = PomodoroState(
                        remainingSeconds = nextDuration,
                        isRunning = false,
                        isBreak = nextBreak,
                        completedSessions = nextCompleted
                    )
                    if (nextBreak) {
                        _focusModeActive.value = false
                        emitMessage("¡Sesión Pomodoro completada! Tómate 5 minutos de descanso.")
                    } else {
                        emitMessage("Descanso finalizado. Listo para una nueva sesión de enfoque.")
                    }
                    break
                }
            }
        }
    }

    fun pausePomodoro() {
        pomodoroJob?.cancel()
        pomodoroJob = null
        _pomodoroState.update { it.copy(isRunning = false) }
    }

    fun resetPomodoro() {
        pomodoroJob?.cancel()
        pomodoroJob = null
        _pomodoroState.update {
            it.copy(
                remainingSeconds = if (it.isBreak) 5 * 60 else 25 * 60,
                isRunning = false
            )
        }
    }

    fun togglePomodoroMode() {
        pomodoroJob?.cancel()
        pomodoroJob = null
        _pomodoroState.update {
            val nextBreak = !it.isBreak
            it.copy(
                isBreak = nextBreak,
                isRunning = false,
                remainingSeconds = if (nextBreak) 5 * 60 else 25 * 60
            )
        }
    }

    // --- Quick Notes & To-Do List (v1.2, Room persisted) ---
    fun addNote(title: String, content: String, linkedUrl: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            db.noteDao().insert(
                NoteEntity(
                    title = title.trim().ifBlank { "Nota rápida" },
                    content = content.trim(),
                    linkedUrl = linkedUrl.trim()
                )
            )
            emitMessage("Nota guardada")
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.noteDao().deleteById(id)
        }
    }

    fun addTodo(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.todoDao().insert(TodoEntity(text = clean))
        }
    }

    fun toggleTodo(id: Long, done: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            db.todoDao().setDone(id, done)
        }
    }

    fun deleteTodo(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.todoDao().deleteById(id)
        }
    }

    fun clearCompletedTodos() {
        viewModelScope.launch(Dispatchers.IO) {
            db.todoDao().clearCompleted()
            emitMessage("Tareas completadas eliminadas")
        }
    }

    // --- Read Aloud (Android TTS, v1.2) ---
    fun toggleReadCurrentPageAloud() {
        if (ttsState.value.isSpeaking) {
            stopReadingAloud()
            return
        }
        val holder = focusedTabHolder.value ?: return
        if (holder.state.value.isHomePage) {
            emitMessage("Abre un artículo o página web para leerlo en voz alta")
            return
        }
        holder.requestArticleTextForTts()
    }

    fun stopReadingAloud() {
        pageSpeaker.stop()
        emitMessage("Lectura en voz alta detenida")
    }

    fun handleAppExitIfConfigured() {
        if (settings.value.clearOnExit) {
            viewModelScope.launch(Dispatchers.IO) {
                db.historyDao().clearAll()
            }
            GeckoEngineManager.clearAllBrowsingData()
        }
    }

    fun showToastMessage(text: String) = emitMessage(text)

    private fun emitMessage(text: String) {
        _snackbarMessages.tryEmit(text)
    }

    override fun onCleared() {
        pomodoroJob?.cancel()
        pageSpeaker.shutdown()
        GeckoEngineManager.removeAdBlockedListener(adBlockedListener)
        _holders.value.forEach { it.close() }
        super.onCleared()
    }
}
