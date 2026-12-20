package com.chanakya4code.inkforge

import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.chanakya4code.inkforge.core.HapticsManager
import com.chanakya4code.inkforge.core.InkLog
import com.chanakya4code.inkforge.core.TelemetryMonitor
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.GameEngine
import com.chanakya4code.inkforge.game.SampleLevels
import com.chanakya4code.inkforge.sensors.AmbientLightManager
import com.chanakya4code.inkforge.sensors.TiltSensorManager
import com.chanakya4code.inkforge.ui.CompileVerifyScreen
import com.chanakya4code.inkforge.ui.DebugSpikeScreen
import com.chanakya4code.inkforge.ui.GamePlayScreen
import com.chanakya4code.inkforge.ui.HomeScreen
import com.chanakya4code.inkforge.ui.PipelineDebugScreen
import com.chanakya4code.inkforge.ui.ProcessingScreen
import com.chanakya4code.inkforge.ui.theme.InkForgeAITheme
import com.chanakya4code.inkforge.vision.AnalysisResult
import com.chanakya4code.inkforge.vision.BuildResult
import com.chanakya4code.inkforge.vision.CameraCaptureScreen
import com.chanakya4code.inkforge.vision.CandidateLabel
import com.chanakya4code.inkforge.vision.DemoSketchFactory
import com.chanakya4code.inkforge.vision.LevelAnalyzer
import com.chanakya4code.inkforge.vision.LevelBuilder
import com.chanakya4code.inkforge.vision.OcrRuleReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppScreen {
    HOME,
    CAPTURE,
    PROCESSING,
    REVIEW,
    DEBUG_PIPELINE,
    PLAY,
    DEBUG_SPIKES,
}

/**
 * Single-activity host for InkForge AI connecting Capture, Processing, Review, Debug Pipeline, and Play.
 */
class MainActivity : ComponentActivity() {
    private lateinit var tiltSensor: TiltSensorManager
    private lateinit var lightSensor: AmbientLightManager
    private lateinit var haptics: HapticsManager
    private lateinit var ocrReader: OcrRuleReader
    private val telemetry = TelemetryMonitor()

    private var currentScreen by mutableStateOf(AppScreen.HOME)
    private var activeEngine by mutableStateOf<GameEngine?>(null)
    private var captureMessage by mutableStateOf<String?>(null)

    private var processingStep by mutableIntStateOf(0)
    private var processingDetail by mutableStateOf("")
    private var processingJob: Job? = null

