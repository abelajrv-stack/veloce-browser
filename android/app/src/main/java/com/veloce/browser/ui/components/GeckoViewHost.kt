package com.veloce.browser.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

/**
 * Safely hosts a Mozilla GeckoView inside Jetpack Compose, managing session attachment
 * and clean release when switching tabs or toggling Split View.
 */
@Composable
fun GeckoViewHost(
    session: GeckoSession,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val geckoView = remember(context) {
        GeckoView(context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
        }
    }

    DisposableEffect(geckoView, session) {
        if (geckoView.session != session) {
            geckoView.releaseSession()
            geckoView.setSession(session)
        }
        onDispose {
            if (geckoView.session == session) {
                geckoView.releaseSession()
            }
        }
    }

    AndroidView(
        factory = { geckoView },
        modifier = modifier
    )
}
