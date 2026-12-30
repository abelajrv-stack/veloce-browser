package com.veloce.browser.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusModeHelperTest {

    @Test
    fun blocksDistractingDomainsAndSubdomains() {
        assertTrue(FocusModeHelper.isBlockedUrl("https://www.tiktok.com/@creator"))
        assertTrue(FocusModeHelper.isBlockedUrl("https://m.instagram.com/explore"))
        assertTrue(FocusModeHelper.isBlockedUrl("https://x.com/home"))
        assertTrue(FocusModeHelper.isBlockedUrl("https://old.reddit.com/r/android"))
        assertTrue(FocusModeHelper.isBlockedUrl("https://www.twitch.tv/live"))
    }

    @Test
    fun allowsProductiveDomains() {
        assertFalse(FocusModeHelper.isBlockedUrl("https://developer.mozilla.org/es/"))
        assertFalse(FocusModeHelper.isBlockedUrl("https://github.com/abelajrv-stack/veloce-browser"))
        assertFalse(FocusModeHelper.isBlockedUrl("https://es.wikipedia.org/wiki/Gecko"))
        assertFalse(FocusModeHelper.isBlockedUrl("https://not-instagram.example.com"))
    }

    @Test
    fun formatsPomodoroCountdownAccurately() {
        assertEquals("25:00", FocusModeHelper.formatCountdown(25 * 60))
        assertEquals("05:09", FocusModeHelper.formatCountdown(5 * 60 + 9))
        assertEquals("00:00", FocusModeHelper.formatCountdown(-4))
    }

    @Test
    fun chunksLongArticleRespectingBoundaries() {
        val sentence = "Veloce Browser protege tu privacidad con el motor Mozilla Gecko sin rastreadores. "
        val longText = sentence.repeat(12)
        val chunks = FocusModeHelper.chunkTextForSpeech(longText, maxChunkLength = 220)
        assertTrue(chunks.size >= 4)
        assertTrue(chunks.all { it.length <= 220 && it.isNotBlank() })
        assertTrue(chunks.first().endsWith("."))
    }
}
