package com.veloce.browser.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.veloce.browser.data.TtsReadState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Native Android TextToSpeech wrapper for reading web articles aloud offline.
 */
class PageSpeaker(context: Context) {

    private val _state = MutableStateFlow(TtsReadState())
    val state: StateFlow<TtsReadState> = _state.asStateFlow()

    @Volatile
    private var ready = false

    @Volatile
    private var pendingSpeak: Pair<String, String>? = null

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val localeResult = engine.setLanguage(Locale.getDefault())
                if (localeResult == TextToSpeech.LANG_MISSING_DATA ||
                    localeResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    engine.setLanguage(Locale("es", "ES"))
                }
                engine.setSpeechRate(1.02f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == "veloce_tts_last") {
                            _state.value = TtsReadState(isSpeaking = false, title = "")
                        }
                    }

                    @Deprecated("Deprecated in Android API 21")
                    override fun onError(utteranceId: String?) {
                        _state.value = TtsReadState(isSpeaking = false, title = "")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _state.value = TtsReadState(isSpeaking = false, title = "")
                    }
                })
                ready = true
                pendingSpeak?.let { (title, text) ->
                    pendingSpeak = null
                    speakInternal(title, text)
                }
            }
        }
    }

    fun speak(title: String, text: String): Boolean {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return false
        if (!ready) {
            pendingSpeak = title to cleanText
            _state.value = TtsReadState(isSpeaking = true, title = title.ifBlank { "Leyendo página..." })
            return true
        }
        return speakInternal(title, cleanText)
    }

    private fun speakInternal(title: String, text: String): Boolean {
        val engine = tts ?: return false
        val maxLen = (TextToSpeech.getMaxSpeechInputLength() - 200).coerceIn(1000, 3200)
        val chunks = FocusModeHelper.chunkTextForSpeech(text, maxChunkLength = maxLen)
        if (chunks.isEmpty()) return false

        engine.stop()
        _state.value = TtsReadState(
            isSpeaking = true,
            title = title.ifBlank { "Lectura en voz alta" }
        )

        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = if (index == chunks.lastIndex) "veloce_tts_last" else "veloce_tts_$index"
            engine.speak(chunk, mode, null, utteranceId)
        }
        return true
    }

    fun stop() {
        pendingSpeak = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _state.value = TtsReadState(isSpeaking = false, title = "")
    }

    fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}
