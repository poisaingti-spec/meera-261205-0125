package com.aibuilt.meera.ears

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class Ears(private val context: Context) {

    var onHeard: ((String) -> Unit)? = null
    var onState: ((String) -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var wanted = false
    private var restartAt = 0L

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        wanted = true
        main.post { begin() }
    }

    fun stop() {
        wanted = false
        main.post {
            onState?.invoke("idle")
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }

    private fun begin() {
        if (!wanted || !available) {
            if (!available) onState?.invoke("unavailable")
            return
        }
        runCatching { recognizer?.destroy() }
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { onState?.invoke("listening") }
            override fun onBeginningOfSpeech() { onState?.invoke("hearing") }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { onState?.invoke("thinking") }
            override fun onError(error: Int) {
                onState?.invoke("idle")
                scheduleRestart(900)
            }
            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = list?.firstOrNull().orEmpty()
                if (best.isNotBlank()) onHeard?.invoke(best)
                scheduleRestart(400)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-GB")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { r.startListening(intent) }
    }

    private fun scheduleRestart(delay: Long) {
        if (!wanted) return
        val now = System.currentTimeMillis()
        if (now < restartAt) return
        restartAt = now + delay
        main.postDelayed({ if (wanted) begin() }, delay)
    }
}
