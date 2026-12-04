package com.aibuilt.meera.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class Voice(context: Context) {

    var onMouth: ((Boolean) -> Unit)? = null

    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayDeque<String>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                val engine = tts
                engine?.language = Locale.UK
                engine?.setPitch(1.12f)
                engine?.setSpeechRate(0.98f)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { onMouth?.invoke(true) }
                    override fun onDone(utteranceId: String?) { onMouth?.invoke(false) }
                    @Deprecated("kept for older engines")
                    override fun onError(utteranceId: String?) { onMouth?.invoke(false) }
                })
                while (pending.isNotEmpty()) speak(pending.removeFirst())
            } else {
                ready = false
            }
        }
    }

    fun speak(text: String) {
        val line = text.trim()
        if (line.isEmpty()) return
        val engine = tts
        if (!ready || engine == null) {
            pending.addLast(line)
            return
        }
        engine.speak(line, TextToSpeech.QUEUE_FLUSH, null, "meera-" + System.currentTimeMillis())
    }

    fun stop() {
        onMouth?.invoke(false)
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
