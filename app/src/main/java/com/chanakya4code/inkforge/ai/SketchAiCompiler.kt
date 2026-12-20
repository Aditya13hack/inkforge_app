package com.chanakya4code.inkforge.ai

import com.chanakya4code.inkforge.core.AiResult
import com.chanakya4code.inkforge.core.AiStatus
import com.chanakya4code.inkforge.domain.AiSketchReading
import com.chanakya4code.inkforge.domain.LevelFacts
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.RawVoiceCommand
import java.io.File

/**
 * Common interface implemented by [LiteRtGemmaCompiler], [FallbackRuleCompiler],
 * and test fakes (Part H1).
 */
interface SketchAiCompiler {
    val displayName: String
    suspend fun warmUp(): AiStatus
    suspend fun readSketch(markedImage: File, candidateIds: List<Int>): AiResult<AiSketchReading>
    suspend fun parseVoice(transcript: String): AiResult<RawVoiceCommand>
    suspend fun writeMission(facts: LevelFacts): AiResult<MissionText>
    fun close()
}
