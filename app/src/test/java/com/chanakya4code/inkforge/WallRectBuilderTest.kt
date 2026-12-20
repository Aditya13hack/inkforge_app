package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.vision.WallRectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallRectBuilderTest {
    @Test
    fun horizontalBarProducesSingleMergedRectangle() {
        val w = 320
        val h = 160
        val mask = ByteArray(w * h)
        for (y in 100 until 108) {
            for (x in 40 until 280) {
                mask[y * w + x] = 1
            }
        }
        val res = WallRectBuilder.build(mask, w, h)
        assertEquals(1, res.rects.size)
        assertFalse(res.exceededMaxRects)
    }

    @Test
    fun diagonalLineProducesRowScaleRectsAndCoversEveryDilatedCell() {
        val w = 240
        val h = 240
        val mask = ByteArray(w * h)
        for (i in 40 until 180) {
            for (d in 0 until 6) {
                mask[(i + d) * w + i] = 1
            }
        }
        val res = WallRectBuilder.build(mask, w, h)
        assertTrue(res.rects.size in 15..80)
        // Bounds strictly inside 0..1.
        for (r in res.rects) {
            assertTrue(r.cx - r.w * 0.5f >= -1e-4f)
            assertTrue(r.cx + r.w * 0.5f <= 1f + 1e-4f)
            assertTrue(r.cy - r.h * 0.5f >= -1e-4f)
            assertTrue(r.cy + r.h * 0.5f <= 1f + 1e-4f)
        }
        // Every occupied dilated cell centre must fall inside at least one merged rect.
        for (gy in 0 until res.gridH) {
            for (gx in 0 until res.gridW) {
                if (res.dilatedCells[gy * res.gridW + gx].toInt() == 0) continue
                val u = (gx + 0.5f) * res.cellPx / w
                val v = (gy + 0.5f) * res.cellPx / h
                val covered = res.rects.any { r ->
                    u >= r.cx - r.w * 0.5f - 1e-4f && u <= r.cx + r.w * 0.5f + 1e-4f &&
                        v >= r.cy - r.h * 0.5f - 1e-4f && v <= r.cy + r.h * 0.5f + 1e-4f
                }
                assertTrue("Uncovered cell ($gx,$gy)", covered)
            }
        }
    }

    @Test
    fun enlargesCellWhenRectLimitExceeded() {
        val w = 320
        val h = 180
        val mask = ByteArray(w * h)
        // Checkerboard of 4x4 ink blocks yields many disconnected rects under tiny maxRects.
        for (gy in 0 until h / 8) {
            for (gx in 0 until w / 8) {
                if ((gx + gy) % 2 == 0) {
                    for (y in gy * 8 until gy * 8 + 4) {
                        for (x in gx * 8 until gx * 8 + 4) {
                            mask[y * w + x] = 1
                        }
                    }
                }
            }
        }
        val res = WallRectBuilder.build(
            mask,
            w,
            h,
            initialCellPx = Config.WALL_CELL_PX,
            dilateCells = 0,
            maxRects = 10,
        )
        assertTrue(res.cellPx > Config.WALL_CELL_PX)
    }
}
