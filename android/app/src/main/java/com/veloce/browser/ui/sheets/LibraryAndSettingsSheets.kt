package com.veloce.browser.ui.sheets

import android.app.DownloadManager
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veloce.browser.data.AppThemeMode
import com.veloce.browser.data.BookmarkEntity
import com.veloce.browser.data.BrowserSettings
import com.veloce.browser.data.DownloadEntity
import com.veloce.browser.data.HistoryEntity
import com.veloce.browser.sync.CloudAccountState
import com.veloce.browser.util.SearchEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LibraryTab { BOOKMARKS, HISTORY, DOWNLOADS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySheet(
    initialTab: LibraryTab,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    downloads: List<DownloadEntity>,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onDeleteDownload: (Long) -> Unit,
    onClearDownloads: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = initialTab == LibraryTab.BOOKMARKS,
                    onClick = { onSelectTab(LibraryTab.BOOKMARKS) },
                    label = { Text("Marcadores") },
                    leadingIcon = { Icon(Icons.Rounded.Bookmark, null, Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = initialTab == LibraryTab.HISTORY,
                    onClick = { onSelectTab(LibraryTab.HISTORY) },
                    label = { Text("Historial") },
                    leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = initialTab == LibraryTab.DOWNLOADS,
                    onClick = { onSelectTab(LibraryTab.DOWNLOADS) },
                    label = { Text("Descargas") },
                    leadingIcon = { Icon(Icons.Rounded.Download, null, Modifier.size(16.dp)) }
                )
            }

            Spacer(Modifier.height(10.dp))

            when (initialTab) {
                LibraryTab.BOOKMARKS -> {
                    if (bookmarks.isEmpty()) {
                        EmptyLibraryPlaceholder("Todavía no tienes marcadores guardados")
                    } else {
                        LazyColumn(modifier = Modifier.height(380.dp)) {
                            items(bookmarks, key = { it.id }) { bm ->
                                ListItem(
                                    headlineContent = {
                                        Text(bm.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    supportingContent = {
                                        Text(bm.url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    leadingContent = {
                                        Icon(Icons.Rounded.Bookmark, null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar")
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        onOpenUrl(bm.url)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }

                LibraryTab.HISTORY -> {
                    if (history.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onClearHistory) {
                                Text("Borrar todo el historial")
                            }
                        }
                    }
                    if (history.isEmpty()) {
                        EmptyLibraryPlaceholder("Tu historial está limpio")
                    } else {
                        LazyColumn(modifier = Modifier.height(360.dp)) {
                            items(history, key = { it.id }) { item ->
                                ListItem(
                                    headlineContent = {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    supportingContent = {
                                        Text(
                                            "${formatTimestamp(item.visitedAt)} • ${item.url}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingContent = {
                                        Icon(Icons.Rounded.History, null)
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { onDeleteHistory(item.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar")
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        onOpenUrl(item.url)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }

                LibraryTab.DOWNLOADS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                                } catch (_: Exception) {
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Carpeta Descargas")
                        }
                        if (downloads.isNotEmpty()) {
                            TextButton(onClick = onClearDownloads) {
                                Text("Limpiar lista")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (downloads.isEmpty()) {
                        EmptyLibraryPlaceholder("No hay descargas recientes")
                    } else {
                        LazyColumn(modifier = Modifier.height(340.dp)) {
                            items(downloads, key = { it.id }) { dl ->
                                ListItem(
                                    headlineContent = {
                                        Text(dl.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    supportingContent = {
                                        Text(
                                            "${dl.status} • ${formatTimestamp(dl.createdAt)}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingContent = {
                                        Icon(Icons.Rounded.Download, null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { onDeleteDownload(dl.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: BrowserSettings,
    cloudAccount: CloudAccountState,
    customRulesCount: Int,
    onSignInWithGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onSearchEngineSelected: (SearchEngine) -> Unit,
    onAdBlockChanged: (Boolean) -> Unit,
    onHttpsOnlyChanged: (Boolean) -> Unit,
    onBlockPopupsChanged: (Boolean) -> Unit,
    onForcedDarkWebChanged: (Boolean) -> Unit,
    onClearOnExitChanged: (Boolean) -> Unit,
    onBiometricLockChanged: (Boolean) -> Unit,
    onOpenFilterLists: () -> Unit,
    onDynamicColorsChanged: (Boolean) -> Unit,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Configuración de Veloce",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Google Account & Cloud Sync Card
            CloudAccountSyncCard(
                account = cloudAccount,
                onSignIn = {
                    onDismiss()
                    onSignInWithGoogle()
                },
                onSyncNow = onSyncNow,
                onSignOut = onSignOut
            )

            HorizontalDivider()

            Text(
                text = "Motor de búsqueda predeterminado",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SearchEngine.entries.chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { engine ->
                            FilterChip(
                                selected = settings.searchEngine == engine,
                                onClick = { onSearchEngineSelected(engine) },
                                label = { Text(engine.displayName) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Privacidad y Seguridad",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            SettingsSwitchItem(
                title = "Escudo AdBlock y Anti-Tracking",
                subtitle = "Bloquea anuncios, scripts de rastreo y fingerprinting",
                checked = settings.adBlockEnabled,
                onCheckedChange = onAdBlockChanged
            )
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenFilterLists()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Listas de filtros EasyList / uBlock (${settings.enabledFilterPacks.size} paquetes, $customRulesCount reglas)")
            }
            SettingsSwitchItem(
                title = "Modo solo HTTPS (HTTPS-Only)",
                subtitle = "Fuerza conexiones cifradas en cada sitio",
                checked = settings.httpsOnlyMode,
                onCheckedChange = onHttpsOnlyChanged
            )
            SettingsSwitchItem(
                title = "Bloquear pop-ups",
                subtitle = "Detiene ventanas emergentes automáticas",
                checked = settings.blockPopups,
                onCheckedChange = onBlockPopupsChanged
            )
            SettingsSwitchItem(
                title = "Bloquear incógnito con huella / PIN",
                subtitle = "Protege tus pestañas privadas al salir de la app y bloquea capturas",
                checked = settings.biometricIncognitoLock,
                onCheckedChange = onBiometricLockChanged
            )
            SettingsSwitchItem(
                title = "Borrar datos al salir",
                subtitle = "Limpia historial, cookies y caché automáticamente al cerrar la app",
                checked = settings.clearOnExit,
                onCheckedChange = onClearOnExitChanged
            )

            HorizontalDivider()

            Text(
                text = "Apariencia y Lectura",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            SettingsSwitchItem(
                title = "Modo oscuro forzado en páginas web",
                subtitle = "Oscurece sitios claros preservando fotos y videos",
                checked = settings.forcedDarkWeb,
                onCheckedChange = onForcedDarkWebChanged
            )
            SettingsSwitchItem(
                title = "Colores dinámicos (Material You)",
                subtitle = "Adapta la interfaz al fondo de pantalla (Android 12+)",
                checked = settings.dynamicColors,
                onCheckedChange = onDynamicColorsChanged
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeSelected(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchItem(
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

@Composable
private fun CloudAccountSyncCard(
    account: CloudAccountState,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!account.isSignedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sincronización con Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sincroniza historial, marcadores, accesos rápidos, filtros y ajustes entre dispositivos (nunca incógnito).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onSignIn,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AccountCircle, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Iniciar sesión con Google")
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account.displayName.take(1).uppercase().ifBlank { "G" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.displayName.ifBlank { "Cuenta de Google" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = account.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (account.lastSyncedAt > 0L) {
                            Text(
                                text = "Última sincronización: ${formatTimestamp(account.lastSyncedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSyncNow,
                        enabled = !account.isSyncing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (account.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sincronizando...")
                        } else {
                            Icon(Icons.Rounded.Sync, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sincronizar")
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Salir")
                    }
                }
            }
        }
    }
}

private fun formatTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}
