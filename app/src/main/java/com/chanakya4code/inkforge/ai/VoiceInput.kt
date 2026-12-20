package com.chanakya4code.inkforge.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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

/** Single recognition backend + locale attempt chosen by [SpeechFallbackPlanner]. */
data class SpeechAttempt(
    val mode: SpeechMode,
    val languageTag: String?,
)

/**
 * Pure-Kotlin fallback planner for Android [SpeechRecognizer] (unit-testable on JVM).
 * Starts with the device locale on-device, retries without an explicit language tag,
 * then falls back once to the system default recognizer (with `EXTRA_PREFER_OFFLINE = true`).
 */
object SpeechFallbackPlanner {
    private const val ERR_NETWORK = 2
    private const val ERR_AUDIO = 3
    private const val ERR_SERVER = 4
    private const val ERR_CLIENT = 5
    private const val ERR_TOO_MANY = 10
    private const val ERR_SERVER_DISCONNECTED = 11
    private const val ERR_LANG_NOT_SUPPORTED = 12
    private const val ERR_LANG_UNAVAILABLE = 13

    fun buildAttempts(
        onDeviceAvailable: Boolean,
        standardAvailable: Boolean,
        deviceLocaleTag: String,
    ): List<SpeechAttempt> = buildList {
        val cleanLocale = deviceLocaleTag.takeIf { it.isNotBlank() }
        if (onDeviceAvailable) {
            if (cleanLocale != null) add(SpeechAttempt(SpeechMode.ON_DEVICE, cleanLocale))
            add(SpeechAttempt(SpeechMode.ON_DEVICE, null))
        }
        if (standardAvailable) {
            if (cleanLocale != null && !onDeviceAvailable) {
                add(SpeechAttempt(SpeechMode.ONLINE, cleanLocale))
            }
            add(SpeechAttempt(SpeechMode.ONLINE, null))
        }
    }

    /** Returns true if [errorCode] should advance to the next fallback attempt before showing an error. */
    fun shouldRetryWithNext(errorCode: Int): Boolean = when (errorCode) {
        ERR_NETWORK,
        ERR_AUDIO,
        ERR_SERVER,
        ERR_CLIENT,
        ERR_TOO_MANY,
        ERR_SERVER_DISCONNECTED,
        ERR_LANG_NOT_SUPPORTED,
        ERR_LANG_UNAVAILABLE -> true
        else -> false
    }

    /** Human-readable error text for `SpeechRecognizer.ERROR_*` codes. */
    fun describeError(errorCode: Int): String = when (errorCode) {
        1 -> "Speech timed out — use typed box."
        ERR_NETWORK -> "Speech pack/network unavailable — use typed box."
        ERR_AUDIO -> "Audio error — try again or use typed box."
        ERR_SERVER -> "Speech service error — use typed box."
        ERR_CLIENT -> "Speech client error — try again or use typed box."
        6 -> "No speech heard — tap or hold MIC and speak."
        7 -> "I didn't catch that"
        8 -> "Mic busy — wait a moment and try again."
        9 -> "Mic permission denied — use typed box."
        ERR_TOO_MANY -> "Too many requests — try again shortly."
        ERR_SERVER_DISCONNECTED -> "Speech service disconnected — try again."
        ERR_LANG_NOT_SUPPORTED -> "Speech language not supported — use typed box."
        ERR_LANG_UNAVAILABLE -> "Offline speech pack missing — download it or use typed box."
        else -> "Speech error ($errorCode) — use typed box."
    }
}

/**
 * Push-to-talk / tap-to-talk wrapper around Android [SpeechRecognizer] preferring on-device
 * recognition on API 31+ with automatic locale and system-recognizer fallback (Part I7).
 */
