package com.veloce.browser.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class TextSegment(
    val id: Int,
    val text: String
)

/**
 * Performs fast, CSP-proof webpage translation from Android's network layer
 * and fetches remote EasyList/uBlock filter lists on demand.
 */
object PageTranslator {
    private const val MAX_BATCH_CHARS = 1400
    private const val DELIMITER = "\n§§§\n"

    suspend fun translateSegments(
        segments: List<TextSegment>,
        targetLang: String
    ): List<TextSegment> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext emptyList()

        val translatedAll = mutableListOf<TextSegment>()
        val batches = chunkSegments(segments)

        for (batch in batches) {
            val joined = batch.joinToString(DELIMITER) { it.text }
            val translatedJoined = translateBlock(joined, targetLang)
            if (translatedJoined != null) {
                val parts = translatedJoined.split(Regex("\\s*§§§\\s*"))
                if (parts.size == batch.size) {
                    batch.forEachIndexed { idx, seg ->
                        translatedAll.add(TextSegment(seg.id, parts[idx].trim()))
                    }
                } else {
                    // Fallback: translate individually if delimiter count shifted
                    for (seg in batch) {
                        val single = translateBlock(seg.text, targetLang)
                        if (!single.isNullOrBlank()) {
                            translatedAll.add(TextSegment(seg.id, single.trim()))
                        }
                    }
                }
            }
        }
        translatedAll
    }

    suspend fun fetchRemoteFilterList(urlString: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(urlString.trim())
            require(url.protocol == "https" || url.protocol == "http") { "URL inválida" }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 12_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "VeloceBrowser/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    error("HTTP ${conn.responseCode}")
                }
                conn.inputStream.bufferedReader().use { reader ->
                    val sb = StringBuilder()
                    var lines = 0
                    while (lines < 3000) {
                        val line = reader.readLine() ?: break
                        sb.appendLine(line)
                        lines++
                    }
                    sb.toString()
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun chunkSegments(segments: List<TextSegment>): List<List<TextSegment>> {
        val result = mutableListOf<List<TextSegment>>()
        var current = mutableListOf<TextSegment>()
        var currentLen = 0
        for (seg in segments) {
            if (current.isNotEmpty() && currentLen + seg.text.length + DELIMITER.length > MAX_BATCH_CHARS) {
                result.add(current)
                current = mutableListOf()
                currentLen = 0
            }
            current.add(seg)
            currentLen += seg.text.length + DELIMITER.length
        }
        if (current.isNotEmpty()) result.add(current)
        return result
    }

    private fun translateBlock(text: String, targetLang: String): String? {
        return try {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val endpoint =
                "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$encoded"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode !in 200..299) return null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parseGoogleTranslateResponse(body)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseGoogleTranslateResponse(jsonBody: String): String? {
        return try {
            val root = JSONArray(jsonBody)
            val sentences = root.optJSONArray(0) ?: return null
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val entry = sentences.optJSONArray(i) ?: continue
                val piece = entry.optString(0, "")
                sb.append(piece)
            }
            sb.toString().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
