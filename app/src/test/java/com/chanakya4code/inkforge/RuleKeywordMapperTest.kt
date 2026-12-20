package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.vision.RuleKeywordMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleKeywordMapperTest {
    @Test
    fun mapsEveryKeywordInPartD4Table() {
        val cases = listOf(
            "MOON" to Rule.MOON_GRAVITY,
            "space" to Rule.MOON_GRAVITY,
            "low-grav" to Rule.MOON_GRAVITY,
            "HEAVY" to Rule.HEAVY_GRAVITY,
            "jupiter" to Rule.HEAVY_GRAVITY,
            "ICE" to Rule.ICE_FLOOR,
            "slip!" to Rule.ICE_FLOOR,
            "sticky" to Rule.STICKY_FLOOR,
            "mud" to Rule.STICKY_FLOOR,
            "GLUE" to Rule.STICKY_FLOOR,
            "bounce" to Rule.BOUNCY,
            "BOUNCY" to Rule.BOUNCY,
            "rubber" to Rule.BOUNCY,
            "2X" to Rule.DOUBLE_SPEED,
            "fast" to Rule.DOUBLE_SPEED,
            "TURBO" to Rule.DOUBLE_SPEED,
            "speed" to Rule.DOUBLE_SPEED,
            "TINY" to Rule.TINY_HERO,
            "mini" to Rule.TINY_HERO,
            "small" to Rule.TINY_HERO,
            "GIANT" to Rule.GIANT_HERO,
            "big" to Rule.GIANT_HERO,
            "huge" to Rule.GIANT_HERO,
        )
        for ((input, expected) in cases) {
            val res = RuleKeywordMapper.map(input)
            assertEquals("input=$input", listOf(expected), res.rules)
            assertTrue(res.conflictPairs.isEmpty())
        }
    }

    @Test
    fun resolvesConflictsLeftToRightAndIgnoresNoise() {
        val moonWins = RuleKeywordMapper.map("MOON HEAVY")
        assertEquals(listOf(Rule.MOON_GRAVITY), moonWins.rules)
        assertEquals(listOf(Rule.MOON_GRAVITY to Rule.HEAVY_GRAVITY), moonWins.conflictPairs)

        val stickyWins = RuleKeywordMapper.map("MUD ICE")
        assertEquals(listOf(Rule.STICKY_FLOOR), stickyWins.rules)
        assertEquals(listOf(Rule.STICKY_FLOOR to Rule.ICE_FLOOR), stickyWins.conflictPairs)

        val giantWins = RuleKeywordMapper.map("BIG ... tiny")
        assertEquals(listOf(Rule.GIANT_HERO), giantWins.rules)
        assertEquals(listOf(Rule.GIANT_HERO to Rule.TINY_HERO), giantWins.conflictPairs)

        val noise = RuleKeywordMapper.map("@@@ --- hello world ???")
        assertTrue(noise.rules.isEmpty())
        assertTrue(noise.conflictPairs.isEmpty())
    }
}
