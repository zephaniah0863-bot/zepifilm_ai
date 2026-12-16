package com.example.media

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.data.model.SupportedLanguages
import java.util.Locale

class VoicePreviewManager(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
        }
    }

    fun speak(
        text: String,
        languageName: String = "English",
        pitch: Float = 1.0f,
        speechRate: Float = 1.0f,
    ): Boolean {
        val engine = tts ?: return false
        if (!ready || text.isBlank()) return false
        val code = SupportedLanguages.all.firstOrNull {
            it.first.equals(languageName, ignoreCase = true)
        }?.second ?: "en"
        engine.language = Locale.forLanguageTag(code)
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zepifilm_${System.currentTimeMillis()}")
        return true
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
