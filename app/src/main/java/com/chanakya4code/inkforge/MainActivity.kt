package com.chanakya4code.inkforge

import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.chanakya4code.inkforge.ai.SketchOrchestrator
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.HapticsManager
import com.chanakya4code.inkforge.core.InkLog
import com.chanakya4code.inkforge.core.SavedLevelSummary
import com.chanakya4code.inkforge.core.ThemeMode
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.GameEngine
import com.chanakya4code.inkforge.game.RescanCarryOver
import com.chanakya4code.inkforge.game.RescanResolver
import com.chanakya4code.inkforge.game.SampleLevels
import com.chanakya4code.inkforge.sensors.AmbientLightManager
import com.chanakya4code.inkforge.sensors.TiltSensorManager
import com.chanakya4code.inkforge.ui.CompileVerifyScreen
import com.chanakya4code.inkforge.ui.CornerAdjustScreen
import com.chanakya4code.inkforge.ui.DebugSpikeScreen
import com.chanakya4code.inkforge.ui.GamePlayScreen
import com.chanakya4code.inkforge.ui.HomeScreen
import com.chanakya4code.inkforge.ui.MyLevelsScreen
import com.chanakya4code.inkforge.ui.PipelineDebugScreen
import com.chanakya4code.inkforge.ui.ProcessingScreen
import com.chanakya4code.inkforge.ui.SettingsScreen
import com.chanakya4code.inkforge.ui.components.PhonePowerPanel
import com.chanakya4code.inkforge.ui.theme.InkForgeAITheme
import com.chanakya4code.inkforge.vision.AnalysisResult
import com.chanakya4code.inkforge.vision.BuildResult
import com.chanakya4code.inkforge.vision.CameraCaptureScreen
import com.chanakya4code.inkforge.vision.CandidateLabel
import com.chanakya4code.inkforge.vision.DemoSketchFactory
import com.chanakya4code.inkforge.vision.LevelAnalyzer
import com.chanakya4code.inkforge.vision.LevelBuilder
import com.chanakya4code.inkforge.vision.OcrRuleReader
import com.chanakya4code.inkforge.vision.PerspectiveWarper
import com.chanakya4code.inkforge.vision.RuleKeywordMapper
import com.chanakya4code.inkforge.vision.SetOfMarkOverlay
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppScreen {
    HOME,
    CAPTURE,
    PROCESSING,
    REVIEW,
    CORNER_ADJUST,
    DEBUG_PIPELINE,
    MY_LEVELS,
    PLAY,
    SETTINGS,
    DEBUG_SPIKES,
}

/**
 * Single-activity host for InkForge AI connecting Capture, Processing, AI labelling, Review,
 * Settings, Debug Pipeline, and Play with rotation-safe application singletons.
 */
