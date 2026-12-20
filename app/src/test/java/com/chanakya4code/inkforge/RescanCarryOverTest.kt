package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.game.RescanCarryOver
import com.chanakya4code.inkforge.game.RescanResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RescanCarryOverTest {
    @Test
    fun keepsPreviousRulesWhenNewStripEmptyAndCheckboxOn() {
        val carry = RescanCarryOver(
            previousRules = listOf(Rule.MOON_GRAVITY, Rule.ICE_FLOOR),
            themeOverride = Theme.NEON_NIGHT,
            coinsCollected = 4,
            deaths = 2,
            lastGroundedNorm = 0.42f to 0.72f,
            keepPreviousRules = true,
        )
        val resolved = RescanResolver.resolve(carry, newStripRules = emptyList(), defaultTheme = Theme.PAPER_DAY)
        assertEquals(listOf(Rule.MOON_GRAVITY, Rule.ICE_FLOOR), resolved.rules)
        assertEquals(Theme.NEON_NIGHT, resolved.theme)
        assertEquals(4, resolved.initialCoins)
        assertEquals(2, resolved.initialDeaths)
        assertEquals(0.42f to 0.72f, resolved.overrideSpawnNorm)
    }

    @Test
    fun newRulesOverridePreviousAndCheckboxOffDropsPrevious() {
        val carryOff = RescanCarryOver(
            previousRules = listOf(Rule.HEAVY_GRAVITY),
            themeOverride = null,
            coinsCollected = 1,
            deaths = 0,
            lastGroundedNorm = null,
            keepPreviousRules = false,
        )
        assertTrue(RescanResolver.resolve(carryOff, emptyList(), Theme.PAPER_DAY).rules.isEmpty())
        val withNew = RescanResolver.resolve(carryOff, listOf(Rule.BOUNCY), Theme.PAPER_DAY)
        assertEquals(listOf(Rule.BOUNCY), withNew.rules)
        assertEquals(Theme.PAPER_DAY, withNew.theme)
    }
}
