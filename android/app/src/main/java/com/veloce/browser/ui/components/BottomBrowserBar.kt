package com.veloce.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veloce.browser.data.FindInPageState
import com.veloce.browser.data.PomodoroState
import com.veloce.browser.data.TranslationState
import com.veloce.browser.data.TtsReadState
import com.veloce.browser.engine.BrowserTabState
import com.veloce.browser.util.FocusModeHelper
import com.veloce.browser.util.UrlUtils
import kotlin.math.abs

/**
 * Ergonomic one-handed Material 3 bottom browser bar with:
 * - Animated page-load progress line
 * - Live Read Aloud (TTS) & Focus/Pomodoro status bars
 * - Live translation banner when active
 * - Optional Find-in-Page bar
 * - Swipe-enabled Omnibox pill (swipe left/right to switch tabs, swipe up to open Tab Switcher)
 * - Thumb-reachable action row
 */
@Composable
fun BottomBrowserBar(
    tab: BrowserTabState,
    tabCount: Int,
    adBlockEnabled: Boolean,
    findState: FindInPageState,
    ttsState: TtsReadState = TtsReadState(),
    focusModeActive: Boolean = false,
    pomodoroState: PomodoroState = PomodoroState(),
    onStopTts: () -> Unit = {},
    onOpenProductivity: () -> Unit = {},
    onOmniboxClick: () -> Unit,
    onSwipeTab: (Int) -> Boolean,
    onShieldClick: () -> Unit,
    onReaderClick: () -> Unit,
    onReloadOrStopClick: () -> Unit,
    onOpenTranslateSheet: () -> Unit,
    onRestoreOriginalLang: () -> Unit,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onHomeClick: () -> Unit,
    onTabsClick: () -> Unit,
    onBurnClick: () -> Unit,
    onMenuClick: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindNext: () -> Unit,
    onFindPrev: () -> Unit,
    onCloseFind: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            if (tab.isLoading) {
                LinearProgressIndicator(
                    progress = { (tab.progress.coerceIn(5, 100)) / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            } else {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                )
            }

            // Read Aloud (TTS) playback banner
            AnimatedVisibility(visible = ttsState.isSpeaking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Leyendo: ${ttsState.title.ifBlank { "Página actual" }}",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onStopTts) {
                        Icon(Icons.Rounded.Stop, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Detener", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Focus Mode / Pomodoro compact indicator
            AnimatedVisibility(visible = focusModeActive || pomodoroState.isRunning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                        .clickable(onClick = onOpenProductivity)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DoNotDisturbOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (focusModeActive) "Modo Concentración activo" else "Pomodoro en curso",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (pomodoroState.isRunning) {
                        Text(
                            text = "${if (pomodoroState.isBreak) "Descanso" else "Foco"} ${FocusModeHelper.formatCountdown(pomodoroState.remainingSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Compact live translation banner
            AnimatedVisibility(visible = tab.translation.isTranslating || tab.translation.isTranslated) {
                TranslationStatusBar(
                    state = tab.translation,
                    onChangeLanguage = onOpenTranslateSheet,
                    onRestoreOriginal = onRestoreOriginalLang
                )
            }

            // Floating Find-in-Page bar
            AnimatedVisibility(visible = findState.isVisible) {
                FindInPageBar(
                    findState = findState,
                    onQueryChange = onFindQueryChange,
                    onNext = onFindNext,
                    onPrev = onFindPrev,
                    onClose = onCloseFind
                )
            }

            // Pill Omnibox Row with Horizontal Swipe (switch tabs) & Swipe Up (open Tab Switcher)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .pointerInput(tabCount) {
                        detectDragGestures(
                            onDragStart = {
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDragEnd = {
                                when {
                                    dragOffsetY < -85f && abs(dragOffsetY) > abs(dragOffsetX) -> {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onTabsClick()
                                    }
                                    dragOffsetX > 95f -> {
                                        if (onSwipeTab(-1)) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                    dragOffsetX < -95f -> {
                                        if (onSwipeTab(1)) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDrag = { _, dragAmount ->
                                dragOffsetX = (dragOffsetX + dragAmount.x).coerceIn(-140f, 140f)
                                dragOffsetY = (dragOffsetY + dragAmount.y).coerceIn(-120f, 40f)
                            }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .graphicsLayer {
                            translationX = dragOffsetX * 0.28f
                            translationY = (dragOffsetY * 0.18f).coerceAtMost(0f)
                        },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                    border = BorderStroke(
                        1.dp,
                        if (tab.isPrivate) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onShieldClick)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when {
                                        tab.isPrivate -> Icons.Rounded.VisibilityOff
                                        tab.isHomePage -> Icons.Rounded.Shield
                                        tab.security.isSecure || UrlUtils.isHttps(tab.url) -> Icons.Rounded.Lock
                                        else -> Icons.Rounded.LockOpen
                                    },
                                    contentDescription = "Privacidad del sitio",
                                    tint = when {
                                        tab.isPrivate -> MaterialTheme.colorScheme.primary
                                        adBlockEnabled && (tab.isHomePage || tab.security.isSecure || UrlUtils.isHttps(tab.url)) ->
                                            MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.error
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                if (tab.blockedTrackersOnPage > 0) {
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "${tab.blockedTrackersOnPage}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onOmniboxClick)
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (tab.isHomePage) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (tab.isPrivate) "Buscar en incógnito..." else "Buscar o desliza para pestañas...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = UrlUtils.extractDisplayHost(tab.url),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!tab.isHomePage) {
                            IconButton(
                                onClick = onReaderClick,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ChromeReaderMode,
                                    contentDescription = "Modo lector",
                                    tint = if (tab.readerModeActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = onReloadOrStopClick,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (tab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = if (tab.isLoading) "Detener" else "Recargar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Thumb Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    enabled = tab.canGoBack || !tab.isHomePage
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás")
                }

                IconButton(
                    onClick = onForwardClick,
                    enabled = tab.canGoForward
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Adelante")
                }

                IconButton(onClick = onHomeClick) {
                    Icon(Icons.Rounded.Home, contentDescription = "Inicio")
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTabsClick),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (tab.isPrivate) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface)
                    ) {
                        Box(
                            modifier = Modifier.size(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (tabCount > 99) ":D" else "$tabCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                IconButton(onClick = onBurnClick) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Borrado rápido",
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                IconButton(onClick = onMenuClick) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Herramientas")
                }
            }
        }
    }
}

@Composable
private fun TranslationStatusBar(
    state: TranslationState,
    onChangeLanguage: () -> Unit,
    onRestoreOriginal: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.isTranslating) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Traduciendo a ${state.targetLanguage.displayName}...",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Traducido a ${state.targetLanguage.displayName}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onChangeLanguage)
            )
            TextButton(onClick = onRestoreOriginal) {
                Text("Ver original", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun FindInPageBar(
    findState: FindInPageState,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = findState.query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (findState.query.isEmpty()) {
                    Text(
                        text = "Buscar en la página...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                inner()
            }
        )
        if (findState.query.isNotEmpty()) {
            Text(
                text = "${findState.currentMatch}/${findState.totalMatches}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
        IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Anterior")
        }
        IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Siguiente")
        }
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Cerrar búsqueda")
        }
    }
}
