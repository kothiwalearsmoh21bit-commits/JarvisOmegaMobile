package com.brahma.omega.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Push-to-talk speech input and optional spoken replies. Never starts listening by itself. */
class VoiceController(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onVoiceError: (String) -> Unit,
    private val onPartialResult: (String) -> Unit = {}
) {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var disposed = false
    private var listening = false
    private var suppressCancelError = false

    init {
        tts = TextToSpeech(context) { status ->
            ttsReady = !disposed && status == TextToSpeech.SUCCESS
            if (ttsReady) tts?.language = Locale.getDefault()
        }
    }

    fun startListening() {
        if (disposed) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onVoiceError("Speech recognition is not available on this device. Install or enable a speech recognition service.")
            return
        }
        try {
            suppressCancelError = false
            val engine = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            listening = true
            onListeningChanged(true)
            engine.startListening(intent)
        } catch (_: SecurityException) {
            listening = false
            onListeningChanged(false)
            onVoiceError("Microphone permission is required for voice input.")
        } catch (e: Exception) {
            listening = false
            onListeningChanged(false)
            onVoiceError(e.message ?: "Could not start speech recognition.")
        }
    }

    fun stopListening() {
        if (!listening) return
        listening = false
        suppressCancelError = true
        try { recognizer?.cancel() } catch (_: Exception) { suppressCancelError = false }
        onListeningChanged(false)
        onPartialResult("")
    }

    fun speak(text: String) {
        if (disposed || !ttsReady || text.isBlank()) return
        val safeText = text.take(3500)
        tts?.speak(safeText, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun dispose() {
        if (disposed) return
        disposed = true
        try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) { }
        recognizer = null
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) { }
        tts = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
        override fun onPartialResults(partialResults: Bundle?) {
            if (!listening || disposed) return
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotBlank()) onPartialResult(partial.take(240))
        }

        override fun onResults(results: Bundle?) {
            listening = false
            onListeningChanged(false)
            onPartialResult("")
            val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            if (phrase.isNotBlank()) onResult(phrase) else onVoiceError("I didn't catch that. Tap the microphone and try again.")
        }

        override fun onError(error: Int) {
            listening = false
            onListeningChanged(false)
            onPartialResult("")
            if (suppressCancelError) { suppressCancelError = false; return }
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                SpeechRecognizer.ERROR_CLIENT -> "Speech recognition was interrupted."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network unavailable."
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that. Try again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Try again shortly."
                else -> "Speech recognition failed (code $error)."
            }
            onVoiceError(message)
        }
    }
}
