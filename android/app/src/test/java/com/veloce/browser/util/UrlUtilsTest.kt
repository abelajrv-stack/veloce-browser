package com.veloce.browser.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun `bare domain upgrades to https`() {
        assertEquals(
            "https://example.com",
            UrlUtils.toNavigableUrl("example.com", SearchEngine.DUCKDUCKGO)
        )
        assertEquals(
            "https://es.wikipedia.org/wiki/Firefox",
            UrlUtils.toNavigableUrl("es.wikipedia.org/wiki/Firefox", SearchEngine.DUCKDUCKGO)
        )
    }

    @Test
    fun `localhost and private ips default to http`() {
        assertEquals(
            "http://localhost:8080/api",
            UrlUtils.toNavigableUrl("localhost:8080/api", SearchEngine.DUCKDUCKGO)
        )
        assertEquals(
            "http://192.168.1.1",
            UrlUtils.toNavigableUrl("192.168.1.1", SearchEngine.DUCKDUCKGO)
        )
    }

    @Test
    fun `explicit scheme is preserved`() {
        assertEquals(
            "http://neverssl.com",
            UrlUtils.toNavigableUrl("http://neverssl.com", SearchEngine.BRAVE)
        )
    }

    @Test
    fun `free text routes to selected search engine`() {
        assertEquals(
            "https://duckduckgo.com/?q=navegador+android+geckoview",
            UrlUtils.toNavigableUrl("navegador android geckoview", SearchEngine.DUCKDUCKGO)
        )
        assertEquals(
            "https://search.brave.com/search?q=kotlin+compose",
            UrlUtils.toNavigableUrl("kotlin compose", SearchEngine.BRAVE)
        )
    }

    @Test
    fun `extractDisplayHost strips www and detects home`() {
        assertEquals("mozilla.org", UrlUtils.extractDisplayHost("https://www.mozilla.org/en-US/"))
        assertEquals("Veloce", UrlUtils.extractDisplayHost(UrlUtils.HOME_URL))
        assertTrue(UrlUtils.isHomeUrl("about:blank"))
        assertTrue(UrlUtils.isHttps("https://github.com"))
        assertFalse(UrlUtils.isHttps("http://example.com"))
    }
}
