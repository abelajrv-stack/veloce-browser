package com.veloce.browser.util

enum class FilterPack(
    val id: String,
    val title: String,
    val description: String
) {
    ADS_EASYLIST(
        id = "ads",
        title = "Anuncios (EasyList)",
        description = "Redes publicitarias, banners, pop-unders y scripts de anuncios"
    ),
    PRIVACY_EASYPRIVACY(
        id = "privacy",
        title = "Rastreadores (EasyPrivacy)",
        description = "Analítica invasiva, píxeles de seguimiento y telemetría"
    ),
    SOCIAL_WIDGETS(
        id = "social",
        title = "Widgets Sociales",
        description = "Botones de seguimiento de Facebook, TikTok, X y embebidos"
    ),
    COOKIE_ANNOYANCES(
        id = "annoyances",
        title = "Avisos de Cookies y Molestias",
        description = "Oculta banners de cookies, pop-ups de boletines y barras pegajosas"
    );

    companion object {
        val DEFAULT_IDS: Set<String> = setOf(ADS_EASYLIST.id, PRIVACY_EASYPRIVACY.id, COOKIE_ANNOYANCES.id)
    }
}

enum class FilterRuleType {
    BLOCK_DOMAIN,
    ALLOW_DOMAIN,
    COSMETIC_SELECTOR,
    URL_PATTERN
}

data class ParsedFilterRule(
    val rawRule: String,
    val type: FilterRuleType,
    val value: String
)

/**
 * Parses standard EasyList / Adblock Plus / uBlock Origin filter rules into
 * actionable network domain rules, whitelist rules, cosmetic CSS selectors,
 * and URL path patterns.
 */
object FilterRuleParser {
    private val DOMAIN_CLEAN_REGEX = Regex("^[a-z0-9.-]+\\.[a-z]{2,}$")

    fun parseLine(line: String): ParsedFilterRule? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() ||
            trimmed.startsWith("!") ||
            trimmed.startsWith("[Adblock", ignoreCase = true) ||
            (trimmed.startsWith("#") && !trimmed.startsWith("##"))
        ) {
            return null
        }

        // Global cosmetic rule: ##.ad-banner or ###cookie-wall
        if (trimmed.startsWith("##")) {
            val selector = trimmed.removePrefix("##").trim()
            if (selector.isEmpty() || selector.contains(":has(") || selector.length > 180) return null
            return ParsedFilterRule(trimmed, FilterRuleType.COSMETIC_SELECTOR, selector)
        }

        // Domain-scoped cosmetic rule: example.com##.ad -> extract global fallback only if safe? Skip complex scoped ones for now
        if (trimmed.contains("##") || trimmed.contains("#@#")) {
            return null
        }

        // Whitelist exception: @@||example.com^
        if (trimmed.startsWith("@@")) {
            val body = trimmed.removePrefix("@@").removePrefix("||").substringBefore("$")
            val domain = extractDomainToken(body) ?: return null
            return ParsedFilterRule(trimmed, FilterRuleType.ALLOW_DOMAIN, domain)
        }

        // Network domain rule: ||ads.example.com^$third-party
        if (trimmed.startsWith("||")) {
            val body = trimmed.removePrefix("||").substringBefore("$")
            val domain = extractDomainToken(body) ?: return null
            return ParsedFilterRule(trimmed, FilterRuleType.BLOCK_DOMAIN, domain)
        }

        // Plain domain entered by user: ads.example.com or https://ads.example.com/path
        val withoutOptions = trimmed.substringBefore("$")
        if (!withoutOptions.contains(" ") && !withoutOptions.startsWith("/")) {
            val candidateDomain = extractDomainToken(withoutOptions)
            if (candidateDomain != null) {
                return ParsedFilterRule(trimmed, FilterRuleType.BLOCK_DOMAIN, candidateDomain)
            }
        }

        // Path substring pattern: /pagead/ or /adserver/
        if (withoutOptions.startsWith("/") && withoutOptions.length >= 4 && !withoutOptions.contains(" ")) {
            return ParsedFilterRule(trimmed, FilterRuleType.URL_PATTERN, withoutOptions.lowercase())
        }

        return null
    }

    fun parseBulk(text: String, maxRules: Int = 500): List<ParsedFilterRule> {
        val results = LinkedHashMap<String, ParsedFilterRule>()
        for (line in text.lineSequence()) {
            val parsed = parseLine(line) ?: continue
            val key = "${parsed.type}:${parsed.value}"
            if (!results.containsKey(key)) {
                results[key] = parsed
                if (results.size >= maxRules) break
            }
        }
        return results.values.toList()
    }

    private fun extractDomainToken(raw: String): String? {
        val cleaned = raw
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("^")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("*")
            .trim()
            .lowercase()

        return cleaned.takeIf { DOMAIN_CLEAN_REGEX.matches(it) }
    }
}
