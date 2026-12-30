package com.veloce.browser.util

import java.net.URI

/**
 * Pure Kotlin helpers for Focus Mode distraction blocking, Pomodoro time formatting,
 * and TTS text chunking so Android TTS never drops long articles.
 */
object FocusModeHelper {

    val DEFAULT_DISTRACTION_DOMAINS: Set<String> = setOf(
        "tiktok.com",
        "instagram.com",
        "facebook.com",
        "x.com",
        "twitter.com",
        "reddit.com",
        "twitch.tv",
        "threads.net"
    )

    fun extractHost(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val uri = URI(if ("://" in trimmed) trimmed else "https://$trimmed")
            (uri.host ?: "").lowercase().removePrefix("www.")
        } catch (_: Exception) {
            ""
        }
    }

    fun isBlockedUrl(
        rawUrl: String,
        blockedDomains: Set<String> = DEFAULT_DISTRACTION_DOMAINS
    ): Boolean {
        val host = extractHost(rawUrl)
        if (host.isEmpty()) return false
        return blockedDomains.any { domain ->
            val clean = domain.lowercase().removePrefix("www.")
            host == clean || host.endsWith(".$clean")
        }
    }

    fun formatCountdown(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val minutes = safe / 60
        val seconds = safe % 60
        return "%02d:%02d".format(minutes, seconds)
    }

    /**
     * Splits long article text into clean chunks within Android TextToSpeech limits
     * without cutting sentences in half whenever possible.
     */
    fun chunkTextForSpeech(rawText: String, maxChunkLength: Int = 2800): List<String> {
        val normalized = rawText.replace(Regex("\\s+"), " ").trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length <= maxChunkLength) return listOf(normalized)

        val chunks = mutableListOf<String>()
        var cursor = 0
        while (cursor < normalized.length) {
            val end = (cursor + maxChunkLength).coerceAtMost(normalized.length)
            if (end == normalized.length) {
                chunks.add(normalized.substring(cursor).trim())
                break
            }
            val slice = normalized.substring(cursor, end)
            val sentenceBreak = maxOf(
                slice.lastIndexOf(". "),
                slice.lastIndexOf("! "),
                slice.lastIndexOf("? "),
                slice.lastIndexOf("; ")
            )
            val splitAt = when {
                sentenceBreak >= maxChunkLength / 3 -> cursor + sentenceBreak + 1
                slice.lastIndexOf(' ') > 0 -> cursor + slice.lastIndexOf(' ')
                else -> end
            }
            val part = normalized.substring(cursor, splitAt).trim()
            if (part.isNotEmpty()) chunks.add(part)
            cursor = splitAt
            while (cursor < normalized.length && normalized[cursor].isWhitespace()) cursor++
        }
        return chunks
    }
}
