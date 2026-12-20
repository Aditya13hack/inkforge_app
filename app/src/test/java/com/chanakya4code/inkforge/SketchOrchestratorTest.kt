package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.ai.SketchAiCompiler
import com.chanakya4code.inkforge.ai.SketchOrchestrator
import com.chanakya4code.inkforge.core.AiFailure
import com.chanakya4code.inkforge.core.AiResult
import com.chanakya4code.inkforge.core.AiStatus
import com.chanakya4code.inkforge.domain.AiLabel
import com.chanakya4code.inkforge.domain.AiSketchReading
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.LevelFacts
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.RawVoiceCommand
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeSketchAiCompiler(
    var sketchResponse: AiResult<AiSketchReading>,
    var missionResponse: AiResult<MissionText> = AiResult.Ok(MissionText("Lunar Jump", "Grab every coin!"), 120L),
) : SketchAiCompiler {
    override val displayName: String = "Fake"
    var readSketchCalls: Int = 0
    override suspend fun warmUp(): AiStatus = AiStatus.READY_CPU
    override suspend fun readSketch(markedImage: File, candidateIds: List<Int>): AiResult<AiSketchReading> {
        readSketchCalls++
        return sketchResponse
    }
    override suspend fun parseVoice(transcript: String): AiResult<RawVoiceCommand> =
        AiResult.Ok(RawVoiceCommand(emptyList()), 10L)
    override suspend fun writeMission(facts: LevelFacts): AiResult<MissionText> = missionResponse
    override fun close() = Unit
}

class SketchOrchestratorTest {
    private val dummyFile = File("dummy_marked.jpg")

    @Test
    fun successMergesLabelsRulesHeroPowerAndMission() = runTest {
        val fake = FakeSketchAiCompiler(
            sketchResponse = AiResult.Ok(
                AiSketchReading(
                    objects = listOf(
                        AiLabel(1, "HERO", 0.9f),
                        AiLabel(2, "SPRING", 0.85f),
                    ),
                    rules = listOf("ICE_FLOOR"),
                    heroPower = "DASH",
                    theme = "NEON_NIGHT",
                ),
                ms = 450L,
            )
        )
        val out = SketchOrchestrator.compileExtras(
            compiler = fake,
            markedImage = dummyFile,
            candidateIds = listOf(1, 2),
            ocrRules = listOf(Rule.MOON_GRAVITY),
            coinCount = 3,
            hazardCount = 1,
            fallbackTheme = Theme.PAPER_DAY,
        )
        assertTrue(out.aiUsed)
        assertEquals(ObjectType.HERO, out.candidateLabels[1]?.type)
        assertEquals(LabelSource.AI, out.candidateLabels[1]?.source)
        assertEquals(ObjectType.SPRING, out.candidateLabels[2]?.type)
        assertEquals(listOf(Rule.MOON_GRAVITY, Rule.ICE_FLOOR), out.mergedRules)
        assertEquals("ocr+ai", out.rulesSource)
        assertEquals(HeroPower.DASH, out.heroPower)
        assertEquals(Theme.NEON_NIGHT, out.aiTheme)
        assertEquals("Lunar Jump", out.mission.title)
    }

    @Test
    fun timeoutInvalidAndBusyFallBackCleanlyToRules() = runTest {
        val cases = listOf(
            AiFailure.TIMEOUT to "timed out",
            AiFailure.INVALID_OUTPUT to "invalid",
            AiFailure.BUSY to "busy",
        )
        for ((failure, expectedWord) in cases) {
            val fake = FakeSketchAiCompiler(sketchResponse = AiResult.Fail(failure))
            val out = SketchOrchestrator.compileExtras(
                compiler = fake,
                markedImage = dummyFile,
                candidateIds = listOf(1),
                ocrRules = listOf(Rule.MOON_GRAVITY),
                coinCount = 2,
                hazardCount = 0,
                fallbackTheme = Theme.PAPER_DAY,
            )
            assertFalse(out.aiUsed)
            assertTrue(out.candidateLabels.isEmpty())
            assertEquals(listOf(Rule.MOON_GRAVITY), out.mergedRules)
            assertEquals("ocr", out.rulesSource)
            assertTrue("failure=$failure note=${out.aiStatusNote}", out.aiStatusNote!!.contains(expectedWord, ignoreCase = true))
        }
    }

    @Test
    fun skipsReadSketchWhenNoCandidatesAndOcrFoundRules() = runTest {
        val fake = FakeSketchAiCompiler(sketchResponse = AiResult.Fail(AiFailure.DISABLED))
        val out = SketchOrchestrator.compileExtras(
            compiler = fake,
            markedImage = dummyFile,
            candidateIds = emptyList(),
            ocrRules = listOf(Rule.BOUNCY),
            coinCount = 1,
            hazardCount = 0,
            fallbackTheme = Theme.PAPER_DAY,
        )
        assertEquals(0, fake.readSketchCalls)
        assertFalse(out.aiUsed)
        assertEquals(listOf(Rule.BOUNCY), out.mergedRules)
    }
}