class VoiceInput(
    context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val onDeviceAvailable: Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }.getOrDefault(false)
    } else {
        false
    }
    private val standardAvailable: Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

    private val attempts: List<SpeechAttempt> = SpeechFallbackPlanner.buildAttempts(
        onDeviceAvailable = onDeviceAvailable,
        standardAvailable = standardAvailable,
        deviceLocaleTag = Locale.getDefault().toLanguageTag(),
    )

    private var recognizer: SpeechRecognizer? = null
    private var recognizerMode: SpeechMode? = null
    private var attemptIndex: Int = 0
    private var destroyed: Boolean = false
    private var readyForCurrentAttempt: Boolean = false

    @Volatile var mode: SpeechMode = attempts.firstOrNull()?.mode ?: SpeechMode.UNAVAILABLE
        private set

    @Volatile var isListening: Boolean = false
        private set

    /** Human-readable honest label for the active recogniser mode. */
    fun modeLabel(): String = when (mode) {
        SpeechMode.ON_DEVICE -> "on-device recogniser"
        SpeechMode.ONLINE -> "system recogniser (prefer offline)"
        SpeechMode.UNAVAILABLE -> "speech unavailable — use typed box"
    }

    /** Begins listening (must be called on the main thread after RECORD_AUDIO is granted). */
    fun startListening() {
        if (destroyed) return
        if (attempts.isEmpty()) {
            onError("Speech recogniser unavailable — use typed box.")
            return
        }
        attemptIndex = 0
        startAttempt(attempts[0])
    }

    /** Signals end of speech when the player releases push-to-talk or taps MIC again. */
    fun stopListening() {
        if (!isListening || destroyed) return
        isListening = false
        runCatching { recognizer?.stopListening() }
    }

    /** Releases native SpeechRecognizer resources. */
    fun destroy() {
        destroyed = true
        isListening = false
        mainHandler.removeCallbacksAndMessages(null)
        releaseRecognizer()
    }

    private fun startAttempt(attempt: SpeechAttempt) {
        if (destroyed) return
        mode = attempt.mode
        readyForCurrentAttempt = false
        InkLog.i("VoiceInput", "Starting speech attempt ${attemptIndex + 1}/${attempts.size}: mode=${attempt.mode}, lang=${attempt.languageTag ?: "default"}")

        runCatching {
            if (recognizer == null || recognizerMode != attempt.mode) {
                releaseRecognizer()
                val created = createRecognizer(attempt.mode)
                created.setRecognitionListener(listener)
                recognizer = created
                recognizerMode = attempt.mode
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                if (attempt.languageTag != null) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, attempt.languageTag)
                }
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            isListening = true
            onPartial("Listening (${modeLabel()})…")
            recognizer?.startListening(intent)
        }.onFailure {
            isListening = false
            InkLog.w("VoiceInput", "startListening failed for mode=${attempt.mode}", it)
            if (!tryNextFallback()) {
                onError("Could not start microphone — use typed box.")
            }
        }
    }

    private fun tryNextFallback(): Boolean {
        if (destroyed) return false
        val next = attemptIndex + 1
        if (next >= attempts.size) return false
        attemptIndex = next
        val nextAttempt = attempts[next]
        InkLog.i("VoiceInput", "Retrying speech with fallback attempt ${next + 1}/${attempts.size}: $nextAttempt")
        // Destroy broken recognizer before retrying so Android rebinds cleanly.
        releaseRecognizer()
        mainHandler.post {
            if (!destroyed) startAttempt(nextAttempt)
        }
        return true
    }

    private fun releaseRecognizer() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        recognizerMode = null
    }

    private fun createRecognizer(targetMode: SpeechMode): SpeechRecognizer =
        if (targetMode == SpeechMode.ON_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        } else {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (destroyed) return
            readyForCurrentAttempt = true
            onPartial("Speak now (${modeLabel()})…")
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            isListening = false
        }

        override fun onError(error: Int) {
            if (destroyed) return
            isListening = false
            InkLog.w(
                "VoiceInput",
                "Speech error code=$error (mode=$mode, ready=$readyForCurrentAttempt, attempt=${attemptIndex + 1}/${attempts.size})",
            )
            if (!readyForCurrentAttempt && SpeechFallbackPlanner.shouldRetryWithNext(error) && tryNextFallback()) {
                return
            }
            if (readyForCurrentAttempt && (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) && tryNextFallback()) {
                return
            }
            onError(SpeechFallbackPlanner.describeError(error))
        }

        override fun onResults(results: Bundle?) {
            if (destroyed) return
            isListening = false
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isBlank()) {
                onError("I didn't catch that")
            } else {
                onFinal(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (destroyed) return
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) onPartial(text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
