package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.sensors.LightThemeHysteresis
import org.junit.Assert.assertEquals
import org.junit.Test

class LightThemeHysteresisTest {
    @Test
    fun darkLuxMustPersistForHoldDurationBeforeSwitching() {
        val h = LightThemeHysteresis(Theme.PAPER_DAY)
        assertEquals(Theme.PAPER_DAY, h.update(lux = 30f, nowMs = 0L))
        assertEquals(Theme.PAPER_DAY, h.update(lux = 30f, nowMs = 999L))
        assertEquals(Theme.NEON_NIGHT, h.update(lux = 30f, nowMs = 1_000L))
    }

    @Test
    fun brightLuxSwitchesBackAfterHoldDuration() {
        val h = LightThemeHysteresis(Theme.NEON_NIGHT)
        assertEquals(Theme.NEON_NIGHT, h.update(lux = 180f, nowMs = 100L))
        assertEquals(Theme.NEON_NIGHT, h.update(lux = 180f, nowMs = 1_099L))
        assertEquals(Theme.PAPER_DAY, h.update(lux = 180f, nowMs = 1_100L))
    }

    @Test
    fun hysteresisBandHoldsCurrentThemeAndResetsPendingSwitch() {
        val h = LightThemeHysteresis(Theme.PAPER_DAY)
        assertEquals(Theme.PAPER_DAY, h.update(lux = 20f, nowMs = 0L))
        assertEquals(Theme.PAPER_DAY, h.update(lux = 90f, nowMs = 700L))
        assertEquals(Theme.PAPER_DAY, h.update(lux = 20f, nowMs = 1_200L))
        assertEquals(Theme.PAPER_DAY, h.update(lux = 20f, nowMs = 2_199L))
        assertEquals(Theme.NEON_NIGHT, h.update(lux = 20f, nowMs = 2_200L))
    }
}
