package com.chanakya4code.inkforge.ai

import android.os.SystemClock
import com.chanakya4code.inkforge.core.AiFailure
import com.chanakya4code.inkforge.core.AiResult
import com.chanakya4code.inkforge.core.AiStatus
import com.chanakya4code.inkforge.domain.AiSketchReading
import com.chanakya4code.inkforge.domain.LevelFacts
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.RawVoiceCommand
import java.io.File

/**
 * Deterministic fallback compiler used when the model file is missing, unloaded, slow, or failing (Part H1).
 */
class FallbackRuleCompiler : SketchAiCompiler {
    override val displayName: String = "Rules-only fallback"

    override suspend fun warmUp(): AiStatus = AiStatus.MODEL_MISSING

    override suspend fun readSketch(markedImage: File, candidateIds: List<Int>): AiResult<AiSketchReading> =
        AiResult.Fail(AiFailure.DISABLED, "AI unavailable — using rules")

    override suspend fun parseVoice(transcript: String): AiResult<RawVoiceCommand> {
        val start = SystemClock.elapsedRealtime()
        val parsed = VoiceKeywordParser.parseToRaw(transcript)
        return AiResult.Ok(parsed, SystemClock.elapsedRealtime() - start)
    }

    override suspend fun writeMission(facts: LevelFacts): AiResult<MissionText> {
        val start = SystemClock.elapsedRealtime()
        val text = MissionComposer.template(facts)
        return AiResult.Ok(text, SystemClock.elapsedRealtime() - start)
    }

    override fun close() = Unit
}
