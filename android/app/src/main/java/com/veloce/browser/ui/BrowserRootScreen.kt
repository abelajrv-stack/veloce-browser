package com.veloce.browser.ui

import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veloce.browser.engine.BrowserTabState
import com.veloce.browser.engine.TabSessionHolder
import com.veloce.browser.ui.components.BottomBrowserBar
import com.veloce.browser.ui.components.GeckoViewHost
import com.veloce.browser.ui.screens.HomeScreen
import com.veloce.browser.ui.sheets.BrowserPromptDialog
import com.veloce.browser.ui.sheets.BurnConfirmationDialog
import com.veloce.browser.ui.sheets.FilterListsSheet
import com.veloce.browser.ui.sheets.IncognitoLockOverlay
import com.veloce.browser.ui.sheets.LibrarySheet
import com.veloce.browser.ui.sheets.LibraryTab
import com.veloce.browser.ui.sheets.OmniboxOverlay
import com.veloce.browser.ui.sheets.ProductivitySheet
import com.veloce.browser.ui.sheets.SettingsSheet
import com.veloce.browser.ui.sheets.SiteShieldSheet
import com.veloce.browser.ui.sheets.TabSwitcherSheet
import com.veloce.browser.ui.sheets.ToolsMenuSheet
import com.veloce.browser.ui.sheets.TranslateSheet
import com.veloce.browser.sync.CloudAccountState
import com.veloce.browser.ui.theme.VeloceTheme
import com.veloce.browser.ui.tools.QrScannerDialog
import com.veloce.browser.ui.tools.QrShareDialog
import com.veloce.browser.util.UrlUtils
import com.veloce.browser.viewmodel.BrowserViewModel
import com.veloce.browser.viewmodel.SplitPane

