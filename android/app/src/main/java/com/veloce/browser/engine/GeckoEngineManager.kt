package com.veloce.browser.engine

import android.content.Context
import android.util.Log
import com.veloce.browser.BuildConfig
import com.veloce.browser.data.BrowserSettings
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Manages the process-wide Mozilla GeckoRuntime instance, privacy protections,
 * storage wiping (Quick Burn), and the built-in Veloce Shield WebExtension bridge.
 */
object GeckoEngineManager {
    private const val TAG = "VeloceGeckoEngine"
    const val SHIELD_EXTENSION_URI = "resource://android/assets/extensions/veloce_shield/"
    const val SHIELD_NATIVE_APP = "veloce_shield"

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    var shieldExtension: WebExtension? = null
        private set

    @Volatile
    private var backgroundPort: WebExtension.Port? = null

    private var lastAdBlockEnabled: Boolean = true
    private var lastForcedDarkWeb: Boolean = false
    private var lastEnabledPacks: Set<String> = setOf("ads", "privacy", "annoyances")
    private var lastCustomBlockDomains: List<String> = emptyList()
    private var lastAllowDomains: List<String> = emptyList()
    private var lastCustomUrlPatterns: List<String> = emptyList()

    private val extensionReadyListeners = CopyOnWriteArrayList<(WebExtension) -> Unit>()
    private val adBlockedListeners = CopyOnWriteArrayList<(String) -> Unit>()

    fun getOrCreateRuntime(context: Context, initialSettings: BrowserSettings = BrowserSettings()): GeckoRuntime {
        runtime?.let { return it }
        synchronized(this) {
            runtime?.let { return it }

            val contentBlockingSettings = buildContentBlockingSettings(initialSettings.adBlockEnabled)
            val settings = GeckoRuntimeSettings.Builder()
                .contentBlocking(contentBlockingSettings)
                .allowInsecureConnections(
                    if (initialSettings.httpsOnlyMode) {
                        GeckoRuntimeSettings.HTTPS_ONLY
                    } else {
                        GeckoRuntimeSettings.ALLOW_ALL
                    }
                )
                .preferredColorScheme(
                    if (initialSettings.forcedDarkWeb) {
                        GeckoRuntimeSettings.COLOR_SCHEME_DARK
                    } else {
                        GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
                    }
                )
                .javaScriptEnabled(true)
                .automaticFontSizeAdjustment(true)
                .consoleOutput(BuildConfig.DEBUG)
                .build()

            val created = GeckoRuntime.create(context.applicationContext, settings)
            runtime = created
            lastAdBlockEnabled = initialSettings.adBlockEnabled
            lastForcedDarkWeb = initialSettings.forcedDarkWeb
            lastEnabledPacks = initialSettings.enabledFilterPacks
            installBuiltInShieldExtension(created)
            return created
        }
    }

