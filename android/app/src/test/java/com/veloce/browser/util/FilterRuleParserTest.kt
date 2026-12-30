package com.veloce.browser.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FilterRuleParserTest {

    @Test
    fun `parses EasyList network domain block rules with options`() {
        val rule = FilterRuleParser.parseLine("||ads.example.com^\$third-party")
        assertEquals(FilterRuleType.BLOCK_DOMAIN, rule?.type)
        assertEquals("ads.example.com", rule?.value)
    }

    @Test
    fun `parses whitelist exception rules`() {
        val rule = FilterRuleParser.parseLine("@@||www.trusted.org^\$document")
        assertEquals(FilterRuleType.ALLOW_DOMAIN, rule?.type)
        assertEquals("trusted.org", rule?.value)
    }

    @Test
    fun `parses global cosmetic CSS selectors`() {
        val rule = FilterRuleParser.parseLine("##.cookie-consent-banner")
        assertEquals(FilterRuleType.COSMETIC_SELECTOR, rule?.type)
        assertEquals(".cookie-consent-banner", rule?.value)
    }

    @Test
    fun `parses plain user domains and url path patterns`() {
        val domain = FilterRuleParser.parseLine("tracker.site.net")
        assertEquals(FilterRuleType.BLOCK_DOMAIN, domain?.type)
        assertEquals("tracker.site.net", domain?.value)

        val pattern = FilterRuleParser.parseLine("/pagead/ads")
        assertEquals(FilterRuleType.URL_PATTERN, pattern?.type)
        assertEquals("/pagead/ads", pattern?.value)
    }

    @Test
    fun `ignores comments and deduplicates bulk rules`() {
        assertNull(FilterRuleParser.parseLine("! EasyList comment"))
        assertNull(FilterRuleParser.parseLine("[Adblock Plus 2.0]"))
        assertNull(FilterRuleParser.parseLine("   "))

        val bulk = listOf(
            "! Header",
            "||ads.example.com^",
            "||ads.example.com^\$script",
            "@@||news.org^",
            "##.promo-popup"
        ).joinToString("\n")

        val parsed = FilterRuleParser.parseBulk(bulk)
        assertEquals(3, parsed.size)
        assertEquals(FilterRuleType.BLOCK_DOMAIN, parsed[0].type)
        assertEquals(FilterRuleType.ALLOW_DOMAIN, parsed[1].type)
        assertEquals(FilterRuleType.COSMETIC_SELECTOR, parsed[2].type)
    }
}