@Composable
fun BrowserRootScreen(
    viewModel: BrowserViewModel,
    onRequestEnterPip: () -> Unit,
    onRequestBiometricUnlock: () -> Unit,
    onRequestGoogleSignIn: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cloudAccount by viewModel.cloudAccount.collectAsStateWithLifecycle()
    val totalBlocked by viewModel.totalBlockedCount.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTabState.collectAsStateWithLifecycle()
    val primaryHolder by viewModel.primaryTabHolder.collectAsStateWithLifecycle()
    val secondaryHolder by viewModel.secondaryTabHolder.collectAsStateWithLifecycle()
    val primaryTab by viewModel.primaryTabState.collectAsStateWithLifecycle()
    val secondaryTab by viewModel.secondaryTabState.collectAsStateWithLifecycle()
    val allTabs by viewModel.allTabStates.collectAsStateWithLifecycle()
    val splitEnabled by viewModel.splitEnabled.collectAsStateWithLifecycle()
    val focusedPane by viewModel.focusedPane.collectAsStateWithLifecycle()
    val inPipMode by viewModel.inPipMode.collectAsStateWithLifecycle()
    val incognitoLocked by viewModel.incognitoLocked.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isActiveBookmarked.collectAsStateWithLifecycle()
    val isSiteWhitelisted by viewModel.isCurrentSiteWhitelisted.collectAsStateWithLifecycle()
    val findState by viewModel.findInPage.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val activePrompt by viewModel.activePrompt.collectAsStateWithLifecycle()

    val workspaces by viewModel.workspaces.collectAsStateWithLifecycle()
    val activeWorkspaceId by viewModel.activeWorkspaceId.collectAsStateWithLifecycle()
    val focusModeActive by viewModel.focusModeActive.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val todos by viewModel.todos.collectAsStateWithLifecycle()

    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val quickAccess by viewModel.quickAccessItems.collectAsStateWithLifecycle()
    val filterRules by viewModel.filterRules.collectAsStateWithLifecycle()

    var showOmnibox by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var activeLibraryTab by remember { mutableStateOf<LibraryTab?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showFilterLists by remember { mutableStateOf(false) }
    var showTranslateSheet by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var showQrShare by remember { mutableStateOf(false) }
    var showProductivity by remember { mutableStateOf(false) }
    var showBurnDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isCurrentViewLocked = incognitoLocked && activeTab.isPrivate

    BackHandler(enabled = showOmnibox || findState.isVisible || activeTab.canGoBack || !activeTab.isHomePage || splitEnabled) {
        when {
            showOmnibox -> showOmnibox = false
            findState.isVisible -> viewModel.closeFindInPage()
            viewModel.goBack() -> Unit
            splitEnabled -> viewModel.toggleSplitView()
        }
    }

    VeloceTheme(
        themeMode = settings.themeMode,
        dynamicColors = settings.dynamicColors,
        isPrivateMode = activeTab.isPrivate
    ) {
        // Pure PiP video viewport with zero UI chrome
        if (inPipMode) {
            val pipHolder = if (splitEnabled && focusedPane == SplitPane.SECONDARY && secondaryHolder != null) {
                secondaryHolder
            } else {
                primaryHolder
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                pipHolder?.let {
                    GeckoViewHost(session = it.session, modifier = Modifier.fillMaxSize())
                }
            }
            return@VeloceTheme
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!activeTab.isFullScreen && !isCurrentViewLocked) {
                    BottomBrowserBar(
                        tab = activeTab,
                        tabCount = allTabs.size,
                        adBlockEnabled = settings.adBlockEnabled,
                        findState = findState,
                        ttsState = ttsState,
                        focusModeActive = focusModeActive,
                        pomodoroState = pomodoroState,
                        onStopTts = { viewModel.stopReadingAloud() },
                        onOpenProductivity = { showProductivity = true },
                        onOmniboxClick = { showOmnibox = true },
                        onSwipeTab = { direction -> viewModel.switchAdjacentTab(direction) },
                        onShieldClick = { showShieldSheet = true },
                        onReaderClick = { viewModel.toggleReaderMode() },
                        onReloadOrStopClick = { viewModel.reloadOrStop() },
                        onOpenTranslateSheet = { showTranslateSheet = true },
                        onRestoreOriginalLang = { viewModel.restoreCurrentPageOriginalLanguage() },
                        onBackClick = { viewModel.goBack() },
                        onForwardClick = { viewModel.goForward() },
                        onHomeClick = { viewModel.goHome() },
                        onTabsClick = { showTabSwitcher = true },
                        onBurnClick = { showBurnDialog = true },
                        onMenuClick = { showToolsMenu = true },
                        onFindQueryChange = { viewModel.updateFindQuery(it) },
                        onFindNext = { viewModel.findNext() },
                        onFindPrev = { viewModel.findPrevious() },
                        onCloseFind = { viewModel.closeFindInPage() }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .then(
                        if (!activeTab.isFullScreen) {
                            Modifier
                                .statusBarsPadding()
                                .padding(bottom = innerPadding.calculateBottomPadding())
                        } else {
                            Modifier
                        }
                    )
            ) {
                val handleAccountPillClick: () -> Unit = {
                    if (cloudAccount.isSignedIn) {
                        showSettings = true
                    } else {
                        onRequestGoogleSignIn()
                    }
                }
                if (isCurrentViewLocked) {
                    IncognitoLockOverlay(
                        onUnlockClick = onRequestBiometricUnlock,
                        onSwitchToNormal = { viewModel.switchBackToNormalTab() }
                    )
                } else if (splitEnabled && primaryHolder != null && secondaryHolder != null && primaryTab != null && secondaryTab != null) {
                    if (isLandscape) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            BrowserViewportPane(
                                holder = primaryHolder!!,
                                tab = primaryTab!!,
                                isFocused = focusedPane == SplitPane.PRIMARY,
                                showFocusFrame = true,
                                onFocus = { viewModel.focusPane(SplitPane.PRIMARY) },
                                settings = settings,
                                cloudAccount = cloudAccount,
                                totalBlocked = totalBlocked,
                                quickAccess = quickAccess,
                                workspaces = workspaces,
                                activeWorkspaceId = activeWorkspaceId,
                                focusModeActive = focusModeActive,
                                viewModel = viewModel,
                                onAccountClick = handleAccountPillClick,
                                onOpenProductivity = { showProductivity = true },
                                onOpenQr = { showQrScanner = true },
                                onOpenLibrary = { activeLibraryTab = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            SplitDividerBar(
                                isVertical = true,
                                primaryLabel = UrlUtils.extractDisplayHost(primaryTab!!.url),
                                secondaryLabel = UrlUtils.extractDisplayHost(secondaryTab!!.url),
                                onSwap = { viewModel.swapSplitPanes() },
                                onCloseSplit = { viewModel.toggleSplitView() }
                            )
                            BrowserViewportPane(
                                holder = secondaryHolder!!,
                                tab = secondaryTab!!,
                                isFocused = focusedPane == SplitPane.SECONDARY,
                                showFocusFrame = true,
                                onFocus = { viewModel.focusPane(SplitPane.SECONDARY) },
                                settings = settings,
                                cloudAccount = cloudAccount,
                                totalBlocked = totalBlocked,
                                quickAccess = quickAccess,
                                workspaces = workspaces,
                                activeWorkspaceId = activeWorkspaceId,
                                focusModeActive = focusModeActive,
                                viewModel = viewModel,
                                onAccountClick = handleAccountPillClick,
                                onOpenProductivity = { showProductivity = true },
                                onOpenQr = { showQrScanner = true },
                                onOpenLibrary = { activeLibraryTab = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            BrowserViewportPane(
                                holder = primaryHolder!!,
                                tab = primaryTab!!,
                                isFocused = focusedPane == SplitPane.PRIMARY,
                                showFocusFrame = true,
                                onFocus = { viewModel.focusPane(SplitPane.PRIMARY) },
                                settings = settings,
                                cloudAccount = cloudAccount,
                                totalBlocked = totalBlocked,
                                quickAccess = quickAccess,
                                workspaces = workspaces,
                                activeWorkspaceId = activeWorkspaceId,
                                focusModeActive = focusModeActive,
                                viewModel = viewModel,
                                onAccountClick = handleAccountPillClick,
                                onOpenProductivity = { showProductivity = true },
                                onOpenQr = { showQrScanner = true },
                                onOpenLibrary = { activeLibraryTab = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                            SplitDividerBar(
                                isVertical = false,
                                primaryLabel = UrlUtils.extractDisplayHost(primaryTab!!.url),
                                secondaryLabel = UrlUtils.extractDisplayHost(secondaryTab!!.url),
                                onSwap = { viewModel.swapSplitPanes() },
                                onCloseSplit = { viewModel.toggleSplitView() }
                            )
                            BrowserViewportPane(
                                holder = secondaryHolder!!,
                                tab = secondaryTab!!,
                                isFocused = focusedPane == SplitPane.SECONDARY,
                                showFocusFrame = true,
                                onFocus = { viewModel.focusPane(SplitPane.SECONDARY) },
                                settings = settings,
                                cloudAccount = cloudAccount,
                                totalBlocked = totalBlocked,
                                quickAccess = quickAccess,
                                workspaces = workspaces,
                                activeWorkspaceId = activeWorkspaceId,
                                focusModeActive = focusModeActive,
                                viewModel = viewModel,
                                onAccountClick = handleAccountPillClick,
                                onOpenProductivity = { showProductivity = true },
                                onOpenQr = { showQrScanner = true },
                                onOpenLibrary = { activeLibraryTab = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                } else if (primaryHolder != null && primaryTab != null) {
                    BrowserViewportPane(
                        holder = primaryHolder!!,
                        tab = primaryTab!!,
                        isFocused = true,
                        showFocusFrame = false,
                        onFocus = {},
                        settings = settings,
                        cloudAccount = cloudAccount,
                        totalBlocked = totalBlocked,
                        quickAccess = quickAccess,
                        workspaces = workspaces,
                        activeWorkspaceId = activeWorkspaceId,
                        focusModeActive = focusModeActive,
                        viewModel = viewModel,
                        onAccountClick = handleAccountPillClick,
                        onOpenProductivity = { showProductivity = true },
                        onOpenQr = { showQrScanner = true },
                        onOpenLibrary = { activeLibraryTab = it },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (showOmnibox) {
            OmniboxOverlay(
                initialUrl = activeTab.url,
                suggestions = suggestions,
                searchEngineName = settings.searchEngine.displayName,
                onQueryChange = { viewModel.updateOmniboxQuery(it) },
                onSubmit = { input ->
                    showOmnibox = false
                    viewModel.submitOmniboxInput(input)
                },
                onOpenQrScanner = { showQrScanner = true },
                onDismiss = { showOmnibox = false }
            )
        }

        if (showShieldSheet) {
            SiteShieldSheet(
                tab = activeTab,
                settings = settings,
                totalBlockedCount = totalBlocked,
                isSiteWhitelisted = isSiteWhitelisted,
                onToggleAdBlock = { viewModel.setAdBlockEnabled(it) },
                onToggleHttpsOnly = { viewModel.setHttpsOnlyMode(it) },
                onTogglePopupBlocker = { viewModel.setBlockPopups(it) },
                onToggleSiteWhitelist = { viewModel.toggleCurrentSiteWhitelist() },
                onOpenFilterLists = { showFilterLists = true },
                onDismiss = { showShieldSheet = false }
            )
        }

        if (showTabSwitcher) {
            TabSwitcherSheet(
                tabs = allTabs,
                activeTabId = activeTab.id,
                workspaces = workspaces,
                activeWorkspaceId = activeWorkspaceId,
                onSelectWorkspace = { viewModel.switchWorkspace(it) },
                onSelectTab = { viewModel.selectTab(it) },
                onCloseTab = { viewModel.closeTab(it) },
                onOpenInSplit = { viewModel.openTabInSplitView(it) },
                onNewTab = { isPrivate -> viewModel.createNewTab(isPrivate = isPrivate) },
                onCloseAll = { privateOnly -> viewModel.closeAllTabs(privateOnly) },
                onDismiss = { showTabSwitcher = false }
            )
        }

        if (showToolsMenu) {
            ToolsMenuSheet(
                tab = activeTab,
                isBookmarked = isBookmarked,
                splitEnabled = splitEnabled,
                focusModeActive = focusModeActive,
                isReadingAloud = ttsState.isSpeaking,
                settings = settings,
                onToggleBookmark = { viewModel.toggleBookmarkCurrentPage() },
                onToggleDesktop = { viewModel.toggleDesktopMode() },
                onToggleDarkWeb = { viewModel.toggleTabForcedDark() },
                onToggleReader = { viewModel.toggleReaderMode() },
                onToggleSplitView = { viewModel.toggleSplitView() },
                onOpenTranslate = { showTranslateSheet = true },
                onEnterPip = onRequestEnterPip,
                onOpenFilterLists = { showFilterLists = true },
                onOpenFindInPage = { viewModel.openFindInPage() },
                onOpenQrScanner = { showQrScanner = true },
                onOpenQrShare = {
                    if (activeTab.isHomePage) {
                        viewModel.showToastMessage("Abre una página web primero para generar su QR")
                    } else {
                        showQrShare = true
                    }
                },
                onToggleReadAloud = { viewModel.toggleReadCurrentPageAloud() },
                onOpenProductivity = { showProductivity = true },
                onToggleFocusMode = { viewModel.toggleFocusMode() },
                onShareCurrentPage = {
                    if (!activeTab.isHomePage) {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                            putExtra(Intent.EXTRA_TEXT, activeTab.url)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Compartir página"))
                    }
                },
                onOpenBookmarks = { activeLibraryTab = LibraryTab.BOOKMARKS },
                onOpenHistory = { activeLibraryTab = LibraryTab.HISTORY },
                onOpenDownloads = { activeLibraryTab = LibraryTab.DOWNLOADS },
                onOpenSettings = { showSettings = true },
                onRequestBurn = { showBurnDialog = true },
                onDismiss = { showToolsMenu = false }
            )
        }

        if (showProductivity) {
            ProductivitySheet(
                focusModeActive = focusModeActive,
                pomodoroState = pomodoroState,
                notes = notes,
                todos = todos,
                currentUrl = activeTab.url,
                currentTitle = activeTab.title,
                onToggleFocusMode = { viewModel.setFocusMode(it) },
                onStartPomodoro = { viewModel.startPomodoro() },
                onPausePomodoro = { viewModel.pausePomodoro() },
                onResetPomodoro = { viewModel.resetPomodoro() },
                onTogglePomodoroMode = { viewModel.togglePomodoroMode() },
                onAddNote = { title, content, url -> viewModel.addNote(title, content, url) },
                onDeleteNote = { viewModel.deleteNote(it) },
                onOpenUrl = { viewModel.loadUrlInActiveTab(it) },
                onAddTodo = { viewModel.addTodo(it) },
                onToggleTodo = { id, done -> viewModel.toggleTodo(id, done) },
                onDeleteTodo = { viewModel.deleteTodo(it) },
                onClearCompletedTodos = { viewModel.clearCompletedTodos() },
                onDismiss = { showProductivity = false }
            )
        }

        if (showQrShare && !activeTab.isHomePage) {
            QrShareDialog(
                title = activeTab.title,
                url = activeTab.url,
                onCopied = { viewModel.showToastMessage("Enlace copiado al portapapeles") },
                onDismiss = { showQrShare = false }
            )
        }

        if (showFilterLists) {
            FilterListsSheet(
                enabledPacks = settings.enabledFilterPacks,
                customRules = filterRules,
                onTogglePack = { pack, enabled -> viewModel.toggleFilterPack(pack, enabled) },
                onAddRule = { viewModel.addCustomFilterRule(it) },
                onImportFromUrl = { viewModel.importFilterListFromUrl(it) },
                onToggleRule = { id, enabled -> viewModel.toggleFilterRuleEnabled(id, enabled) },
                onDeleteRule = { viewModel.deleteFilterRule(it) },
                onClearAllRules = { viewModel.clearCustomFilterRules() },
                onDismiss = { showFilterLists = false }
            )
        }

        if (showTranslateSheet) {
            TranslateSheet(
                translationState = activeTab.translation,
                defaultLanguage = settings.defaultTranslateLanguage,
                onTranslateTo = { viewModel.translateCurrentPage(it) },
                onRestoreOriginal = { viewModel.restoreCurrentPageOriginalLanguage() },
                onDismiss = { showTranslateSheet = false }
            )
        }

        activeLibraryTab?.let { selectedLibrary ->
            LibrarySheet(
                initialTab = selectedLibrary,
                bookmarks = bookmarks,
                history = history,
                downloads = downloads,
                onSelectTab = { activeLibraryTab = it },
                onOpenUrl = { viewModel.loadUrlInActiveTab(it) },
                onDeleteBookmark = { viewModel.deleteBookmark(it) },
                onDeleteHistory = { viewModel.deleteHistoryItem(it) },
                onClearHistory = { viewModel.clearHistory() },
                onDeleteDownload = { viewModel.deleteDownloadRecord(it) },
                onClearDownloads = { viewModel.clearDownloadRecords() },
                onDismiss = { activeLibraryTab = null }
            )
        }

        if (showSettings) {
            SettingsSheet(
                settings = settings,
                cloudAccount = cloudAccount,
                customRulesCount = filterRules.size,
                onSignInWithGoogle = onRequestGoogleSignIn,
                onSyncNow = { viewModel.syncCloudNow() },
                onSignOut = { viewModel.signOutFromGoogle() },
                onSearchEngineSelected = { viewModel.setSearchEngine(it) },
                onAdBlockChanged = { viewModel.setAdBlockEnabled(it) },
                onHttpsOnlyChanged = { viewModel.setHttpsOnlyMode(it) },
                onBlockPopupsChanged = { viewModel.setBlockPopups(it) },
                onForcedDarkWebChanged = { viewModel.setForcedDarkWeb(it) },
                onClearOnExitChanged = { viewModel.setClearOnExit(it) },
                onBiometricLockChanged = { viewModel.setBiometricIncognitoLock(it) },
                onOpenFilterLists = { showFilterLists = true },
                onDynamicColorsChanged = { viewModel.setDynamicColors(it) },
                onThemeModeSelected = { viewModel.setThemeMode(it) },
                onDismiss = { showSettings = false }
            )
        }

        if (showQrScanner) {
            QrScannerDialog(
                onResult = { scanned ->
                    showQrScanner = false
                    viewModel.submitOmniboxInput(scanned)
                },
                onDismiss = { showQrScanner = false }
            )
        }

        if (showBurnDialog) {
            BurnConfirmationDialog(
                onConfirmBurn = { viewModel.burnAllBrowsingData() },
                onDismiss = { showBurnDialog = false }
            )
        }

        activePrompt?.let { prompt ->
            BrowserPromptDialog(
                request = prompt,
                onDismiss = { viewModel.dismissPrompt() }
            )
        }
    }
}

@Composable
private fun BrowserViewportPane(
    holder: TabSessionHolder,
    tab: BrowserTabState,
    isFocused: Boolean,
    showFocusFrame: Boolean,
    onFocus: () -> Unit,
    settings: com.veloce.browser.data.BrowserSettings,
    cloudAccount: CloudAccountState,
    totalBlocked: Int,
    quickAccess: List<com.veloce.browser.data.QuickAccessEntity>,
    workspaces: List<com.veloce.browser.data.WorkspaceModel>,
    activeWorkspaceId: String,
    focusModeActive: Boolean,
    viewModel: BrowserViewModel,
    onAccountClick: () -> Unit,
    onOpenProductivity: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenLibrary: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderMod = if (showFocusFrame) {
        Modifier.border(
            BorderStroke(
                width = if (isFocused) 2.dp else 0.5.dp,
                color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )
        )
    } else {
        Modifier
    }

    Box(modifier = modifier.then(borderMod)) {
        if (tab.isHomePage) {
            HomeScreen(
                isPrivate = tab.isPrivate,
                settings = settings,
                cloudAccount = cloudAccount,
                totalBlockedCount = totalBlocked,
                quickAccessItems = quickAccess,
                workspaces = workspaces,
                activeWorkspaceId = activeWorkspaceId,
                focusModeActive = focusModeActive,
                onSelectWorkspace = { viewModel.switchWorkspace(it) },
                onOpenProductivity = onOpenProductivity,
                onToggleFocusMode = { viewModel.toggleFocusMode() },
                onOpenUrl = { url ->
                    onFocus()
                    holder.loadUrl(url)
                },
                onAddQuickAccess = { title, url -> viewModel.addQuickAccess(title, url) },
                onRemoveQuickAccess = { id -> viewModel.removeQuickAccess(id) },
                onAccountClick = onAccountClick,
                onNewIncognitoTab = { viewModel.createNewTab(isPrivate = true) },
                onOpenQrScanner = onOpenQr,
                onToggleSplitView = { viewModel.toggleSplitView() },
                onOpenBookmarks = { onOpenLibrary(LibraryTab.BOOKMARKS) },
                onOpenHistory = { onOpenLibrary(LibraryTab.HISTORY) },
                onOpenDownloads = { onOpenLibrary(LibraryTab.DOWNLOADS) }
            )
        } else {
            GeckoViewHost(
                session = holder.session,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showFocusFrame) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clickable(onClick = onFocus),
                shape = MaterialTheme.shapes.small,
                color = if (isFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
                }
            ) {
                Text(
                    text = if (isFocused) "Activo" else "Tocar para enfocar",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isFocused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun SplitDividerBar(
    isVertical: Boolean,
    primaryLabel: String,
    secondaryLabel: String,
    onSwap: () -> Unit,
    onCloseSplit: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 4.dp
    ) {
        if (isVertical) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(36.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = onSwap, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.SwapVert, contentDescription = "Intercambiar paneles", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onCloseSplit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar vista dividida", modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Vista dividida: $primaryLabel  |  $secondaryLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onSwap, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.SwapVert, contentDescription = "Intercambiar paneles", modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onCloseSplit, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar vista dividida", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}
