package com.veloce.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veloce.browser.data.BrowserPromptRequest
import com.veloce.browser.data.BrowserSettings
import com.veloce.browser.data.WorkspaceModel
import com.veloce.browser.engine.BrowserTabState
import com.veloce.browser.util.UrlUtils
import com.veloce.browser.viewmodel.OmniboxSuggestion

/**
 * Full-screen bottom-anchored Omnibox overlay for comfortable one-handed typing,
 * live history/bookmark autocomplete, clipboard paste-and-go, and QR scanning.
 */
@Composable
fun OmniboxOverlay(
    initialUrl: String,
    suggestions: List<OmniboxSuggestion>,
    searchEngineName: String,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember {
        mutableStateOf(if (UrlUtils.isHomeUrl(initialUrl)) "" else initialUrl)
    }
    val focusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    val clipboardText = remember { clipboard.getText()?.text?.trim().orEmpty() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with quick close & QR button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Buscar con $searchEngineName",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Row {
                    IconButton(onClick = {
                        onDismiss()
                        onOpenQrScanner()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Escanear QR",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                    }
                }
            }

            // Paste & Go pill if clipboard contains text
            if (clipboardText.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSubmit(clipboardText) },
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPasteGo,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pegar e ir",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = clipboardText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Autocomplete suggestions list (anchored bottom-up near thumb)
            LazyColumn(
                modifier = Modifier.weight(1f),
                reverseLayout = true,
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(suggestions, key = { it.url }) { item ->
                    ListItem(
                        headlineContent = {
                            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                item.url,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = if (item.isBookmark) Icons.Rounded.Bookmark else Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.clickable { onSubmit(item.url) }
                    )
                }
            }

            // Bottom-anchored input field for thumb reach
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        onQueryChange(it)
                    },
                    placeholder = { Text("Buscar o escribir URL...") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (text.isNotEmpty()) {
                            IconButton(onClick = {
                                text = ""
                                onQueryChange("")
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit(text) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .focusRequester(focusRequester)
                )
            }
        }
    }
}

/**
 * Interactive Site Privacy & Shield Dashboard sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteShieldSheet(
    tab: BrowserTabState,
    settings: BrowserSettings,
    totalBlockedCount: Int,
    isSiteWhitelisted: Boolean,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleHttpsOnly: (Boolean) -> Unit,
    onTogglePopupBlocker: (Boolean) -> Unit,
    onToggleSiteWhitelist: () -> Unit,
    onOpenFilterLists: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Escudo de Privacidad Veloce",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (tab.isHomePage) "Protección global activa" else UrlUtils.extractDisplayHost(tab.url),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!tab.isHomePage) {
                val isSecure = tab.security.isSecure || UrlUtils.isHttps(tab.url)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSecure) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (isSecure) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isSecure) "Conexión cifrada (HTTPS)" else "Conexión no cifrada (HTTP)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (tab.security.issuer.isNotBlank()) {
                                Text(
                                    text = "Certificado emitido por ${tab.security.issuer}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShieldMetricCard(
                    value = "${tab.blockedTrackersOnPage}",
                    label = "En esta página",
                    modifier = Modifier.weight(1f)
                )
                ShieldMetricCard(
                    value = "${tab.blockedPopupsOnPage}",
                    label = "Pop-ups bloqueados",
                    modifier = Modifier.weight(1f)
                )
                ShieldMetricCard(
                    value = "$totalBlockedCount",
                    label = "Total histórico",
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider()

            ShieldToggleRow(
                title = "Bloqueador de anuncios y rastreadores",
                subtitle = "Bloqueo en red + filtros cosméticos + anti-fingerprinting",
                checked = settings.adBlockEnabled,
                onCheckedChange = onToggleAdBlock
            )
            if (!tab.isHomePage) {
                ShieldToggleRow(
                    title = "Pausar escudo en este sitio",
                    subtitle = "Añade ${UrlUtils.extractDisplayHost(tab.url)} a tu lista blanca",
                    checked = isSiteWhitelisted,
                    onCheckedChange = { onToggleSiteWhitelist() }
                )
            }
            ShieldToggleRow(
                title = "Forzar HTTPS (HTTPS-Only)",
                subtitle = "Actualiza todas las conexiones a HTTPS seguro automáticamente",
                checked = settings.httpsOnlyMode,
                onCheckedChange = onToggleHttpsOnly
            )
            ShieldToggleRow(
                title = "Bloquear ventanas emergentes (pop-ups)",
                subtitle = "Impide redirecciones y ventanas automáticas no solicitadas",
                checked = settings.blockPopups,
                onCheckedChange = onTogglePopupBlocker
            )

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenFilterLists()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.FilterList, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Gestionar listas EasyList / uBlock")
            }
        }
    }
}

@Composable
private fun ShieldMetricCard(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Multi-tab grid switcher supporting Normal & Real Incognito tabs + Split View launch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherSheet(
    tabs: List<BrowserTabState>,
    activeTabId: String,
    workspaces: List<WorkspaceModel> = WorkspaceModel.DEFAULTS,
    activeWorkspaceId: String = "personal",
    onSelectWorkspace: (String) -> Unit = {},
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenInSplit: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onCloseAll: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val activeIsPrivate = tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true
    var showPrivateSection by remember { mutableStateOf(activeIsPrivate) }
    var selectedWorkspaceFilter by remember { mutableStateOf(activeWorkspaceId) }

    val allNormalTabs = tabs.filter { !it.isPrivate }
    val normalTabs = allNormalTabs.filter { it.workspaceId == selectedWorkspaceFilter }
    val privateTabs = tabs.filter { it.isPrivate }
    val displayed = if (showPrivateSection) privateTabs else normalTabs

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            // Segmented Switch: Normal vs Incognito
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !showPrivateSection,
                    onClick = { showPrivateSection = false },
                    label = { Text("Normales (${allNormalTabs.size})") },
                    leadingIcon = { Icon(Icons.Rounded.Public, null, Modifier.size(18.dp)) }
                )
                FilterChip(
                    selected = showPrivateSection,
                    onClick = { showPrivateSection = true },
                    label = { Text("Incógnito (${privateTabs.size})") },
                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(18.dp)) }
                )
                Spacer(Modifier.weight(1f))
                if (displayed.isNotEmpty()) {
                    IconButton(onClick = { onCloseAll(showPrivateSection) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Cerrar todas"
                        )
                    }
                }
            }

            if (!showPrivateSection) {
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(workspaces, key = { it.id }) { ws ->
                        val count = allNormalTabs.count { it.workspaceId == ws.id }
                        FilterChip(
                            selected = selectedWorkspaceFilter == ws.id,
                            onClick = {
                                selectedWorkspaceFilter = ws.id
                                onSelectWorkspace(ws.id)
                            },
                            label = { Text("${ws.name} ($count)", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(ws.colorHex))
                                )
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (showPrivateSection) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (showPrivateSection) {
                                "Sin pestañas de incógnito abiertas"
                            } else {
                                "Sin pestañas en este espacio de trabajo"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayed, key = { it.id }) { tab ->
                        val isSelected = tab.id == activeTabId
                        Card(
                            onClick = {
                                onSelectTab(tab.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(18.dp),
                            border = if (isSelected) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Row {
                                        IconButton(
                                            onClick = {
                                                onOpenInSplit(tab.id)
                                                onDismiss()
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Splitscreen,
                                                contentDescription = "Abrir en vista dividida",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onCloseTab(tab.id) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Cerrar pestaña",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = tab.title.ifBlank { "Nueva pestaña" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = UrlUtils.extractDisplayHost(tab.url),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Bottom Thumb-Reachable Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onNewTab(false)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nueva pestaña")
                }
                OutlinedButton(
                    onClick = {
                        onNewTab(true)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Incógnito")
                }
            }
        }
    }
}

/**
 * Thumb-friendly Material 3 Tools Menu Bottom Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsMenuSheet(
    tab: BrowserTabState,
    isBookmarked: Boolean,
    splitEnabled: Boolean,
    focusModeActive: Boolean = false,
    isReadingAloud: Boolean = false,
    settings: BrowserSettings,
    onToggleBookmark: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleDarkWeb: () -> Unit,
    onToggleReader: () -> Unit,
    onToggleSplitView: () -> Unit,
    onOpenTranslate: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenFilterLists: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenQrShare: () -> Unit = {},
    onToggleReadAloud: () -> Unit = {},
    onOpenProductivity: () -> Unit = {},
    onToggleFocusMode: () -> Unit = {},
    onShareCurrentPage: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestBurn: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Herramientas de Veloce",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            // Quick-Toggle Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolTile(
                        label = if (isBookmarked) "Guardado" else "Marcador",
                        icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        active = isBookmarked,
                        onClick = { onToggleBookmark(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Escritorio",
                        icon = Icons.Rounded.DesktopWindows,
                        active = tab.desktopMode,
                        onClick = { onToggleDesktop(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Oscuro web",
                        icon = Icons.Rounded.DarkMode,
                        active = tab.forcedDarkEnabled || settings.forcedDarkWeb,
                        onClick = { onToggleDarkWeb(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolTile(
                        label = "Modo lector",
                        icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
                        active = tab.readerModeActive,
                        onClick = { onToggleReader(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = if (isReadingAloud) "Detener voz" else "Leer en voz",
                        icon = Icons.Rounded.RecordVoiceOver,
                        active = isReadingAloud,
                        onClick = { onToggleReadAloud(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Traducir",
                        icon = Icons.Rounded.Translate,
                        active = tab.translation.isTranslated,
                        onClick = { onDismiss(); onOpenTranslate() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolTile(
                        label = "Productividad",
                        icon = Icons.Rounded.SelfImprovement,
                        active = focusModeActive,
                        onClick = { onDismiss(); onOpenProductivity() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Concentración",
                        icon = Icons.Rounded.DoNotDisturbOn,
                        active = focusModeActive,
                        onClick = { onToggleFocusMode(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "QR de página",
                        icon = Icons.Rounded.QrCode2,
                        active = false,
                        onClick = { onDismiss(); onOpenQrShare() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolTile(
                        label = "Vista dividida",
                        icon = Icons.Rounded.Splitscreen,
                        active = splitEnabled,
                        onClick = { onToggleSplitView(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Buscar texto",
                        icon = Icons.Rounded.FindInPage,
                        active = false,
                        onClick = { onDismiss(); onOpenFindInPage() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Escáner QR",
                        icon = Icons.Rounded.QrCodeScanner,
                        active = false,
                        onClick = { onDismiss(); onOpenQrScanner() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolTile(
                        label = "Mini-ventana",
                        icon = Icons.Rounded.PictureInPictureAlt,
                        active = false,
                        onClick = { onDismiss(); onEnterPip() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Filtros uBlock",
                        icon = Icons.Rounded.FilterList,
                        active = settings.adBlockEnabled,
                        onClick = { onDismiss(); onOpenFilterLists() },
                        modifier = Modifier.weight(1f)
                    )
                    ToolTile(
                        label = "Compartir",
                        icon = Icons.Rounded.Share,
                        active = false,
                        onClick = { onDismiss(); onShareCurrentPage() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider()

            // Navigation Rows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryShortcutChip("Marcadores", Icons.Rounded.Bookmarks, Modifier.weight(1f)) {
                    onDismiss(); onOpenBookmarks()
                }
                LibraryShortcutChip("Historial", Icons.Rounded.History, Modifier.weight(1f)) {
                    onDismiss(); onOpenHistory()
                }
                LibraryShortcutChip("Descargas", Icons.Rounded.Download, Modifier.weight(1f)) {
                    onDismiss(); onOpenDownloads()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onDismiss(); onOpenSettings() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Settings, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ajustes")
                }
                Button(
                    onClick = { onDismiss(); onRequestBurn() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Incinerar")
                }
            }
        }
    }
}

@Composable
private fun ToolTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(74.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LibraryShortcutChip(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
fun BrowserPromptDialog(
    request: BrowserPromptRequest,
    onDismiss: () -> Unit
) {
    when (request) {
        is BrowserPromptRequest.Alert -> {
            AlertDialog(
                onDismissRequest = {
                    request.onDismiss()
                    onDismiss()
                },
                title = { Text(request.title) },
                text = { Text(request.message) },
                confirmButton = {
                    TextButton(onClick = {
                        request.onDismiss()
                        onDismiss()
                    }) { Text("Aceptar") }
                }
            )
        }
        is BrowserPromptRequest.Confirm -> {
            AlertDialog(
                onDismissRequest = {
                    request.onResult(false)
                    onDismiss()
                },
                title = { Text(request.title) },
                text = { Text(request.message) },
                confirmButton = {
                    TextButton(onClick = {
                        request.onResult(true)
                        onDismiss()
                    }) { Text("Aceptar") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        request.onResult(false)
                        onDismiss()
                    }) { Text("Cancelar") }
                }
            )
        }
        is BrowserPromptRequest.TextInput -> {
            var input by remember { mutableStateOf(request.defaultValue) }
            AlertDialog(
                onDismissRequest = {
                    request.onResult(null)
                    onDismiss()
                },
                title = { Text(request.title) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (request.message.isNotBlank()) Text(request.message)
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        request.onResult(input)
                        onDismiss()
                    }) { Text("Aceptar") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        request.onResult(null)
                        onDismiss()
                    }) { Text("Cancelar") }
                }
            )
        }
        is BrowserPromptRequest.Permission -> {
            AlertDialog(
                onDismissRequest = {
                    request.onResult(false)
                    onDismiss()
                },
                title = { Text("Permiso solicitado") },
                text = { Text("\"${request.origin}\" solicita acceso a: ${request.permissionLabel}.") },
                confirmButton = {
                    TextButton(onClick = {
                        request.onResult(true)
                        onDismiss()
                    }) { Text("Permitir") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        request.onResult(false)
                        onDismiss()
                    }) { Text("Bloquear") }
                }
            )
        }
    }
}

@Composable
fun BurnConfirmationDialog(
    onConfirmBurn: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
        },
        title = { Text("¿Incinerar todos los datos?") },
        text = {
            Text(
                "Esto cerrará todas las pestañas abiertas y eliminará de inmediato cookies, caché, almacenamiento web e historial de navegación. Tus marcadores permanecerán seguros."
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirmBurn()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Incinerar ahora")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
