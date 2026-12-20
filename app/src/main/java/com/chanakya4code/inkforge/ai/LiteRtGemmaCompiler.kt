package com.chanakya4code.inkforge.ai

import android.os.SystemClock
import com.chanakya4code.inkforge.core.AiFailure
import com.chanakya4code.inkforge.core.AiResult
import com.chanakya4code.inkforge.core.AiStatus
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.InkLog
import com.chanakya4code.inkforge.domain.AiSketchReading
import com.chanakya4code.inkforge.domain.LevelFacts
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.RawVoiceCommand
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Real on-device Gemma 4 E2B compiler backed by [LiteRtEngineHolder] (Parts H2–H7).
 * Uses one fresh Conversation per task, thinking disabled, streaming with timeout + cancel,
 * single JSON retry on sketch INVALID_OUTPUT, and an in-memory LRU(5) SHA-256 sketch cache.
 */
class LiteRtGemmaCompiler(
    private val holder: LiteRtEngineHolder,
) : SketchAiCompiler {
    override val displayName: String = "Gemma 4 E2B (LiteRT-LM)"

    // In-memory LRU(5) cache keyed by SHA-256 of marked JPEG bytes (Part H7).
    private val sketchCache = object : LinkedHashMap<String, AiSketchReading>(5, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AiSketchReading>?): Boolean =
            size > SKETCH_CACHE_CAPACITY
    }

    override suspend fun warmUp(): AiStatus = holder.ensureInitialized()

    override suspend fun readSketch(markedImage: File, candidateIds: List<Int>): AiResult<AiSketchReading> {
        val startMs = SystemClock.elapsedRealtime()
        return try {
            val cacheKey = sha256(markedImage)
            synchronized(sketchCache) { sketchCache[cacheKey] }?.let { cached ->
                val ms = SystemClock.elapsedRealtime() - startMs
                holder.recordTask("sketch(cache)", ms)
                return AiResult.Ok(cached, ms)
            }

            val basePrompt = Prompts.sketchUser(candidateIds)
            val firstRes = runConversation(
                taskName = "sketch",
                systemPrompt = Prompts.SKETCH_SYSTEM,
                contents = Contents.of(
                    Content.ImageFile(markedImage.absolutePath),
                    Content.Text(basePrompt),
                ),
                timeoutMs = Config.AI_SKETCH_TIMEOUT_MS,
            )
            val firstText = when (firstRes) {
                is AiResult.Ok -> firstRes.value
                is AiResult.Fail -> return firstRes
            }
            val parsedFirst = AiJsonParser.decodeSketch(firstText)
            if (parsedFirst != null) {
                synchronized(sketchCache) { sketchCache[cacheKey] = parsedFirst }
                val totalMs = SystemClock.elapsedRealtime() - startMs
                holder.recordTask("sketch", totalMs)
                return AiResult.Ok(parsedFirst, totalMs)
            }

            // Single retry within remaining timeout budget (Part H5).
            val remainingMs = Config.AI_SKETCH_TIMEOUT_MS - (SystemClock.elapsedRealtime() - startMs)
            if (remainingMs < MIN_RETRY_BUDGET_MS) {
                return AiResult.Fail(AiFailure.INVALID_OUTPUT, "Sketch JSON invalid; no retry budget")
            }
            InkLog.w("LiteRtGemma", "Invalid sketch JSON on attempt 1; retrying once (${remainingMs}ms left)")
            val retryRes = runConversation(
                taskName = "sketch_retry",
                systemPrompt = Prompts.SKETCH_SYSTEM,
                contents = Contents.of(
                    Content.ImageFile(markedImage.absolutePath),
                    Content.Text(basePrompt + Prompts.RETRY_JSON_SUFFIX),
                ),
                timeoutMs = remainingMs,
            )
            val retryText = when (retryRes) {
                is AiResult.Ok -> retryRes.value
                is AiResult.Fail -> return retryRes
            }
            val parsedRetry = AiJsonParser.decodeSketch(retryText)
                ?: return AiResult.Fail(AiFailure.INVALID_OUTPUT, "Sketch JSON invalid after retry")

            synchronized(sketchCache) { sketchCache[cacheKey] = parsedRetry }
            val totalMs = SystemClock.elapsedRealtime() - startMs
            holder.recordTask("sketch", totalMs)
            AiResult.Ok(parsedRetry, totalMs)
        } catch (oom: OutOfMemoryError) {
            InkLog.e("LiteRtGemma", "OOM during readSketch", oom)
            holder.unload()
            AiResult.Fail(AiFailure.OUT_OF_MEMORY, "Out of memory during AI sketch read")
        } finally {
            runCatching { markedImage.delete() }
        }
    }

    override suspend fun parseVoice(transcript: String): AiResult<RawVoiceCommand> {
        val rawRes = runConversation(
            taskName = "voice",
            systemPrompt = Prompts.VOICE_SYSTEM,
            contents = Contents.of(Prompts.voiceUser(transcript)),
            timeoutMs = Config.AI_VOICE_TIMEOUT_MS,
        )
        val rawText = when (rawRes) {
            is AiResult.Ok -> rawRes.value
            is AiResult.Fail -> return rawRes
        }
        val parsed = AiJsonParser.decodeVoice(rawText)
            ?: return AiResult.Fail(AiFailure.INVALID_OUTPUT, "Voice JSON invalid")
        holder.recordTask("voice", rawRes.ms)
        return AiResult.Ok(parsed, rawRes.ms)
    }

    override suspend fun writeMission(facts: LevelFacts): AiResult<MissionText> {
        val rawRes = runConversation(
            taskName = "mission",
            systemPrompt = Prompts.MISSION_SYSTEM,
            contents = Contents.of(Prompts.missionUser(facts)),
            timeoutMs = Config.AI_MISSION_TIMEOUT_MS,
        )
        val rawText = when (rawRes) {
            is AiResult.Ok -> rawRes.value
            is AiResult.Fail -> return rawRes
        }
        val parsed = AiJsonParser.parseMission(rawText)
            ?: return AiResult.Fail(AiFailure.INVALID_OUTPUT, "Mission JSON invalid")
        holder.recordTask("mission", rawRes.ms)
        return AiResult.Ok(parsed, rawRes.ms)
    }

    override fun close() {
        synchronized(sketchCache) { sketchCache.clear() }
        holder.closeAll()
    }

    private suspend fun runConversation(
        taskName: String,
        systemPrompt: String,
        contents: Contents,
        timeoutMs: Long,
    ): AiResult<String> {
        val status = holder.ensureInitialized()
        if (status == AiStatus.MODEL_MISSING) return AiResult.Fail(AiFailure.MODEL_MISSING)
        if (status != AiStatus.READY_GPU && status != AiStatus.READY_CPU) {
            return AiResult.Fail(AiFailure.ENGINE_ERROR, "Status=$status")
        }

        if (!holder.mutex.tryLock()) {
            return AiResult.Fail(AiFailure.BUSY, "AI engine busy")
        }
        return try {
            withContext(holder.aiDispatcher) {
                val engine = holder.activeEngine
                    ?: return@withContext AiResult.Fail(AiFailure.ENGINE_ERROR, "Engine null")
                val cfg = ConversationConfig(
                    systemInstruction = Contents.of(systemPrompt),
                    samplerConfig = SamplerConfig(
                        topK = Config.AI_TOP_K,
                        topP = Config.AI_TOP_P,
                        temperature = Config.AI_TEMPERATURE,
                        seed = 0,
                    ),
                    thinkingConfig = ThinkingConfig(enableThinking = false),
                    maxOutputToken = Config.AI_MAX_OUTPUT_TOKENS,
                )
                val startMs = SystemClock.elapsedRealtime()
                val conv = engine.createConversation(cfg)
                holder.activeConversation = conv
                try {
                    val builder = StringBuilder()
                    val finished = withTimeoutOrNull(timeoutMs) {
                        conv.sendMessageStream(contents).collect { chunk ->
                            builder.append(holder.extractMessageText(chunk))
                        }
                        true
                    }
                    val elapsed = SystemClock.elapsedRealtime() - startMs
                    if (finished == null) {
                        runCatching { conv.cancelProcess() }
                        InkLog.w("LiteRtGemma", "$taskName timed out after ${timeoutMs}ms")
                        return@withContext AiResult.Fail(AiFailure.TIMEOUT, "Timed out after ${timeoutMs}ms")
                    }
                    val text = builder.toString().trim()
                    holder.recordTask(taskName, elapsed)
                    InkLog.i("LiteRtGemma", "$taskName ok in ${elapsed}ms len=${text.length}")
                    AiResult.Ok(text, elapsed)
                } finally {
                    holder.activeConversation = null
                    runCatching { conv.close() }
                }
            }
        } catch (oom: OutOfMemoryError) {
            InkLog.e("LiteRtGemma", "OOM during $taskName", oom)
            holder.unload()
            AiResult.Fail(AiFailure.OUT_OF_MEMORY, "Out of memory")
        } catch (t: Throwable) {
            InkLog.e("LiteRtGemma", "AI $taskName failed", t)
            AiResult.Fail(AiFailure.ENGINE_ERROR, "${t.javaClass.simpleName}: ${t.message}")
        } finally {
            holder.mutex.unlock()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(file.readBytes())
        return hash.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val SKETCH_CACHE_CAPACITY = 5
        private const val MIN_RETRY_BUDGET_MS = 1_500L
    }
}
