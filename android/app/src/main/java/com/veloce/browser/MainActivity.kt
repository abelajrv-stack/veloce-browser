package com.veloce.browser

import android.app.DownloadManager
import android.app.PictureInPictureParams
import android.app.SearchManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.veloce.browser.ui.BrowserRootScreen
import com.veloce.browser.viewmodel.BrowserViewModel
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != -1L) {
                    viewModel.markDownloadComplete(id)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(downloadReceiver, filter)
        }

        // Prevent screenshots and Recents thumbnails while viewing any Incognito tab
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.isAnyPrivateTabVisible.collect { isPrivateVisible ->
                    if (isPrivateVisible) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }
        }

        handleIncomingIntent(intent)

        setContent {
            BrowserRootScreen(
                viewModel = viewModel,
                onRequestEnterPip = { enterBrowserPipMode() },
                onRequestBiometricUnlock = { promptBiometricUnlock() },
                onRequestGoogleSignIn = { viewModel.signInWithGoogle(this) }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Automatically enter Picture-in-Picture when leaving the app during fullscreen video
        if (viewModel.activeTabState.value.isFullScreen) {
            enterBrowserPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setInPipMode(isInPictureInPictureMode)
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode) {
            viewModel.lockIncognitoIfEnabled()
        }
    }

    private fun enterBrowserPipMode() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            viewModel.showToastMessage("Picture-in-Picture no está disponible en este dispositivo")
            return
        }
        if (viewModel.activeTabState.value.isHomePage) {
            viewModel.showToastMessage("Abre un video o página web para usar Picture-in-Picture")
            return
        }
        try {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        } catch (_: Exception) {
            viewModel.showToastMessage("No se pudo iniciar Picture-in-Picture")
        }
    }

    private fun promptBiometricUnlock() {
        val executor = ContextCompat.getMainExecutor(this)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                viewModel.unlockIncognito()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) {
                    viewModel.showToastMessage("Autenticación: $errString")
                }
            }
        }

        val prompt = BiometricPrompt(this, executor, callback)
        val biometricManager = BiometricManager.from(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val canAuth = biometricManager.canAuthenticate(authenticators)
            if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                // Device has no lock screen or biometric configured: unlock directly and notify
                viewModel.unlockIncognito()
                viewModel.showToastMessage("Configura huella o PIN en Android para usar el bloqueo biométrico")
                return
            }
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Pestañas de incógnito bloqueadas")
                .setSubtitle("Confirma tu identidad para continuar")
                .setAllowedAuthenticators(authenticators)
                .build()
            prompt.authenticate(info)
        } else {
            val canAuth = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                viewModel.unlockIncognito()
                viewModel.showToastMessage("Configura biometría en el dispositivo para bloquear incógnito")
                return
            }
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Pestañas de incógnito bloqueadas")
                .setSubtitle("Usa tu huella o rostro para continuar")
                .setNegativeButtonText("Cancelar")
                .build()
            prompt.authenticate(info)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank()) {
                    viewModel.openExternalUrl(url)
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY)
                if (!query.isNullOrBlank()) {
                    viewModel.submitOmniboxInput(query)
                }
            }
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(downloadReceiver)
        } catch (_: Exception) {
        }
        if (isFinishing) {
            viewModel.handleAppExitIfConfigured()
        }
        super.onDestroy()
    }
}
