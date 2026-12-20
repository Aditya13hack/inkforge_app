package com.chanakya4code.inkforge

import com.chanakya4code.inkforge.vision.ConnectedComponents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectedComponentsTest {
    @Test
    fun separatesTwoBoxesDropsSpecksAndCompactsIds() {
        val w = 100
        val h = 100
        val mask = ByteArray(w * h)
        val color = ByteArray(w * h)

        // Box 1: 10x10 = 100 px
        for (y in 10 until 20) for (x in 10 until 20) mask[y * w + x] = 1
        // Speck: 4x4 = 16 px (< 30, must be dropped)
        for (y in 40 until 44) for (x in 40 until 44) mask[y * w + x] = 1
        // Box 2: 10x10 = 100 px
        for (y in 60 until 70) for (x in 60 until 70) mask[y * w + x] = 1

        val result = ConnectedComponents.label(mask, color, w, h, minAreaPx = 30)
        assertEquals(2, result.blobs.size)
        assertEquals(listOf(1, 2), result.blobs.map { it.id })
        assertEquals(0, result.labels[41 * w + 41])
        assertTrue(result.labels[12 * w + 12] in 1..2)
        assertTrue(result.labels[62 * w + 62] in 1..2)
    }

    @Test
    fun eightConnectivityMergesDiagonalTouchingPixels() {
        val w = 60
        val h = 60
        val mask = ByteArray(w * h)
        val color = ByteArray(w * h)
        // Top-left 6x6 block ending at (15,15) and bottom-right 6x6 starting at (16,16) touch diagonally!
        for (y in 10..15) for (x in 10..15) mask[y * w + x] = 1
        for (y in 16..21) for (x in 16..21) mask[y * w + x] = 1

        val result = ConnectedComponents.label(mask, color, w, h, minAreaPx = 30)
        assertEquals(1, result.blobs.size)
        assertEquals(72, result.blobs[0].area)
    }
}
