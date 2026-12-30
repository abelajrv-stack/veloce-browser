package com.veloce.browser.util

import java.net.URI
import java.net.URLEncoder

enum class SearchEngine(
    val id: String,
    val displayName: String,
    val searchUrlTemplate: String,
    val homeUrl: String
) {
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        homeUrl = "https://duckduckgo.com"
    ),
    BRAVE(
        id = "brave",
        displayName = "Brave Search",
        searchUrlTemplate = "https://search.brave.com/search?q=%s",
        homeUrl = "https://search.brave.com"
    ),
    STARTPAGE(
        id = "startpage",
        displayName = "Startpage",
        searchUrlTemplate = "https://www.startpage.com/sp/search?query=%s",
        homeUrl = "https://www.startpage.com"
    ),
    GOOGLE(
        id = "google",
        displayName = "Google",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        homeUrl = "https://www.google.com"
    ),
    WIKIPEDIA(
        id = "wikipedia",
        displayName = "Wikipedia (ES)",
        searchUrlTemplate = "https://es.wikipedia.org/w/index.php?search=%s",
        homeUrl = "https://es.wikipedia.org"
    );

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return searchUrlTemplate.replace("%s", encoded)
    }

    companion object {
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: DUCKDUCKGO
    }
}

object UrlUtils {
    const val HOME_URL = "veloce://home"

    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*$")
    private val DOMAIN_REGEX = Regex(
        "^(localhost|([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}|(\\d{1,3}\\.){3}\\d{1,3})(:\\d{1,5})?(/.*)?$"
    )

    fun isHomeUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return true
        return url == HOME_URL || url == "about:blank"
    }

    /**
     * Converts user omnibox input into a navigable URL or a search query URL.
     */
    fun toNavigableUrl(rawInput: String, searchEngine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return HOME_URL
        if (trimmed == HOME_URL || trimmed.startsWith("about:")) return trimmed

        // Explicit scheme (https://, http://, file://, etc.)
        if (SCHEME_REGEX.matches(trimmed) && !trimmed.contains(" ")) {
            return trimmed
        }

        // Bare domain, IP address, or localhost without spaces
        if (!trimmed.contains(" ") && DOMAIN_REGEX.matches(trimmed)) {
            val scheme = if (trimmed.startsWith("localhost") || isPrivateIp(trimmed)) "http://" else "https://"
            return "$scheme$trimmed"
        }

        // Otherwise treat as a search query
        return searchEngine.buildSearchUrl(trimmed)
    }

    fun extractDisplayHost(url: String?): String {
        if (isHomeUrl(url)) return "Veloce"
        return try {
            val uri = URI(url)
            val host = uri.host ?: return url.orEmpty()
            host.removePrefix("www.")
        } catch (_: Exception) {
            url.orEmpty()
        }
    }

    fun isHttps(url: String?): Boolean =
        url?.startsWith("https://", ignoreCase = true) == true

    private fun isPrivateIp(hostPort: String): Boolean {
        val host = hostPort.substringBefore(':').substringBefore('/')
        return host.startsWith("127.") || host.startsWith("192.168.") || host.startsWith("10.")
    }
}
