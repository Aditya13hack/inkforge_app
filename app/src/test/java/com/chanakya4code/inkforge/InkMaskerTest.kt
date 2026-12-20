package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.vision.ColorClass
import com.chanakya4code.inkforge.vision.InkMasker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InkMaskerTest {
    private fun rgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun gradientPaperWithSixPxBlackLineHasZeroFalsePositives() {
        val w = 320
        val h = 240
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val bg = 180 + (60 * x) / (w - 1)
                pixels[y * w + x] = rgb(bg, bg, bg)
            }
        }
        // Draw 6 px horizontal black line well below strip and inside margins.
        for (y in 150 until 156) {
            for (x in 40 until 260) {
                pixels[y * w + x] = rgb(10, 10, 10)
            }
        }

        val mask = InkMasker.process(pixels, w, h, rulesStripPx = 20, edgeMarginPx = 8, blockPx = 40)
        var falsePositives = 0
        var detectedLine = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                val isInk = mask.inkMask[y * w + x].toInt() != 0
                val inLine = y in 150..155 && x in 40..259
                val nearLine = y in 149..156 && x in 39..260
                if (inLine && isInk) detectedLine++
                if (!nearLine && isInk) falsePositives++
            }
        }
        assertEquals(0, falsePositives)
        assertEquals(6 * 220, detectedLine)
    }

    @Test
    fun classifiesRedGreenBlueYellowAndBlackCorrectly() {
        assertEquals(ColorClass.RED, InkMasker.classifyHue(220, 30, 30))
        assertEquals(ColorClass.GREEN, InkMasker.classifyHue(30, 180, 70))
        assertEquals(ColorClass.BLUE, InkMasker.classifyHue(25, 110, 220))
        assertEquals(ColorClass.YELLOW, InkMasker.classifyHue(240, 210, 20))
        assertEquals(ColorClass.NONE, InkMasker.classifyHue(20, 20, 20))
    }

    @Test
    fun clearsRulesStripAndEdgesAndCountsStripInk() {
        val w = 200
        val h = 160
        val pixels = IntArray(w * h) { rgb(245, 245, 245) }
        // Ink inside top RULES strip.
        for (y in 10 until 30) {
            for (x in 50 until 90) pixels[y * w + x] = rgb(10, 10, 10)
        }
        // Ink along left edge margin.
        for (y in 90 until 120) {
            for (x in 0 until Config.EDGE_MARGIN_PX) pixels[y * w + x] = rgb(10, 10, 10)
        }

        val mask = InkMasker.process(pixels, w, h, rulesStripPx = 50, edgeMarginPx = Config.EDGE_MARGIN_PX, blockPx = 40)
        assertEquals(0, mask.inkPixelCount)
        assertTrue(mask.stripInkCount > 100)
    }
}
