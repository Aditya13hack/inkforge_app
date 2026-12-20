package com.chanakya4code.inkforge.ai

import com.chanakya4code.inkforge.core.AiResult
import com.chanakya4code.inkforge.domain.LevelFacts
import com.chanakya4code.inkforge.domain.MissionText
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme

/**
 * Generates level title/intro using the on-device AI with deterministic template fallback (Part F4 / H6).
 */
object MissionComposer {
    fun template(facts: LevelFacts): MissionText {
        val adjective = when {
            facts.rules.contains(Rule.MOON_GRAVITY) -> "Lunar"
            facts.rules.contains(Rule.ICE_FLOOR) -> "Frosty"
            facts.rules.contains(Rule.HEAVY_GRAVITY) -> "Iron"
            facts.theme == Theme.NEON_NIGHT -> "Neon"
            else -> "Ink"
        }
        val noun = when {
            facts.enemies > 0 -> "Gauntlet"
            facts.hazards > 0 -> "Hazard"
            else -> "Sketch"
        }
        val title = "$adjective $noun Run".take(AiJsonParser.MAX_TITLE_CHARS)
        val coinPart = if (facts.coins > 0) "${facts.coins} coins to grab." else "Tilt fast and leap cleanly."
        val intro = "Reach the goal. $coinPart".take(AiJsonParser.MAX_INTRO_CHARS)
        return MissionText(title = title, intro = intro)
    }

    suspend fun compose(compiler: SketchAiCompiler, facts: LevelFacts): Pair<MissionText, Boolean> {
        return when (val res = compiler.writeMission(facts)) {
            is AiResult.Ok -> res.value to true
            is AiResult.Fail -> template(facts) to false
        }
    }
}
