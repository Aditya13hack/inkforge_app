package com.chanakya4code.inkforge

import android.app.Application
import android.content.ComponentCallbacks2
import com.chanakya4code.inkforge.ai.GameMasterVoice
import com.chanakya4code.inkforge.ai.LiteRtEngineHolder
import com.chanakya4code.inkforge.ai.LiteRtGemmaCompiler
import com.chanakya4code.inkforge.core.AppSettings
import com.chanakya4code.inkforge.core.InkLog
import com.chanakya4code.inkforge.core.LevelRepository
import com.chanakya4code.inkforge.core.SoundManager
import com.chanakya4code.inkforge.core.TelemetryMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Application-scoped singleton holder keeping the LiteRT-LM engine alive across rotations (Part B4 / H2).
 */
class InkForgeApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var settings: AppSettings
        private set
    lateinit var telemetry: TelemetryMonitor
        private set
    lateinit var engineHolder: LiteRtEngineHolder
        private set
    lateinit var aiCompiler: LiteRtGemmaCompiler
        private set
    lateinit var gameMasterVoice: GameMasterVoice
        private set
    lateinit var soundManager: SoundManager
        private set
    lateinit var levelRepository: LevelRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settings = AppSettings(this)
        telemetry = TelemetryMonitor()
        engineHolder = LiteRtEngineHolder(this)
        aiCompiler = LiteRtGemmaCompiler(engineHolder)
        gameMasterVoice = GameMasterVoice(this)
        gameMasterVoice.soundEnabled = settings.state.value.soundEnabled
        soundManager = SoundManager(this)
        soundManager.enabled = settings.state.value.soundEnabled
        levelRepository = LevelRepository(filesDir)

        // Warm up the model ~1.5 s after startup on the AI executor (never blocking UI, Part H2).
        appScope.launch {
            delay(WARMUP_DELAY_MS)
            val status = aiCompiler.warmUp()
            InkLog.i("InkForgeApp", "AI warm-up finished: $status")
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        ) {
            InkLog.w("InkForgeApp", "Trim memory (level=$level) — unloading AI engine")
            engineHolder.unload()
        }
    }

    override fun onTerminate() {
        soundManager.release()
        gameMasterVoice.shutdown()
        aiCompiler.close()
        super.onTerminate()
    }

    companion object {
        private const val WARMUP_DELAY_MS = 1_500L
    }
}
