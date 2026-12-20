package com.chanakya4code.inkforge.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.chanakya4code.inkforge.core.InkLog
import java.util.Locale

/** Mode label reported honestly in HUD/Power Panel (Part I7 / C10). */
enum class SpeechMode {
    ON_DEVICE,
    ONLINE,
    UNAVAILABLE,
}

/**
 * Push-to-talk wrapper around Android [SpeechRecognizer] preferring on-device recognition on API 31+ (Part I7).
 */
class VoiceInput(
    context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    val mode: SpeechMode = detectMode()

    @Volatile var isListening: Boolean = false
        private set

    private fun detectMode(): SpeechMode {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val onDev = runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }
                .getOrDefault(false)
            if (onDev) return SpeechMode.ON_DEVICE
        }
        val std = runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
        return if (std) SpeechMode.ONLINE else SpeechMode.UNAVAILABLE
    }

    /** Human-readable honest label for the active recogniser mode. */
    fun modeLabel(): String = when (mode) {
        SpeechMode.ON_DEVICE -> "on-device recogniser"
        SpeechMode.ONLINE -> "online recogniser"
        SpeechMode.UNAVAILABLE -> "speech unavailable — use typed box"
    }

    /** Begins listening (must be called on the main thread after RECORD_AUDIO is granted). */
    fun startListening() {
        if (mode == SpeechMode.UNAVAILABLE) {
            onError("Speech recogniser unavailable — use typed box.")
            return
        }
        runCatching {
            val rec = recognizer ?: createRecognizer().also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.forLanguageTag("en-IN").toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (mode == SpeechMode.ON_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            isListening = true
            rec.startListening(intent)
        }.onFailure {
            isListening = false
            InkLog.w("VoiceInput", "startListening failed", it)
            onError("Could not start microphone — use typed box.")
        }
    }

    /** Signals end of speech when the player releases the hold-to-talk mic button. */
    fun stopListening() {
        if (!isListening) return
        isListening = false
        runCatching { recognizer?.stopListening() }
    }

    /** Releases native SpeechRecognizer resources. */
    fun destroy() {
        isListening = false
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun createRecognizer(): SpeechRecognizer =
        if (mode == SpeechMode.ON_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        } else {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            isListening = false
        }

        override fun onError(error: Int) {
            isListening = false
            InkLog.w("VoiceInput", "Speech error code=$error")
            val msg = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic permission denied — use typed box."
                SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that"
                else -> "Speech error ($error) — use typed box."
            }
            onError(msg)
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isBlank()) {
                onError("I didn't catch that")
            } else {
                onFinal(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) onPartial(text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