class MainActivity : ComponentActivity() {
    private lateinit var app: InkForgeApp
    private lateinit var tiltSensor: TiltSensorManager
    private lateinit var lightSensor: AmbientLightManager
    private lateinit var haptics: HapticsManager
    private lateinit var ocrReader: OcrRuleReader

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
    private var currentMission by mutableStateOf(MissionText("Drawn Ink Run", "Tilt to run, tap to jump, reach the goal."))
    private var currentAiUsed by mutableStateOf(false)
    private var currentAiMs by mutableStateOf<Long?>(null)
    private var currentAiStatusNote by mutableStateOf<String?>(null)
    private var currentRulesSource by mutableStateOf("none")
    private var currentIsDemo by mutableStateOf(false)
    private var rescanCarry by mutableStateOf<RescanCarryOver?>(null)
    private var keepPreviousRules by mutableStateOf(true)
    private var savedLevels by mutableStateOf<List<SavedLevelSummary>>(emptyList())
    private var cornerAdjustBitmap by mutableStateOf<Bitmap?>(null)
    private var micActive by mutableStateOf(false)
    private var hostResumed by mutableStateOf(false)
    private var lastSavedBlueprintId: String? = null
    private val scanSourceFile: File get() = File(cacheDir, "scan_src.jpg")
    private val displayManager by lazy { getSystemService(DisplayManager::class.java) }
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            val activeDisplayId = currentDisplayOrNull()?.displayId ?: Display.DEFAULT_DISPLAY
            if (displayId == activeDisplayId) {
                updateDisplayRotation()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = application as InkForgeApp
        tiltSensor = TiltSensorManager(this)
        lightSensor = AmbientLightManager(this)
        haptics = HapticsManager(this)
        ocrReader = OcrRuleReader()
        updateDisplayRotation()

        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        setContent {
            val settings by app.settings.state.collectAsState()
            val aiStatus by app.engineHolder.status.collectAsState()
            val aiTelemetry by app.engineHolder.telemetry.collectAsState()
            val lightSuggestedTheme by lightSensor.suggestedTheme.collectAsState()
            val powerSnapshot by app.telemetry.powerSnapshot.collectAsState()

            LaunchedEffect(settings) {
                tiltSensor.sensitivity = settings.tiltSensitivity
                tiltSensor.invertTilt = settings.invertTilt
                haptics.enabled = settings.hapticsEnabled
                app.gameMasterVoice.soundEnabled = settings.soundEnabled
                app.soundManager.enabled = settings.soundEnabled
            }

            // Ambient light auto-theme runs only during PLAY when AUTO is enabled (CAPTURE owns lightSensor itself).
            DisposableEffect(hostResumed, currentScreen, settings.themeMode) {
                val shouldRunLight = hostResumed &&
                    currentScreen == AppScreen.PLAY &&
                    settings.themeMode == ThemeMode.AUTO
                if (shouldRunLight) {
                    lightSensor.start()
                }
                onDispose {
                    if (shouldRunLight) {
                        lightSensor.stop()
                    }
                }
            }

            LaunchedEffect(activeEngine, settings.themeMode, lightSuggestedTheme) {
                val engine = activeEngine ?: return@LaunchedEffect
                when (settings.themeMode) {
                    ThemeMode.AUTO -> engine.applyAutoTheme(lightSuggestedTheme)
                    ThemeMode.DAY -> engine.applyAutoTheme(Theme.PAPER_DAY)
                    ThemeMode.NIGHT -> engine.applyAutoTheme(Theme.NEON_NIGHT)
                }
            }

            // 1 Hz device telemetry sampling while Play or Settings is visible and foregrounded.
            LaunchedEffect(hostResumed, currentScreen, settings, micActive) {
                if (!hostResumed) return@LaunchedEffect
                if (currentScreen != AppScreen.PLAY && currentScreen != AppScreen.SETTINGS) return@LaunchedEffect
                while (true) {
                    val activeSensors = buildSet {
                        if (tiltSensor.isActive) add("TILT")
                        if (lightSensor.isActive) add("LIGHT")
                        if (micActive) add("MIC")
                        if (haptics.enabled && currentScreen == AppScreen.PLAY) add("HAPTICS")
                    }
                    app.telemetry.sampleDevice(
                        context = this@MainActivity,
                        ai = app.engineHolder.telemetry.value,
                        activeSensors = activeSensors,
                    )
                    delay(Config.TELEMETRY_PERIOD_MS)
                }
            }

            InkForgeAITheme {
                BackHandler(enabled = currentScreen != AppScreen.HOME) {
                    when (currentScreen) {
                        AppScreen.DEBUG_PIPELINE -> currentScreen = AppScreen.REVIEW
                        AppScreen.CORNER_ADJUST -> {
                            clearCornerAdjustBitmap()
                            currentScreen = AppScreen.REVIEW
                        }
                        AppScreen.PROCESSING -> {
                            processingJob?.cancel()
                            currentScreen = AppScreen.CAPTURE
                        }
                        AppScreen.REVIEW -> currentScreen = AppScreen.CAPTURE
                        AppScreen.PLAY -> {
                            micActive = false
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
                        aiStatus = aiStatus,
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
                            activeEngine = GameEngine(
                                blueprint = SampleLevels.demoLevel1(),
                                haptics = haptics,
                                telemetry = app.telemetry,
                                sound = app.soundManager,
                            )
                            currentScreen = AppScreen.PLAY
                        },
                        onPlayDemo2 = {
                            clearPipelineState()
                            activeEngine = GameEngine(
                                blueprint = SampleLevels.demoLevel2(),
                                haptics = haptics,
                                telemetry = app.telemetry,
                                sound = app.soundManager,
                            )
                            currentScreen = AppScreen.PLAY
                        },
                        onOpenMyLevels = {
                            lifecycleScope.launch {
                                savedLevels = withContext(Dispatchers.IO) { app.levelRepository.list() }
                                currentScreen = AppScreen.MY_LEVELS
                            }
                        },
                        onOpenSettings = { currentScreen = AppScreen.SETTINGS },
                        onOpenDebugSpikes = { currentScreen = AppScreen.DEBUG_SPIKES },
                    )

                    AppScreen.MY_LEVELS -> MyLevelsScreen(
                        levels = savedLevels,
                        onPlay = { id ->
                            lifecycleScope.launch {
                                val bundle = withContext(Dispatchers.IO) { app.levelRepository.load(id) }
                                if (bundle != null) {
                                    clearPipelineState()
                                    activeEngine = GameEngine(
                                        blueprint = bundle.blueprint,
                                        haptics = haptics,
                                        telemetry = app.telemetry,
                                        wallMaskBitmap = null,
                                        heroSpriteBitmap = bundle.heroSprite,
                                        sound = app.soundManager,
                                    )
                                    currentScreen = AppScreen.PLAY
                                }
                            }
                        },
                        onDelete = { id ->
                            lifecycleScope.launch {
                                savedLevels = withContext(Dispatchers.IO) {
                                    app.levelRepository.delete(id)
                                    app.levelRepository.list()
                                }
                            }
                        },
                        onBack = { goHome() },
                    )

                    AppScreen.SETTINGS -> SettingsScreen(
                        settings = settings,
                        aiTelemetry = aiTelemetry,
                        onUpdateSettings = { transform -> app.settings.update(transform) },
                        onUnloadAi = { app.engineHolder.unload() },
                        onReloadAi = {
                            lifecycleScope.launch { app.aiCompiler.warmUp() }
                        },
                        onZeroTilt = { tiltSensor.zero() },
                        onBack = { goHome() },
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
                                aiStatusNote = currentAiStatusNote,
                                isRescan = rescanCarry != null,
                                keepPreviousRules = keepPreviousRules,
                                canAdjustCorners = !currentIsDemo && scanSourceFile.isFile,
                                onAdjustCorners = {
                                    lifecycleScope.launch {
                                        val decoded = withContext(Dispatchers.IO) {
                                            runCatching { BitmapFactory.decodeFile(scanSourceFile.absolutePath) }.getOrNull()
                                        }
                                        if (decoded != null) {
                                            clearCornerAdjustBitmap()
                                            cornerAdjustBitmap = decoded
                                            currentScreen = AppScreen.CORNER_ADJUST
                                        }
                                    }
                                },
                                onToggleKeepPreviousRules = { keep ->
                                    keepPreviousRules = keep
                                    rescanCarry = rescanCarry?.copy(keepPreviousRules = keep)
                                    val carry = rescanCarry
                                    if (carry != null && analysis.rulesOcr.rules.isEmpty()) {
                                        selectedRules = if (keep) carry.previousRules else emptyList()
                                    }
                                    rebuildFromReview()
                                },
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
                                    currentRulesSource = "user"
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
                                    val carry = rescanCarry
                                    lifecycleScope.launch {
                                        if (build.blueprint.id != lastSavedBlueprintId) {
                                            val saved = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    app.levelRepository.save(
                                                        blueprint = build.blueprint,
                                                        sourceWarped = analysis.warped,
                                                        heroSprite = build.heroSpriteBitmap,
                                                    )
                                                }.isSuccess
                                            }
                                            if (saved) lastSavedBlueprintId = build.blueprint.id
                                        }
                                        if (currentScreen != AppScreen.REVIEW) return@launch
                                        activeEngine = GameEngine(
                                            blueprint = build.blueprint,
                                            haptics = haptics,
                                            telemetry = app.telemetry,
                                            wallMaskBitmap = build.wallMaskBitmap,
                                            heroSpriteBitmap = build.heroSpriteBitmap,
                                            initialCoins = carry?.coinsCollected ?: 0,
                                            initialDeaths = carry?.deaths ?: 0,
                                            sound = app.soundManager,
                                        )
                                        rescanCarry = null
                                        currentScreen = AppScreen.PLAY
                                    }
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

                    AppScreen.CORNER_ADJUST -> {
                        val srcBmp = cornerAdjustBitmap
                        if (srcBmp != null && !srcBmp.isRecycled) {
                            CornerAdjustScreen(
                                sourceBitmap = srcBmp,
                                onApply = { quad ->
                                    cornerAdjustBitmap = null
                                    startPipeline(srcBmp, isDemo = false, customQuad = quad)
                                },
                                onCancel = {
                                    clearCornerAdjustBitmap()
                                    currentScreen = AppScreen.REVIEW
                                },
                            )
                        } else {
                            currentScreen = AppScreen.REVIEW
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
                                gameMasterVoice = app.gameMasterVoice,
                                aiCompiler = app.aiCompiler,
                                aiStatus = aiStatus,
                                forceTouchControls = settings.forceTouchControls,
                                onMicActiveChanged = { active -> micActive = active },
                                powerPanelContent = if (settings.showPowerPanel) {
                                    { PhonePowerPanel(snapshot = powerSnapshot) }
                                } else {
                                    null
                                },
                                onRescanToFix = {
                                    rescanCarry = RescanCarryOver(
                                        previousRules = selectedRules.ifEmpty { engine.blueprint.rules },
                                        themeOverride = if (engine.themeOverridden) engine.theme else null,
                                        coinsCollected = engine.coinsCollected,
                                        deaths = engine.deaths,
                                        lastGroundedNorm = engine.lastGroundedNorm(),
                                        keepPreviousRules = true,
                                    )
                                    keepPreviousRules = true
                                    micActive = false
                                    activeEngine = null
                                    captureMessage = "Re-scan your updated sketch — progress and last safe spot carry over."
                                    currentScreen = AppScreen.CAPTURE
                                },
                                onNewSketch = {
                                    rescanCarry = null
                                    micActive = false
                                    activeEngine = null
                                    clearPipelineState()
                                    captureMessage = null
                                    currentScreen = AppScreen.CAPTURE
                                },
                                onExit = {
                                    micActive = false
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

    private fun startPipeline(sourceBitmap: Bitmap, isDemo: Boolean, customQuad: FloatArray? = null) {
        processingJob?.cancel()
        currentIsDemo = isDemo
        processingStep = 0
        processingDetail = "Straightening paper sheet…"
        currentScreen = AppScreen.PROCESSING

        processingJob = lifecycleScope.launch {
            try {
                if (!isDemo && customQuad == null) {
                    withContext(Dispatchers.IO) {
                        runCatching { saveCappedScanSource(sourceBitmap) }
                    }
                }
                processingStep = 1
                processingDetail = "Finding ink, colour masks & doodles…"
                val initial = withContext(Dispatchers.Default) {
                    val quad = customQuad ?: PerspectiveWarper.guideQuad(sourceBitmap.width, sourceBitmap.height)
                    LevelAnalyzer.analyze(sourceBitmap, quad)
                }
                // Drop large source bitmap before OCR / AI inference (Part C rule 7).
                if (!sourceBitmap.isRecycled && sourceBitmap !== initial.warped) {
                    sourceBitmap.recycle()
                }

                processingStep = 3
                processingDetail = "Reading RULES strip (ML Kit OCR)…"
                val ocr = ocrReader.readStrip(initial.warped)
                val ocrRules = RuleKeywordMapper.map(ocr.rawText)
                val analysis = AnalysisResult(
                    warped = initial.warped,
                    stripBitmap = initial.stripBitmap,
                    core = initial.core,
                    rulesOcr = ocrRules,
                    ocrText = ocr.rawText,
                    timings = initial.timings.copy(ocrMs = ocr.elapsedMs),
                )

                val inkRatio = analysis.core.mask.inkRatio
                if (inkRatio < Config.INK_MIN_RATIO) {
                    analysis.recycle()
                    captureMessage = "No drawing found — use a dark pen and better light."
                    currentScreen = AppScreen.CAPTURE
                    return@launch
                }
                if (inkRatio > Config.INK_MAX_RATIO) {
                    analysis.recycle()
                    captureMessage = "Too much ink — fill the frame with plain paper."
                    currentScreen = AppScreen.CAPTURE
                    return@launch
                }

                // Prepare set-of-mark image on Default dispatcher for AI reading.
                processingStep = 4
                processingDetail = "AI reading doodles & mission (or rules fallback)…"
                val markedFile: File? = if (analysis.core.candidates.isNotEmpty() || ocrRules.rules.isEmpty()) {
                    withContext(Dispatchers.IO) {
                        val out = File(File(cacheDir, "ai"), "${UUID.randomUUID()}.jpg")
                        SetOfMarkOverlay.writeMarkedJpeg(analysis.warped, analysis.core.candidates, out)
                    }
                } else {
                    null
                }

                val coinCount = analysis.core.colorObjects.count { it.type == ObjectType.COIN }
                val hazardCount = analysis.core.colorObjects.count {
                    it.type == ObjectType.LAVA || it.type == ObjectType.SPIKE
                }
                val fallbackTheme = if (app.settings.state.value.themeMode == ThemeMode.NIGHT) {
                    Theme.NEON_NIGHT
                } else {
                    Theme.PAPER_DAY
                }
                val extras = SketchOrchestrator.compileExtras(
                    compiler = app.aiCompiler,
                    markedImage = markedFile,
                    candidateIds = analysis.core.candidates.map { it.id },
                    ocrRules = ocrRules.rules,
                    coinCount = coinCount,
                    hazardCount = hazardCount,
                    fallbackTheme = fallbackTheme,
                )

                processingStep = 5
                processingDetail = "Building physics level…"
                val carry = rescanCarry
                val resolvedRescan = carry?.let {
                    RescanResolver.resolve(it, extras.mergedRules, extras.aiTheme ?: fallbackTheme)
                }
                val chosenRules = resolvedRescan?.rules ?: extras.mergedRules
                val chosenTheme = resolvedRescan?.theme ?: (extras.aiTheme ?: fallbackTheme)
                val spawnOverride = resolvedRescan?.overrideSpawnNorm
                val build = withContext(Dispatchers.Default) {
                    LevelBuilder.build(
                        analysis = analysis,
                        candidateLabels = extras.candidateLabels,
                        rules = chosenRules,
                        theme = chosenTheme,
                        heroPower = extras.heroPower,
                        manualGoal = null,
                        mission = extras.mission,
                        rulesSource = extras.rulesSource,
                        aiUsed = extras.aiUsed,
                        aiMs = extras.aiMs,
                        aiUnavailable = !extras.aiUsed,
                        overrideSpawnNorm = spawnOverride,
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
                candidateLabels = extras.candidateLabels
                selectedRules = chosenRules
                selectedTheme = chosenTheme
                selectedHeroPower = extras.heroPower
                manualGoal = null
                currentMission = extras.mission
                currentAiUsed = extras.aiUsed
                currentAiMs = extras.aiMs
                currentAiStatusNote = extras.aiStatusNote
                currentRulesSource = extras.rulesSource

                InkLog.i(
                    "Pipeline",
                    "Ready: cv=${build.blueprint.stats.cvMs}ms ocr=${analysis.timings.ocrMs}ms " +
                        "ai=${extras.aiUsed}/${extras.aiMs}ms walls=${build.blueprint.wallRects.size}",
                )
                currentScreen = AppScreen.REVIEW
            } catch (oom: OutOfMemoryError) {
                InkLog.e("Pipeline", "Out of memory during sketch analysis", oom)
                app.engineHolder.unload()
                System.gc()
                captureMessage = "Not enough memory — try again."
                currentScreen = AppScreen.CAPTURE
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                InkLog.e("Pipeline", "Pipeline failed", t)
                captureMessage = "Couldn't read that image."
                currentScreen = AppScreen.CAPTURE
            }
        }
    }

    private fun rebuildFromReview() {
        val analysis = currentAnalysis ?: return
        val spawnOverride = rescanCarry?.lastGroundedNorm
        lifecycleScope.launch {
            val rebuilt = withContext(Dispatchers.Default) {
                LevelBuilder.build(
                    analysis = analysis,
                    candidateLabels = candidateLabels,
                    rules = selectedRules,
                    theme = selectedTheme,
                    heroPower = selectedHeroPower,
                    manualGoal = manualGoal,
                    mission = currentMission,
                    rulesSource = currentRulesSource,
                    aiUsed = currentAiUsed,
                    aiMs = currentAiMs,
                    aiUnavailable = !currentAiUsed,
                    overrideSpawnNorm = spawnOverride,
                )
            }
            currentBuild = rebuilt
        }
    }

    private fun saveCappedScanSource(source: Bitmap) {
        if (source.isRecycled) return
        val longSide = max(source.width, source.height).coerceAtLeast(1)
        val scale = (Config.CANVAS_W.toFloat() / longSide).coerceAtMost(1f)
        val tw = (source.width * scale).roundToInt().coerceAtLeast(1)
        val th = (source.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(source, tw, th, true) else source
        try {
            FileOutputStream(scanSourceFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
        } finally {
            if (scaled !== source && !scaled.isRecycled) scaled.recycle()
        }
    }

    private fun clearCornerAdjustBitmap() {
        cornerAdjustBitmap?.takeIf { !it.isRecycled }?.recycle()
        cornerAdjustBitmap = null
    }

    private fun clearPipelineState() {
        clearCornerAdjustBitmap()
        currentAnalysis?.recycle()
        currentAnalysis = null
        currentBuild = null
        candidateLabels = emptyMap()
        selectedRules = emptyList()
        selectedTheme = Theme.PAPER_DAY
        selectedHeroPower = HeroPower.NONE
        manualGoal = null
        currentAiUsed = false
        currentAiMs = null
        currentAiStatusNote = null
        currentRulesSource = "none"
        lastSavedBlueprintId = null
    }

    private fun goHome() {
        processingJob?.cancel()
        micActive = false
        activeEngine = null
        captureMessage = null
        rescanCarry = null
        clearPipelineState()
        currentScreen = AppScreen.HOME
    }

    override fun onResume() {
        super.onResume()
        hostResumed = true
        updateDisplayRotation()
        // Needed because ROTATION_90 <-> ROTATION_270 does NOT fire onConfigurationChanged.
        displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        tiltSensor.start()
    }

    override fun onPause() {
        hostResumed = false
        displayManager?.unregisterDisplayListener(displayListener)
        tiltSensor.stop()
        lightSensor.stop()
        super.onPause()
    }

    override fun onDestroy() {
        clearCornerAdjustBitmap()
        ocrReader.close()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateDisplayRotation()
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayOrNull(): Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display
    } else {
        windowManager.defaultDisplay
    }

    private fun updateDisplayRotation() {
        val currentDisplay = currentDisplayOrNull()
        val rotation = currentDisplay?.rotation ?: Surface.ROTATION_90
        if (rotation != tiltSensor.displayRotation) {
            InkLog.i("Tilt", "Display rotation changed: ${tiltSensor.displayRotation} -> $rotation")
        }
        tiltSensor.displayRotation = rotation
        app.telemetry.updateDisplay(currentDisplay)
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
