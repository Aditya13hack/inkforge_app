package com.chanakya4code.inkforge.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import com.chanakya4code.inkforge.core.InkLog
import java.util.Locale
import kotlin.random.Random

/**
 * Offline Android TextToSpeech wrapper with always-on caption callback and en-IN -> US fallback (Part J3).
 */
class GameMasterVoice(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile var soundEnabled: Boolean = true
    var onCaption: ((String) -> Unit)? = null

    init {
        runCatching {
            tts = TextToSpeech(appContext, this)
        }.onFailure {
            InkLog.w("GameMasterVoice", "TTS init failed; captions only", it)
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            InkLog.w("GameMasterVoice", "TTS unavailable (status=$status); captions only")
            return
        }
        val engine = tts ?: return
        val enIn = Locale.forLanguageTag("en-IN")
        val resIn = engine.setLanguage(enIn)
        if (resIn == TextToSpeech.LANG_MISSING_DATA || resIn == TextToSpeech.LANG_NOT_SUPPORTED) {
            val resUs = engine.setLanguage(Locale.US)
            ready = resUs != TextToSpeech.LANG_MISSING_DATA && resUs != TextToSpeech.LANG_NOT_SUPPORTED
        } else {
            ready = true
        }
        InkLog.i("GameMasterVoice", "TTS ready=$ready")
    }

    /** Speaks [text] with QUEUE_FLUSH if enabled/ready and ALWAYS delivers the caption. */
    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        onCaption?.invoke(clean)
        if (!soundEnabled || !ready) return
        runCatching {
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "inkforge_${System.nanoTime()}")
        }.onFailure {
            InkLog.w("GameMasterVoice", "TTS speak failed", it)
        }
    }

    fun speakMissionStart(title: String, intro: String) {
        speak("$title. $intro")
    }

    fun speakWin() {
        speak(winQuips[Random.nextInt(winQuips.size)])
    }

    fun speakDeath() {
        speak(lossQuips[Random.nextInt(lossQuips.size)])
    }

    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }

    companion object {
        private val winQuips = listOf(
            "Flag captured. Clean sketch run!",
            "Level cleared. Your drawing held up!",
            "Victory! Time to sketch something harder.",
            "Nice line work. Goal reached!",
            "Crushed it! Ready for the next sheet?",
            "Paper conquered. Well played!",
        )
        private val lossQuips = listOf(
            "Oof, watch that gap!",
            "Close one. Tilt steady and try again.",
            "Back to spawn. You have got this.",
            "Gravity wins that round.",
            "Ouch. Add a bridge if you want to rescan!",
            "Keep going — next jump is yours.",
        )
    }
}
