package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.game.CoordinateMapper
import org.junit.Assert.assertEquals
import org.junit.Test

class CoordinateMapperTest {
    @Test
    fun canvasAndNormalizedRoundTrip() {
        val n = CoordinateMapper.csToN(320f, 180f)
        assertEquals(0.25f, n.x, 1e-5f)
        assertEquals(0.25f, n.y, 1e-5f)
        val cs = CoordinateMapper.nToCs(n.x, n.y)
        assertEquals(320f, cs.x, 1e-4f)
        assertEquals(180f, cs.y, 1e-4f)
    }

    @Test
    fun normalizedAndWorldFlipYAxisAndRoundTrip() {
        val top = CoordinateMapper.nToWorld(0.5f, 0f)
        assertEquals(8f, top.x, 1e-5f)
        assertEquals(9f, top.y, 1e-5f)

        val bottom = CoordinateMapper.nToWorld(0f, 1f)
        assertEquals(0f, bottom.x, 1e-5f)
        assertEquals(0f, bottom.y, 1e-5f)

        val rect = NRect(cx = 0.25f, cy = 0.75f, w = 0.125f, h = 0.25f)
        val wr = CoordinateMapper.nToWorldRect(rect)
        assertEquals(4f, wr.cx, 1e-5f)
        assertEquals(2.25f, wr.cy, 1e-5f)
        assertEquals(2f, wr.w, 1e-5f)
        assertEquals(2.25f, wr.h, 1e-5f)

        val back = CoordinateMapper.worldToNRect(wr)
        assertEquals(rect.cx, back.cx, 1e-5f)
        assertEquals(rect.cy, back.cy, 1e-5f)
        assertEquals(rect.w, back.w, 1e-5f)
        assertEquals(rect.h, back.h, 1e-5f)
    }

    @Test
    fun screenViewportLetterboxesAndRoundTrips() {
        // Ultra-wide 2400x900 -> height-limited scale = 100 px/m, side bars = 400 px each.
        val vp = CoordinateMapper.computeViewport(2400f, 900f)
        assertEquals(100f, vp.scale, 1e-4f)
        assertEquals(400f, vp.offsetX, 1e-4f)
        assertEquals(0f, vp.offsetY, 1e-4f)

        val screen = CoordinateMapper.worldToScreen(8f, 4.5f, vp)
        assertEquals(1200f, screen.x, 1e-4f)
        assertEquals(450f, screen.y, 1e-4f)

        val world = CoordinateMapper.screenToWorld(screen.x, screen.y, vp)
        assertEquals(8f, world.x, 1e-4f)
        assertEquals(4.5f, world.y, 1e-4f)

        val corner = CoordinateMapper.worldToScreen(0f, Config.WORLD_H_M, vp)
        assertEquals(400f, corner.x, 1e-4f)
        assertEquals(0f, corner.y, 1e-4f)
    }
}
