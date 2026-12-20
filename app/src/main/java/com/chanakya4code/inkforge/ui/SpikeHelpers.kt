package com.chanakya4code.inkforge.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.speech.SpeechRecognizer
import android.view.Display
import android.view.Window
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.InkLog
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pure helper functions executing Phase 0 verification spikes B, C, and display/speech probes.
 */
internal object SpikeHelpers {
    private val aiExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "InkForge-SpikeAI").apply { isDaemon = true }
    }
    private val aiDispatcher = aiExecutor.asCoroutineDispatcher()

    /** Spike B: generates a crisp "MOON" bitmap and runs bundled ML Kit Latin OCR. */
    suspend fun runOcrSpike(): String = withContext(Dispatchers.Default) {
        val bitmap = Bitmap.createBitmap(480, 160, Bitmap.Config.ARGB_8888)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 96f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("MOON", 240f, 114f, paint)

            val startMs = SystemClock.elapsedRealtime()
            val text = withTimeoutOrNull(Config.OCR_TIMEOUT_MS) {
                suspendCancellableCoroutine<String> { cont ->
                    recognizer.process(InputImage.fromBitmap(bitmap, 0))
                        .addOnSuccessListener { result ->
                            if (cont.isActive) cont.resume(result.text.trim())
                        }
                        .addOnFailureListener { err ->
                            if (cont.isActive) cont.resume("ERROR: ${err.javaClass.simpleName}: ${err.message}")
                        }
                }
            }
            val elapsed = SystemClock.elapsedRealtime() - startMs
            val resultText = text ?: "TIMEOUT after ${Config.OCR_TIMEOUT_MS} ms"
            val containsMoon = resultText.uppercase().contains("MOON")
            InkLog.i("SpikeB", "OCR='$resultText' containsMoon=$containsMoon ms=$elapsed")
            "Spike B (ML Kit OCR):\n" +
                "Text: \"$resultText\"\n" +
                "Contains MOON: $containsMoon\n" +
                "Time: ${elapsed} ms"
        } catch (t: Throwable) {
            InkLog.e("SpikeB", "OCR spike failed", t)
            "Spike B FAILED: ${t.javaClass.simpleName}: ${t.message}"
        } finally {
            recognizer.close()
            bitmap.recycle()
        }
    }

    /** Queries SpeechRecognizer availability on the real device for docs/VERIFIED_APIS.md. */
    fun probeSpeechRecognizer(context: Context): String {
        val standard = SpeechRecognizer.isRecognitionAvailable(context)
        val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context).toString()
            } catch (t: Throwable) {
                "error(${t.javaClass.simpleName})"
            }
        } else {
            "n/a (API ${Build.VERSION.SDK_INT} < 31)"
        }
        return "SpeechRecognizer: standard=$standard, onDevice=$onDevice"
    }

    /** Resolves the external/internal Gemma model file if present and larger than minimum size. */
    fun findModelFile(context: Context): File? {
        val ext = context.getExternalFilesDir(null)
            ?.let { File(it, "${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}") }
        val internal = File(context.filesDir, "${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}")
        return listOfNotNull(ext, internal).firstOrNull {
            it.isFile && it.length() > Config.MODEL_MIN_BYTES
        }
    }

    /** Spike C: checks model file, initializes LiteRT-LM GPU→CPU, runs text + red-circle image prompts. */
    suspend fun runLiteRtSpike(context: Context): String = withContext(aiDispatcher) {
        val modelFile = findModelFile(context)
        if (modelFile == null) {
            val expectedPath = context.getExternalFilesDir(null)
                ?.let { File(it, "${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}").absolutePath }
                ?: "filesDir/${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}"
            InkLog.i("SpikeC", "MODEL_MISSING expected=$expectedPath")
            return@withContext "Spike C (LiteRT-LM): MODEL_MISSING\n" +
                "Expected >500 MB file at:\n$expectedPath"
        }

        val tempDir = File(context.cacheDir, "ai").apply { mkdirs() }
        val redCircleFile = File(tempDir, "spike_red_circle.jpg")
        var engine: Engine? = null
        var backendLabel = "none"
        var initMs = 0L

        try {
            val initStart = SystemClock.elapsedRealtime()
            val gpuResult = tryInitEngine(modelFile.absolutePath, Backend.GPU(), context.cacheDir.path)
            if (gpuResult.first != null) {
                engine = gpuResult.first
                backendLabel = "GPU"
            } else {
                InkLog.w("SpikeC", "GPU init failed: ${gpuResult.second}; falling back to CPU")
                val cpuResult = tryInitEngine(modelFile.absolutePath, Backend.CPU(), context.cacheDir.path)
                if (cpuResult.first != null) {
                    engine = cpuResult.first
                    backendLabel = "CPU"
                } else {
                    return@withContext "Spike C (LiteRT-LM): ERROR\n" +
                        "GPU failed: ${gpuResult.second}\n" +
                        "CPU failed: ${cpuResult.second}"
                }
            }
            val activeEngine = engine ?: return@withContext "Spike C (LiteRT-LM): ERROR (engine null)"
            initMs = SystemClock.elapsedRealtime() - initStart

            val textStart = SystemClock.elapsedRealtime()
            val textReply = activeEngine.createConversation(
                ConversationConfig(
                    samplerConfig = SamplerConfig(
                        topK = Config.AI_TOP_K,
                        topP = Config.AI_TOP_P,
                        temperature = Config.AI_TEMPERATURE,
                        seed = 0,
                    ),
                    thinkingConfig = ThinkingConfig(enableThinking = false),
                    maxOutputToken = 64,
                )
            ).use { conv ->
                val msg = conv.sendMessage(Contents.of("Reply with the single word OK"))
                extractMessageText(msg)
            }
            val textMs = SystemClock.elapsedRealtime() - textStart

            writeRedCircleJpeg(redCircleFile)
            val imgStart = SystemClock.elapsedRealtime()
            val imgReply = activeEngine.createConversation(
                ConversationConfig(
                    samplerConfig = SamplerConfig(
                        topK = Config.AI_TOP_K,
                        topP = Config.AI_TOP_P,
                        temperature = Config.AI_TEMPERATURE,
                        seed = 0,
                    ),
                    thinkingConfig = ThinkingConfig(enableThinking = false),
                    maxOutputToken = 64,
                )
            ).use { conv ->
                val msg = conv.sendMessage(
                    Contents.of(
                        Content.ImageFile(redCircleFile.absolutePath),
                        Content.Text("What colour is the circle? One word."),
                    )
                )
                extractMessageText(msg)
            }
            val imgMs = SystemClock.elapsedRealtime() - imgStart

            val summary = "Spike C (LiteRT-LM):\n" +
                "Backend: $backendLabel\n" +
                "Init: ${initMs} ms\n" +
                "Text reply: \"$textReply\" (${textMs} ms)\n" +
                "Image reply: \"$imgReply\" (${imgMs} ms)"
            InkLog.i("SpikeC", summary.replace("\n", " | "))
            summary
        } catch (t: Throwable) {
            InkLog.e("SpikeC", "LiteRT-LM spike failed", t)
            "Spike C FAILED ($backendLabel): ${t.javaClass.simpleName}: ${t.message}"
        } finally {
            runCatching { redCircleFile.delete() }
            if (engine != null && engine.isInitialized()) {
                runCatching { engine.close() }
                    .onFailure { InkLog.w("SpikeC", "Engine close error", it) }
            }
        }
    }

    /** Never closes an Engine whose initialize() threw, per Part B2 / H2. */
    private fun tryInitEngine(
        modelPath: String,
        backend: Backend,
        cachePath: String,
    ): Pair<Engine?, String?> {
        return try {
            val cfg = EngineConfig(
                modelPath = modelPath,
                backend = backend,
                visionBackend = backend,
                cacheDir = cachePath,
            )
            val candidate = Engine(cfg)
            candidate.initialize()
            candidate to null
        } catch (t: Throwable) {
            null to "${t.javaClass.simpleName}: ${t.message}"
        }
    }

    /** Extracts plain answer text from LiteRT-LM 0.21.0 Message (no .text property in 0.21.0). */
    fun extractMessageText(message: Message): String {
        val textParts = message.contents.contents
            .filterIsInstance<Content.Text>()
            .joinToString(separator = "") { it.text }
            .trim()
        return textParts.ifEmpty { message.toString().trim() }
    }

    private fun writeRedCircleJpeg(target: File) {
        val bmp = Bitmap.createBitmap(384, 384, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED }
            canvas.drawCircle(192f, 192f, 110f, paint)
            FileOutputStream(target).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
        } finally {
            bmp.recycle()
        }
    }

    /** Logs and returns current display refresh rate and supported modes. */
    @Suppress("DEPRECATION")
    fun describeDisplay(display: Display?, window: Window?): Pair<Float, String> {
        if (display == null) return 60f to "Display: n/a"
        val modes = display.supportedModes
        val maxHz = modes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        window?.let {
            val attrs = it.attributes
            attrs.preferredRefreshRate = maxHz
            it.attributes = attrs
        }
        val modeList = modes.map { "${it.physicalWidth}x${it.physicalHeight}@${"%.1f".format(it.refreshRate)}Hz" }
            .distinct()
            .joinToString(", ")
        val info = "Refresh now=${"%.1f".format(display.refreshRate)}Hz max=${"%.1f".format(maxHz)}Hz\nModes: $modeList"
        InkLog.i("SpikeE", info.replace("\n", " | "))
        return maxHz to info
    }
}
