package com.chanakya4code.inkforge.ai

import android.content.Context
import android.os.SystemClock
import com.chanakya4code.inkforge.core.AiStatus
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.InkLog
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Telemetry snapshot exported by [LiteRtEngineHolder] for the Phone Power Panel (Part H7 / J4). */
data class AiTelemetrySnapshot(
    val status: AiStatus = AiStatus.NOT_STARTED,
    val backend: String = "none",
    val lastTask: String = "none",
    val lastMs: Long? = null,
    val firstLoadMs: Long? = null,
    val modelPath: String = "",
    val modelSizeBytes: Long = 0L,
    val lastError: String? = null,
)

/**
 * Application-scoped single-thread owner of LiteRT-LM [Engine] and active [Conversation] (Part B2 / H2).
 * Every create/send/cancel/close call runs on [aiDispatcher] guarded by [mutex].
 */
class LiteRtEngineHolder(context: Context) {
    private val appContext = context.applicationContext
    private val aiExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "InkForge-AI").apply { isDaemon = true }
    }
    val aiDispatcher = aiExecutor.asCoroutineDispatcher()
    val mutex = Mutex()

    @Volatile var activeEngine: Engine? = null
        private set

    @Volatile var activeConversation: Conversation? = null

    private val _status = MutableStateFlow(AiStatus.NOT_STARTED)
    val status: StateFlow<AiStatus> = _status.asStateFlow()

    private val _telemetry = MutableStateFlow(AiTelemetrySnapshot(modelPath = expectedExternalPath()))
    val telemetry: StateFlow<AiTelemetrySnapshot> = _telemetry.asStateFlow()

    /** Finds the first model file larger than [Config.MODEL_MIN_BYTES] across external/internal dirs. */
    fun findModelFile(): File? {
        val ext = appContext.getExternalFilesDir(null)
            ?.let { File(it, "${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}") }
        val internal = File(appContext.filesDir, "${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}")
        return listOfNotNull(ext, internal).firstOrNull {
            it.isFile && it.length() > Config.MODEL_MIN_BYTES
        }
    }

    /** Returns the primary path users push `gemma-4-E2B-it.litertlm` into via `adb push`. */
    fun expectedExternalPath(): String =
        appContext.getExternalFilesDir(null)
            ?.let { File(it, "${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}").absolutePath }
            ?: File(appContext.filesDir, "${Config.MODEL_DIR_NAME}/${Config.MODEL_FILE_NAME}").absolutePath

    /** Initializes Engine (GPU first, then CPU fallback) if not already loaded. */
    suspend fun ensureInitialized(): AiStatus = withContext(aiDispatcher) {
        mutex.withLock {
            if (activeEngine != null && (_status.value == AiStatus.READY_GPU || _status.value == AiStatus.READY_CPU)) {
                return@withLock _status.value
            }
            val modelFile = findModelFile()
            if (modelFile == null) {
                _status.value = AiStatus.MODEL_MISSING
                _telemetry.value = _telemetry.value.copy(
                    status = AiStatus.MODEL_MISSING,
                    backend = "none",
                    modelPath = expectedExternalPath(),
                    modelSizeBytes = 0L,
                    lastError = null,
                )
                return@withLock AiStatus.MODEL_MISSING
            }

            _status.value = AiStatus.LOADING
            _telemetry.value = _telemetry.value.copy(
                status = AiStatus.LOADING,
                modelPath = modelFile.absolutePath,
                modelSizeBytes = modelFile.length(),
                lastError = null,
            )

            val startMs = SystemClock.elapsedRealtime()
            val gpuAttempt = tryInit(modelFile.absolutePath, Backend.GPU())
            if (gpuAttempt.first != null) {
                val loadMs = SystemClock.elapsedRealtime() - startMs
                activeEngine = gpuAttempt.first
                _status.value = AiStatus.READY_GPU
                _telemetry.value = _telemetry.value.copy(
                    status = AiStatus.READY_GPU,
                    backend = "GPU",
                    firstLoadMs = _telemetry.value.firstLoadMs ?: loadMs,
                    lastTask = "init",
                    lastMs = loadMs,
                )
                InkLog.i("LiteRtHolder", "Initialized GPU backend in ${loadMs} ms")
                return@withLock AiStatus.READY_GPU
            }

            InkLog.w("LiteRtHolder", "GPU init failed (${gpuAttempt.second}); retrying CPU")
            val cpuAttempt = tryInit(modelFile.absolutePath, Backend.CPU())
            if (cpuAttempt.first != null) {
                val loadMs = SystemClock.elapsedRealtime() - startMs
                activeEngine = cpuAttempt.first
                _status.value = AiStatus.READY_CPU
                _telemetry.value = _telemetry.value.copy(
                    status = AiStatus.READY_CPU,
                    backend = "CPU",
                    firstLoadMs = _telemetry.value.firstLoadMs ?: loadMs,
                    lastTask = "init",
                    lastMs = loadMs,
                    lastError = "GPU fallback: ${gpuAttempt.second}",
                )
                InkLog.i("LiteRtHolder", "Initialized CPU backend in ${loadMs} ms")
                return@withLock AiStatus.READY_CPU
            }

            val errMsg = cpuAttempt.second ?: gpuAttempt.second ?: "Unknown init error"
            InkLog.e("LiteRtHolder", "Both GPU and CPU init failed: $errMsg")
            _status.value = AiStatus.ERROR
            _telemetry.value = _telemetry.value.copy(
                status = AiStatus.ERROR,
                backend = "none",
                lastError = errMsg.take(120),
            )
            AiStatus.ERROR
        }
    }

    /** Records latest completed task timing for Phone Power Panel. */
    fun recordTask(taskName: String, ms: Long) {
        _telemetry.value = _telemetry.value.copy(lastTask = taskName, lastMs = ms)
    }

    /** Cancels active generation, closes conversation then engine, and sets status UNLOADED. */
    fun unload() {
        aiExecutor.execute {
            runCatching {
                activeConversation?.let { conv ->
                    runCatching { conv.cancelProcess() }
                    runCatching { conv.close() }
                }
                activeConversation = null
                activeEngine?.let { eng ->
                    if (eng.isInitialized()) runCatching { eng.close() }
                }
                activeEngine = null
                _status.value = AiStatus.UNLOADED
                _telemetry.value = _telemetry.value.copy(status = AiStatus.UNLOADED, backend = "none")
                InkLog.i("LiteRtHolder", "Engine unloaded")
            }.onFailure {
                InkLog.w("LiteRtHolder", "Unload error", it)
            }
        }
    }

    /** Never closes an Engine whose initialize() threw (Part B2 / H2). */
    private fun tryInit(modelPath: String, backend: Backend): Pair<Engine?, String?> {
        return try {
            val cfg = EngineConfig(
                modelPath = modelPath,
                backend = backend,
                visionBackend = backend,
                cacheDir = appContext.cacheDir.path,
            )
            val candidate = Engine(cfg)
            candidate.initialize()
            candidate to null
        } catch (t: Throwable) {
            null to "${t.javaClass.simpleName}: ${t.message}"
        }
    }

    /** Extracts answer text from LiteRT-LM 0.21.0 [Message] (no `.text` property in 0.21.0). */
    fun extractMessageText(message: Message): String {
        val textParts = message.contents.contents
            .filterIsInstance<Content.Text>()
            .joinToString(separator = "") { it.text }
        return textParts.ifEmpty { message.toString() }
    }

    /** Releases engine and shuts down the single-thread AI executor. */
    fun closeAll() {
        unload()
        aiExecutor.shutdown()
    }
}
