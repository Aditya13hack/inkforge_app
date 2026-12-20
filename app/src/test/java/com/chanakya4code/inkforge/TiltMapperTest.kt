package com.chanakya4code.inkforge

import android.view.Surface
import com.chanakya4code.inkforge.sensors.TiltMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TiltMapperTest {
    @Test
    fun rotation90And270HaveOppositeSigns() {
        val r90 = TiltMapper.map(ay = 2.0f, displayRotation = Surface.ROTATION_90, baseline = 0f)
        val r270 = TiltMapper.map(ay = 2.0f, displayRotation = Surface.ROTATION_270, baseline = 0f)
        assertTrue(r90 > 0f)
        assertEquals(-r90, r270, 1e-5f)
    }

    @Test
    fun deadzoneAndClampAndInvertAndBaselineWork() {
        assertEquals(0f, TiltMapper.map(ay = 0.1f, displayRotation = Surface.ROTATION_90, baseline = 0f), 1e-5f)
        assertEquals(1f, TiltMapper.map(ay = 9.8f, displayRotation = Surface.ROTATION_90, baseline = 0f), 1e-5f)
        assertEquals(-1f, TiltMapper.map(ay = -9.8f, displayRotation = Surface.ROTATION_90, baseline = 0f), 1e-5f)

        val normal = TiltMapper.map(ay = 2.0f, displayRotation = Surface.ROTATION_90, baseline = 0f)
        val inverted = TiltMapper.map(ay = 2.0f, displayRotation = Surface.ROTATION_90, baseline = 0f, invert = true)
        assertEquals(-normal, inverted, 1e-5f)

        val zeroed = TiltMapper.map(ay = 2.0f, displayRotation = Surface.ROTATION_90, baseline = 2.0f)
        assertEquals(0f, zeroed, 1e-5f)

        assertEquals(0.25f, TiltMapper.lowPass(0f, 1f, 0.25f), 1e-5f)
    }
}
