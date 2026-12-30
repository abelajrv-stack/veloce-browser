package com.veloce.browser.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veloce.browser.data.BrowserSettings
import com.veloce.browser.data.QuickAccessEntity
import com.veloce.browser.data.WorkspaceModel
import com.veloce.browser.sync.CloudAccountState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    isPrivate: Boolean,
    settings: BrowserSettings,
    cloudAccount: CloudAccountState,
    totalBlockedCount: Int,
    quickAccessItems: List<QuickAccessEntity>,
    workspaces: List<WorkspaceModel> = WorkspaceModel.DEFAULTS,
    activeWorkspaceId: String = "personal",
    focusModeActive: Boolean = false,
    onSelectWorkspace: (String) -> Unit = {},
    onOpenProductivity: () -> Unit = {},
    onToggleFocusMode: () -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onAddQuickAccess: (String, String) -> Unit,
    onRemoveQuickAccess: (Long) -> Unit,
    onAccountClick: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onToggleSplitView: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<QuickAccessEntity?>(null) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand & Privacy Hero Card
        item(span = { GridItemSpan(4) }) {
            PrivacyHeroCard(
                isPrivate = isPrivate,
                settings = settings,
                totalBlockedCount = totalBlockedCount
            )
        }

        // Workspaces Row (Normal mode)
        if (!isPrivate) {
            item(span = { GridItemSpan(4) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    lazyRowItems(workspaces, key = { it.id }) { ws ->
                        FilterChip(
                            selected = ws.id == activeWorkspaceId,
                            onClick = { onSelectWorkspace(ws.id) },
                            label = { Text(ws.name, style = MaterialTheme.typography.labelMedium) },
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
        }

        // Quick Action Pills Row
        item(span = { GridItemSpan(4) }) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    QuickActionPill(
                        label = if (cloudAccount.isSignedIn) {
                            cloudAccount.displayName.substringBefore(" ").ifBlank { "Sincronizado" }
                        } else {
                            "Iniciar con Google"
                        },
                        icon = if (cloudAccount.isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.AccountCircle,
                        onClick = onAccountClick
                    )
                }
                item {
                    QuickActionPill(
                        label = "Productividad",
                        icon = Icons.Rounded.SelfImprovement,
                        onClick = onOpenProductivity
                    )
                }
                item {
                    QuickActionPill(
                        label = if (focusModeActive) "Enfoque ON" else "Concentración",
                        icon = Icons.Rounded.DoNotDisturbOn,
                        onClick = onToggleFocusMode
                    )
                }
                item {
                    QuickActionPill(
                        label = "Incógnito",
                        icon = Icons.Rounded.VisibilityOff,
                        onClick = onNewIncognitoTab
                    )
                }
                item {
                    QuickActionPill(
                        label = "Escáner QR",
                        icon = Icons.Rounded.QrCodeScanner,
                        onClick = onOpenQrScanner
                    )
                }
                item {
                    QuickActionPill(
                        label = "Vista dividida",
                        icon = Icons.Rounded.Splitscreen,
                        onClick = onToggleSplitView
                    )
                }
                item {
                    QuickActionPill(
                        label = "Marcadores",
                        icon = Icons.Rounded.Bookmarks,
                        onClick = onOpenBookmarks
                    )
                }
                item {
                    QuickActionPill(
                        label = "Historial",
                        icon = Icons.Rounded.History,
                        onClick = onOpenHistory
                    )
                }
                item {
                    QuickActionPill(
                        label = "Descargas",
                        icon = Icons.Rounded.Download,
                        onClick = onOpenDownloads
                    )
                }
            }
        }

        // Section Header
        item(span = { GridItemSpan(4) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Accesos rápidos",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Mantén pulsado para quitar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Speed Dial Tiles
        items(quickAccessItems, key = { it.id }) { shortcut ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { onOpenUrl(shortcut.url) },
                        onLongClick = { itemToDelete = shortcut }
                    )
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(shortcut.badgeColor).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = shortcut.title.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(shortcut.badgeColor)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = shortcut.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Add shortcut tile
        item {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(onClick = { showAddDialog = true })
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Añadir acceso rápido",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Añadir",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Nuevo acceso rápido") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Dirección web (ej. github.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (url.isNotBlank()) {
                            onAddQuickAccess(title, url)
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    itemToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Eliminar acceso rápido") },
            text = { Text("¿Quitar \"${target.title}\" de tu pantalla de inicio?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveQuickAccess(target.id)
                        itemToDelete = null
                    }
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun PrivacyHeroCard(
    isPrivate: Boolean,
    settings: BrowserSettings,
    totalBlockedCount: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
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
                            imageVector = if (isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isPrivate) "Veloce Incógnito" else "Veloce Browser",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isPrivate) {
                                "Sin historial, cookies aisladas y contexto privado real"
                            } else {
                                "Motor Gecko • Buscador: ${settings.searchEngine.displayName}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip(
                    value = "$totalBlockedCount",
                    label = "Bloqueados",
                    icon = Icons.Rounded.Shield,
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    value = if (settings.httpsOnlyMode) "Activo" else "Opcional",
                    label = "HTTPS-Only",
                    icon = Icons.Rounded.Https,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        shape = RoundedCornerShape(14.dp)
    )
}