    fun applySettings(settings: BrowserSettings) {
        val rt = runtime ?: return
        lastAdBlockEnabled = settings.adBlockEnabled
        lastForcedDarkWeb = settings.forcedDarkWeb
        lastEnabledPacks = settings.enabledFilterPacks

        rt.settings.allowInsecureConnections = if (settings.httpsOnlyMode) {
            GeckoRuntimeSettings.HTTPS_ONLY
        } else {
            GeckoRuntimeSettings.ALLOW_ALL
        }

        rt.settings.preferredColorScheme = if (settings.forcedDarkWeb) {
            GeckoRuntimeSettings.COLOR_SCHEME_DARK
        } else {
            GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
        }

        val cb = rt.settings.contentBlocking
        if (settings.adBlockEnabled) {
            cb.setAntiTracking(
                ContentBlocking.AntiTracking.DEFAULT or
                    ContentBlocking.AntiTracking.AD or
                    ContentBlocking.AntiTracking.ANALYTIC or
                    ContentBlocking.AntiTracking.SOCIAL or
                    ContentBlocking.AntiTracking.CRYPTOMINING or
                    ContentBlocking.AntiTracking.FINGERPRINTING or
                    ContentBlocking.AntiTracking.STP
            )
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            cb.setCookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
        } else {
            cb.setAntiTracking(ContentBlocking.AntiTracking.NONE)
            cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.NONE)
            cb.setCookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_ALL)
        }

        pushShieldConfigToBackground()
    }

    fun updateFilterConfig(
        enabledPacks: Set<String>,
        customBlockDomains: List<String>,
        allowDomains: List<String>,
        customUrlPatterns: List<String>
    ) {
        lastEnabledPacks = enabledPacks
        lastCustomBlockDomains = customBlockDomains
        lastAllowDomains = allowDomains
        lastCustomUrlPatterns = customUrlPatterns
        pushShieldConfigToBackground()
    }

    fun onExtensionReady(listener: (WebExtension) -> Unit) {
        shieldExtension?.let {
            listener(it)
            return
        }
        extensionReadyListeners.add(listener)
    }

    fun addAdBlockedListener(listener: (String) -> Unit) {
        adBlockedListeners.add(listener)
    }

    fun removeAdBlockedListener(listener: (String) -> Unit) {
        adBlockedListeners.remove(listener)
    }

    fun clearAllBrowsingData(onComplete: () -> Unit = {}) {
        val rt = runtime
        if (rt == null) {
            onComplete()
            return
        }
        rt.storageController.clearData(StorageController.ClearFlags.ALL)
            .then(
                {
                    onComplete()
                    GeckoResult.fromValue(null)
                },
                { err ->
                    Log.w(TAG, "clearData encountered an issue", err)
                    onComplete()
                    GeckoResult.fromValue(null)
                }
            )
    }

    private fun buildContentBlockingSettings(adBlockEnabled: Boolean): ContentBlocking.Settings {
        val builder = ContentBlocking.Settings.Builder()
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
        if (adBlockEnabled) {
            builder
                .antiTracking(
                    ContentBlocking.AntiTracking.DEFAULT or
                        ContentBlocking.AntiTracking.AD or
                        ContentBlocking.AntiTracking.ANALYTIC or
                        ContentBlocking.AntiTracking.SOCIAL or
                        ContentBlocking.AntiTracking.CRYPTOMINING or
                        ContentBlocking.AntiTracking.FINGERPRINTING or
                        ContentBlocking.AntiTracking.STP
                )
                .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
                .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
        } else {
            builder
                .antiTracking(ContentBlocking.AntiTracking.NONE)
                .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.NONE)
                .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_ALL)
        }
        return builder.build()
    }

    private fun installBuiltInShieldExtension(rt: GeckoRuntime) {
        rt.webExtensionController
            .installBuiltIn(SHIELD_EXTENSION_URI)
            .accept(
                { extension ->
                    if (extension == null) return@accept
                    shieldExtension = extension
                    attachBackgroundDelegate(extension)
                    extensionReadyListeners.forEach { it(extension) }
                    extensionReadyListeners.clear()
                    Log.i(TAG, "Veloce Shield built-in WebExtension installed: ${extension.id}")
                },
                { error ->
                    Log.e(TAG, "Failed to install built-in Veloce Shield WebExtension", error)
                }
            )
    }

    private fun attachBackgroundDelegate(extension: WebExtension) {
        extension.setMessageDelegate(
            object : WebExtension.MessageDelegate {
                override fun onConnect(port: WebExtension.Port) {
                    backgroundPort = port
                    port.setDelegate(object : WebExtension.PortDelegate {
                        override fun onPortMessage(message: Any, port: WebExtension.Port) {
                            val json = message as? JSONObject ?: return
                            when (json.optString("type")) {
                                "adBlocked" -> {
                                    val domain = json.optString("domain", "")
                                    adBlockedListeners.forEach { it(domain) }
                                }
                                "ready" -> {
                                    pushShieldConfigToBackground()
                                }
                            }
                        }

                        override fun onDisconnect(port: WebExtension.Port) {
                            if (backgroundPort == port) {
                                backgroundPort = null
                            }
                        }
                    })
                    pushShieldConfigToBackground()
                }
            },
            SHIELD_NATIVE_APP
        )
    }

    private fun pushShieldConfigToBackground() {
        val port = backgroundPort ?: return
        try {
            val payload = JSONObject().apply {
                put("type", "config")
                put("adBlockEnabled", lastAdBlockEnabled)
                put("forcedDarkWeb", lastForcedDarkWeb)
                put("enabledPacks", org.json.JSONArray(lastEnabledPacks.toList()))
                put("customBlockDomains", org.json.JSONArray(lastCustomBlockDomains))
                put("allowDomains", org.json.JSONArray(lastAllowDomains))
                put("customUrlPatterns", org.json.JSONArray(lastCustomUrlPatterns))
            }
            port.postMessage(payload)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to send shield config to WebExtension", e)
        }
    }
}
