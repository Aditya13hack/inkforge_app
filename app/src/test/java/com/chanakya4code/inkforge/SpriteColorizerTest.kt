package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.vision.SpriteCutter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SpriteColorizerTest {
    @Test
    fun fillsClosedInteriorWhileLeavingBorderAndExteriorUntouched() {
        val w = 7
        val h = 7
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val argb = IntArray(w * h) { white }
        val ink = ByteArray(w * h)

        // Draw a closed 5x5 square outline at x,y in 1..5 (interior is 2..4).
        for (y in 1..5) {
            for (x in 1..5) {
                val onBorder = x == 1 || x == 5 || y == 1 || y == 5
                if (onBorder) {
                    val idx = y * w + x
                    ink[idx] = 1
                    argb[idx] = black
                }
            }
        }

        val out = SpriteCutter.colorizeEnclosedRegions(argb, ink, w, h)

        // Exterior corners stay white.
        assertEquals(white, out[0])
        assertEquals(white, out[w - 1])
        assertEquals(white, out[(h - 1) * w])
        assertEquals(white, out[h * w - 1])

        // Border stays black.
        for (x in 1..5) {
            assertEquals(black, out[1 * w + x])
            assertEquals(black, out[5 * w + x])
        }
        for (y in 1..5) {
            assertEquals(black, out[y * w + 1])
            assertEquals(black, out[y * w + 5])
        }

        // Enclosed interior is filled with a deterministic non-white palette color.
        val centerFill = out[3 * w + 3]
        assertNotEquals(white, centerFill)
        assertNotEquals(black, centerFill)
        for (y in 2..4) {
            for (x in 2..4) {
                assertEquals(centerFill, out[y * w + x])
            }
        }
    }
}