    private var currentAnalysis by mutableStateOf<AnalysisResult?>(null)
    private var currentBuild by mutableStateOf<BuildResult?>(null)
    private var candidateLabels by mutableStateOf<Map<Int, CandidateLabel>>(emptyMap())
    private var selectedRules by mutableStateOf<List<Rule>>(emptyList())
    private var selectedTheme by mutableStateOf(Theme.PAPER_DAY)
    private var selectedHeroPower by mutableStateOf(HeroPower.NONE)
    private var manualGoal by mutableStateOf<NRect?>(null)
    private var currentIsDemo by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tiltSensor = TiltSensorManager(this)
        lightSensor = AmbientLightManager(this)
        haptics = HapticsManager(this)
        ocrReader = OcrRuleReader()
        updateDisplayRotation()

        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        setContent {
            InkForgeAITheme {
                BackHandler(enabled = currentScreen != AppScreen.HOME) {
                    when (currentScreen) {
                        AppScreen.DEBUG_PIPELINE -> currentScreen = AppScreen.REVIEW
                        AppScreen.PROCESSING -> {
                            processingJob?.cancel()
                            currentScreen = AppScreen.CAPTURE
                        }
                        AppScreen.REVIEW -> currentScreen = AppScreen.CAPTURE
                        AppScreen.PLAY -> {
                            activeEngine = null
                            currentScreen = if (currentBuild != null) AppScreen.REVIEW else AppScreen.HOME
                        }
                        else -> goHome()
                    }
                }

                LaunchedEffect(currentScreen) {
                    applyWindowMode(immersive = currentScreen == AppScreen.PLAY)
                }

                when (currentScreen) {
                    AppScreen.HOME -> HomeScreen(
                        isDebuggable = isDebuggable,
                        sensorMissing = tiltSensor.isSensorMissing,
                        onScanPaper = {
                            captureMessage = null
                            currentScreen = AppScreen.CAPTURE
                        },
                        onPlayDemoSketch = {
                            captureMessage = null
                            startPipeline(DemoSketchFactory.create(), isDemo = true)
                        },
                        onPlayDemo1 = {
                            clearPipelineState()
                            activeEngine = GameEngine(SampleLevels.demoLevel1(), haptics, telemetry)
                            currentScreen = AppScreen.PLAY
                        },
                        onPlayDemo2 = {
                            clearPipelineState()
                            activeEngine = GameEngine(SampleLevels.demoLevel2(), haptics, telemetry)
                            currentScreen = AppScreen.PLAY
                        },
                        onOpenDebugSpikes = { currentScreen = AppScreen.DEBUG_SPIKES },
                    )

                    AppScreen.CAPTURE -> CameraCaptureScreen(
                        lightManager = lightSensor,
                        statusMessage = captureMessage,
                        onBitmapCaptured = { bmp, isDemo ->
                            captureMessage = null
                            startPipeline(bmp, isDemo)
                        },
                        onBack = { goHome() },
                    )

                    AppScreen.PROCESSING -> ProcessingScreen(
                        currentStepIndex = processingStep,
                        detail = processingDetail,
                        onCancel = {
                            processingJob?.cancel()
                            currentScreen = AppScreen.CAPTURE
                        },
                    )

                    AppScreen.REVIEW -> {
                        val analysis = currentAnalysis
                        val build = currentBuild
                        if (analysis != null && build != null) {
                            CompileVerifyScreen(
                                analysis = analysis,
                                buildResult = build,
                                candidateLabels = candidateLabels,
                                selectedRules = selectedRules,
                                selectedTheme = selectedTheme,
                                selectedHeroPower = selectedHeroPower,
                                isDemo = currentIsDemo,
                                isDebuggable = isDebuggable,
                                onCycleCandidate = { candId, nextType ->
                                    candidateLabels = candidateLabels.toMutableMap().apply {
                                        put(candId, CandidateLabel(nextType, confidence = 1f, source = LabelSource.USER))
                                    }
                                    rebuildFromReview()
                                },
                                onPlaceGoal = { rect ->
                                    manualGoal = rect
                                    rebuildFromReview()
                                },
                                onToggleRule = { rule ->
                                    selectedRules = if (selectedRules.contains(rule)) {
                                        selectedRules - rule
                                    } else {
                                        selectedRules + rule
                                    }
                                    rebuildFromReview()
                                },
                                onSelectTheme = { theme ->
                                    selectedTheme = theme
                                    rebuildFromReview()
                                },
                                onSelectHeroPower = { power ->
                                    selectedHeroPower = power
                                    rebuildFromReview()
                                },
                                onPlay = {
                                    activeEngine = GameEngine(
                                        blueprint = build.blueprint,
                                        haptics = haptics,
                                        telemetry = telemetry,
                                        wallMaskBitmap = build.wallMaskBitmap,
                                        heroSpriteBitmap = build.heroSpriteBitmap,
                                    )
                                    currentScreen = AppScreen.PLAY
                                },
                                onRescan = {
                                    captureMessage = null
                                    currentScreen = AppScreen.CAPTURE
                                },
                                onOpenDebug = { currentScreen = AppScreen.DEBUG_PIPELINE },
                                onBack = { goHome() },
                            )
                        } else {
                            goHome()
                        }
                    }

                    AppScreen.DEBUG_PIPELINE -> {
                        val analysis = currentAnalysis
                        val build = currentBuild
                        if (isDebuggable && analysis != null && build != null) {
                            PipelineDebugScreen(
                                analysis = analysis,
                                buildResult = build,
                                onBack = { currentScreen = AppScreen.REVIEW },
                            )
                        } else {
                            currentScreen = AppScreen.REVIEW
                        }
                    }

                    AppScreen.PLAY -> {
                        val engine = activeEngine
                        if (engine != null) {
                            GamePlayScreen(
                                activity = this,
                                engine = engine,
                                tiltSensor = tiltSensor,
                                onExit = {
                                    activeEngine = null
                                    currentScreen = if (currentBuild != null) AppScreen.REVIEW else AppScreen.HOME
                                },
                            )
                        } else {
                            currentScreen = AppScreen.HOME
                        }
                    }

                    AppScreen.DEBUG_SPIKES -> {
                        if (isDebuggable) {
                            DebugSpikeScreen(activity = this)
                        } else {
                            currentScreen = AppScreen.HOME
                        }
                    }
                }
            }
        }
    }

    private fun startPipeline(sourceBitmap: Bitmap, isDemo: Boolean) {
        processingJob?.cancel()
        currentIsDemo = isDemo
        processingStep = 0
        processingDetail = "Straightening paper sheet…"
        currentScreen = AppScreen.PROCESSING

        processingJob = lifecycleScope.launch {
            try {
                processingStep = 1
                processingDetail = "Finding ink, colour masks & doodles…"
                val initial = withContext(Dispatchers.Default) {
                    LevelAnalyzer.analyze(sourceBitmap)
                }
                processingStep = 3
                processingDetail = "Reading RULES strip (ML Kit OCR)…"
                val ocr = ocrReader.readStrip(initial.warped)
                val rules = com.chanakya4code.inkforge.vision.RuleKeywordMapper.map(ocr.rawText)
                val analysis = AnalysisResult(
                    warped = initial.warped,
                    stripBitmap = initial.stripBitmap,
                    core = initial.core,
                    rulesOcr = rules,
                    ocrText = ocr.rawText,
                    timings = initial.timings.copy(ocrMs = ocr.elapsedMs),
                )
                if (!sourceBitmap.isRecycled && sourceBitmap !== analysis.warped) {
                    sourceBitmap.recycle()
                }

                // Part M mandatory handling for blank page or too much ink.
                val inkRatio = analysis.core.mask.inkRatio
                if (inkRatio < com.chanakya4code.inkforge.core.Config.INK_MIN_RATIO) {
                    analysis.recycle()
                    captureMessage = "No drawing found — use a dark pen and better light."
                    currentScreen = AppScreen.CAPTURE
                    return@launch
                }
                if (inkRatio > com.chanakya4code.inkforge.core.Config.INK_MAX_RATIO) {
                    analysis.recycle()
                    captureMessage = "Too much ink — fill the frame with plain paper."
                    currentScreen = AppScreen.CAPTURE
                    return@launch
                }

                processingStep = 4
                processingDetail = "Building physics level…"
                val initialLabels = emptyMap<Int, CandidateLabel>()
                val initialRules = analysis.rulesOcr.rules
                val initialTheme = Theme.PAPER_DAY
                val initialPower = HeroPower.NONE
                val build = withContext(Dispatchers.Default) {
                    LevelBuilder.build(
                        analysis = analysis,
                        candidateLabels = initialLabels,
                        rules = initialRules,
                        theme = initialTheme,
                        heroPower = initialPower,
                        manualGoal = null,
                        rulesSource = if (initialRules.isNotEmpty()) "ocr" else "none",
                        aiUsed = false,
                        aiMs = null,
                        aiUnavailable = true,
                    )
                }

                if (build.issues.any { it.code == "E_TOO_MUCH_INK" }) {
                    analysis.recycle()
                    captureMessage = "Too much ink — fill the frame with plain paper."
                    currentScreen = AppScreen.CAPTURE
                    return@launch
                }

                clearPipelineState()
                currentAnalysis = analysis
                currentBuild = build
                candidateLabels = initialLabels
                selectedRules = initialRules
                selectedTheme = initialTheme
                selectedHeroPower = initialPower
                manualGoal = null
                InkLog.i(
                    "Pipeline",
                    "Ready: cv=${build.blueprint.stats.cvMs}ms ocr=${analysis.timings.ocrMs}ms " +
                        "blobs=${analysis.core.components.blobs.size} cand=${analysis.core.candidates.size} " +
                        "walls=${build.blueprint.wallRects.size} ink=${"%.4f".format(inkRatio)}",
                )
                currentScreen = AppScreen.REVIEW
            } catch (oom: OutOfMemoryError) {
                InkLog.e("Pipeline", "Out of memory during sketch analysis", oom)
                System.gc()
                captureMessage = "Not enough memory — try again."
                currentScreen = AppScreen.CAPTURE
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                InkLog.e("Pipeline", "Pipeline failed", t)
                captureMessage = "Couldn't read that image."
                currentScreen = AppScreen.CAPTURE
            }
        }
    }

    private fun rebuildFromReview() {
        val analysis = currentAnalysis ?: return
        lifecycleScope.launch {
            val rebuilt = withContext(Dispatchers.Default) {
                LevelBuilder.build(
                    analysis = analysis,
                    candidateLabels = candidateLabels,
                    rules = selectedRules,
                    theme = selectedTheme,
                    heroPower = selectedHeroPower,
                    manualGoal = manualGoal,
                    rulesSource = when {
                        selectedRules.isEmpty() -> "none"
                        selectedRules == analysis.rulesOcr.rules -> "ocr"
                        else -> "user"
                    },
                    aiUsed = false,
                    aiMs = null,
                    aiUnavailable = true,
                )
            }
            currentBuild = rebuilt
        }
    }

    private fun clearPipelineState() {
        currentAnalysis?.recycle()
        currentAnalysis = null
        currentBuild = null
        candidateLabels = emptyMap()
        selectedRules = emptyList()
        selectedTheme = Theme.PAPER_DAY
        selectedHeroPower = HeroPower.NONE
        manualGoal = null
    }

    private fun goHome() {
        processingJob?.cancel()
        activeEngine = null
        captureMessage = null
        clearPipelineState()
        currentScreen = AppScreen.HOME
    }

    override fun onResume() {
        super.onResume()
        updateDisplayRotation()
        tiltSensor.start()
    }

    override fun onPause() {
        tiltSensor.stop()
        super.onPause()
    }

    override fun onDestroy() {
        ocrReader.close()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateDisplayRotation()
    }

    @Suppress("DEPRECATION")
    private fun updateDisplayRotation() {
        val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_90
        } else {
            windowManager.defaultDisplay?.rotation ?: Surface.ROTATION_90
        }
        tiltSensor.displayRotation = rotation
    }

    private fun applyWindowMode(immersive: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attrs
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (immersive) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
