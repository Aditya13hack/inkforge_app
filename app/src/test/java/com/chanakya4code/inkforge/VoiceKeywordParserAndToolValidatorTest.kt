package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.ai.AiJsonParser
import com.chanakya4code.inkforge.ai.VoiceKeywordParser
import com.chanakya4code.inkforge.domain.RawToolCall
import com.chanakya4code.inkforge.domain.RawVoiceCommand
import com.chanakya4code.inkforge.domain.Surface
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.EnemySpeed
import com.chanakya4code.inkforge.game.GameCommand
import com.chanakya4code.inkforge.game.GravityPreset
import com.chanakya4code.inkforge.game.HeroSize
import com.chanakya4code.inkforge.game.SpeedPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceKeywordParserAndToolValidatorTest {
    @Test
    fun validatorDropsUnknownToolsInvalidEnumsClampsCountAndCapsAtThree() {
        val raw = RawVoiceCommand(
            calls = listOf(
                RawToolCall(tool = "nuke_level"),
                RawToolCall(tool = "set_gravity", preset = "MARS"),
                RawToolCall(tool = "spawn_enemies", count = 99, speed = "FAST"),
                RawToolCall(tool = "set_surface", surface = "ICE"),
                RawToolCall(tool = "scale_hero", size = "TINY"),
                RawToolCall(tool = "set_theme", theme = "NEON_NIGHT"), // 4th valid -> dropped
            )
        )
        val cmds = AiJsonParser.validateVoiceCommands(raw)
        assertEquals(3, cmds.size)
        assertEquals(GameCommand.SpawnEnemies(3, EnemySpeed.FAST), cmds[0])
        assertEquals(GameCommand.SetSurface(Surface.ICE), cmds[1])
        assertEquals(GameCommand.ScaleHero(HeroSize.TINY), cmds[2])
    }

    @Test
    fun keywordParserHandlesAllPartI7PhrasesAndResetPrePass() {
        assertEquals(listOf(GameCommand.ResetToBlueprint), VoiceKeywordParser.parseCommands("back to normal"))
        assertEquals(listOf(GameCommand.ResetToBlueprint), VoiceKeywordParser.parseCommands("reset"))
        assertEquals(listOf(GameCommand.SetGravity(GravityPreset.MOON)), VoiceKeywordParser.parseCommands("low gravity please"))
        assertEquals(listOf(GameCommand.SetGravity(GravityPreset.HEAVY)), VoiceKeywordParser.parseCommands("heavy gravity"))
        assertEquals(listOf(GameCommand.SetGravity(GravityPreset.FLIP)), VoiceKeywordParser.parseCommands("flip gravity"))
        assertEquals(
            listOf(GameCommand.SetSurface(Surface.ICE), GameCommand.SetGravity(GravityPreset.FLIP)),
            VoiceKeywordParser.parseCommands("make the floor slippery and flip gravity"),
        )
        assertEquals(listOf(GameCommand.SetSurface(Surface.STICKY)), VoiceKeywordParser.parseCommands("sticky mud"))
        assertEquals(
            listOf(GameCommand.SpawnEnemies(2, EnemySpeed.FAST)),
            VoiceKeywordParser.parseCommands("spawn two fast monsters"),
        )
        assertEquals(
            listOf(GameCommand.SpawnEnemies(3, EnemySpeed.SLOW)),
            VoiceKeywordParser.parseCommands("3 slow zombies"),
        )
        assertEquals(listOf(GameCommand.ScaleHero(HeroSize.TINY)), VoiceKeywordParser.parseCommands("make me tiny"))
        assertEquals(listOf(GameCommand.ScaleHero(HeroSize.GIANT)), VoiceKeywordParser.parseCommands("giant mode"))
        assertEquals(listOf(GameCommand.SetTheme(Theme.NEON_NIGHT)), VoiceKeywordParser.parseCommands("night mode"))
        assertEquals(listOf(GameCommand.SetTheme(Theme.PAPER_DAY)), VoiceKeywordParser.parseCommands("paper day"))
        assertEquals(listOf(GameCommand.SetSpeed(SpeedPreset.DOUBLE)), VoiceKeywordParser.parseCommands("double speed"))
        assertTrue(VoiceKeywordParser.parseCommands("hello there").isEmpty())
    }
}
