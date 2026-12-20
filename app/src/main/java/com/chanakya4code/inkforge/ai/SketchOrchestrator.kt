package com.chanakya4code.inkforge.ai

import com.chanakya4code.inkforge.core.AiResult
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.LevelFacts
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.vision.CandidateLabel
import com.chanakya4code.inkforge.vision.RuleKeywordMapper
import java.io.File

/** Combined deterministic + AI reading outcome used to populate the Review screen (Part H6). */
data class SketchCompilationExtras(
    val candidateLabels: Map<Int, CandidateLabel>,
    val mergedRules: List<Rule>,
    val rulesSource: String,
    val heroPower: HeroPower,
    val aiTheme: Theme?,
    val mission: MissionText,
    val aiUsed: Boolean,
    val aiMs: Long?,
    val aiStatusNote: String?,
)

/**
 * Pure suspend orchestrator combining OCR rules, AI sketch reading, and mission text
 * with full fallback guarantees (Part H6). Unit-tested with `FakeSketchAiCompiler`.
 */
object SketchOrchestrator {
    suspend fun compileExtras(
        compiler: SketchAiCompiler,
        markedImage: File?,
        candidateIds: List<Int>,
        ocrRules: List<Rule>,
        coinCount: Int,
        hazardCount: Int,
        fallbackTheme: Theme,
    ): SketchCompilationExtras {
        // Part H6: skip readSketch if there are no candidates and OCR already found rules.
        val skipSketch = markedImage == null || (candidateIds.isEmpty() && ocrRules.isNotEmpty())
        val sketchRes = if (skipSketch) {
            null
        } else {
            compiler.readSketch(markedImage, candidateIds)
        }

        var candidateLabels = emptyMap<Int, CandidateLabel>()
        var aiRules = emptyList<Rule>()
        var heroPower = HeroPower.NONE
        var aiTheme: Theme? = null
        var aiUsed = false
        var aiMs: Long? = null
        var aiNote: String? = null

        when (sketchRes) {
            null -> {
                aiNote = if (ocrRules.isNotEmpty()) "No doodles to label — OCR rules kept" else null
            }
            is AiResult.Ok -> {
                val validated = AiJsonParser.validateSketch(sketchRes.value, candidateIds)
                candidateLabels = validated.labels.mapValues { (_, pair) ->
                    CandidateLabel(pair.first, pair.second, LabelSource.AI)
                }
                aiRules = validated.rules
                heroPower = validated.heroPower
                aiTheme = validated.theme
                aiUsed = true
                aiMs = sketchRes.ms
            }
            is AiResult.Fail -> {
                aiNote = when (sketchRes.reason) {
                    com.chanakya4code.inkforge.core.AiFailure.TIMEOUT -> "AI timed out — rules only"
                    com.chanakya4code.inkforge.core.AiFailure.INVALID_OUTPUT -> "AI output invalid — rules only"
                    com.chanakya4code.inkforge.core.AiFailure.BUSY -> "AI busy — rules only"
                    else -> "AI: unavailable — using rules"
                }
            }
        }

        val combinedRules = RuleKeywordMapper.resolveConflicts(ocrRules + aiRules).rules
        val rulesSource = when {
            ocrRules.isNotEmpty() && aiRules.isNotEmpty() -> "ocr+ai"
            aiRules.isNotEmpty() -> "ai"
            ocrRules.isNotEmpty() -> "ocr"
            else -> "none"
        }

        val enemyCount = candidateLabels.values.count { it.type == com.chanakya4code.inkforge.domain.ObjectType.ENEMY }
        val facts = LevelFacts(
            theme = aiTheme ?: fallbackTheme,
            rules = combinedRules,
            coins = coinCount,
            enemies = enemyCount,
            hazards = hazardCount,
            heroPower = heroPower,
        )
        val (mission, missionUsedAi) = if (aiUsed) {
            MissionComposer.compose(compiler, facts)
        } else {
            MissionComposer.template(facts) to false
        }

        return SketchCompilationExtras(
            candidateLabels = candidateLabels,
            mergedRules = combinedRules,
            rulesSource = rulesSource,
            heroPower = heroPower,
            aiTheme = aiTheme,
            mission = mission,
            aiUsed = aiUsed || missionUsedAi,
            aiMs = aiMs,
            aiStatusNote = aiNote,
        )
    }
}
