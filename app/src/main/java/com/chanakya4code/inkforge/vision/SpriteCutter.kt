package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Crops HERO / ENEMY doodles into transparent sprites using a 1 px dilated blob mask
 * and deterministically fills enclosed interior pockets with a bright palette (Part G12 / P2).
 */
object SpriteCutter {
    private const val CROP_PAD_PX = 4
    private const val MAX_SPRITE_SIDE_PX = 128
    private val fillPaletteArgb = intArrayOf(
        0xFFFF7043.toInt(),
        0xFF29B6F6.toInt(),
        0xFFFFCA28.toInt(),
        0xFF66BB6A.toInt(),
    )

    /**
     * Pure-Kotlin deterministic flood-fill colouriser (zero AI):
     * marks non-ink pixels reachable from the border as "outside", then fills each enclosed
     * non-ink region with colours cycling through [fillPaletteArgb].
     */
    fun colorizeEnclosedRegions(
        argb: IntArray,
        inkMask: ByteArray,
        w: Int,
        h: Int,
    ): IntArray {
        val total = w * h
        val out = argb.copyOf()
        val visited = BooleanArray(total)
        val queue = IntArray(total)

        // 1. Flood-fill from borders through non-ink to mark exterior.
        var head = 0
        var tail = 0
        fun enqueueIfOutside(x: Int, y: Int) {
            val idx = y * w + x
            if (!visited[idx] && inkMask[idx].toInt() == 0) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }
        for (x in 0 until w) {
            enqueueIfOutside(x, 0)
            enqueueIfOutside(x, h - 1)
        }
        for (y in 0 until h) {
            enqueueIfOutside(0, y)
            enqueueIfOutside(w - 1, y)
        }
        while (head < tail) {
            val idx = queue[head++]
            val x = idx % w
            val y = idx / w
            if (x > 0) enqueueIfOutside(x - 1, y)
            if (x + 1 < w) enqueueIfOutside(x + 1, y)
            if (y > 0) enqueueIfOutside(x, y - 1)
            if (y + 1 < h) enqueueIfOutside(x, y + 1)
        }

        // 2. Remaining unvisited non-ink pockets are enclosed interiors -> fill deterministically.
        var colorIdx = 0
        for (start in 0 until total) {
            if (visited[start] || inkMask[start].toInt() != 0) continue
            val fill = fillPaletteArgb[colorIdx % fillPaletteArgb.size]
            colorIdx++
            head = 0
            tail = 0
            visited[start] = true
            queue[tail++] = start
            while (head < tail) {
                val idx = queue[head++]
                out[idx] = fill
                val x = idx % w
                val y = idx / w
                val neighbors = intArrayOf(
                    if (x > 0) idx - 1 else -1,
                    if (x + 1 < w) idx + 1 else -1,
                    if (y > 0) idx - w else -1,
                    if (y + 1 < h) idx + w else -1,
                )
                for (n in neighbors) {
                    if (n >= 0 && !visited[n] && inkMask[n].toInt() == 0) {
                        visited[n] = true
                        queue[tail++] = n
                    }
                }
            }
        }
        return out
    }

    fun cutSprite(
        warped: Bitmap,
        labels: IntArray,
        blob: BlobStats,
    ): Bitmap? {
        if (blob.area <= 0) return null
        val w = warped.width
        val h = warped.height
        val x0 = max(0, blob.minX - CROP_PAD_PX)
        val y0 = max(0, blob.minY - CROP_PAD_PX)
        val x1 = min(w - 1, blob.maxX + CROP_PAD_PX)
        val y1 = min(h - 1, blob.maxY + CROP_PAD_PX)
        val cropW = x1 - x0 + 1
        val cropH = y1 - y0 + 1
        if (cropW <= 0 || cropH <= 0) return null

        val srcPixels = IntArray(cropW * cropH)
        warped.getPixels(srcPixels, 0, cropW, x0, y0, cropW, cropH)

        val localInk = ByteArray(cropW * cropH)
        val dilatedMask = BooleanArray(cropW * cropH)
        for (cy in 0 until cropH) {
            val wy = y0 + cy
            for (cx in 0 until cropW) {
                val wx = x0 + cx
                val idx = cy * cropW + cx
                if (labels[wy * w + wx] == blob.id) {
                    localInk[idx] = 1
                }
                var belongs = false
                outer@ for (dy in -1..1) {
                    val ny = wy + dy
                    if (ny !in 0 until h) continue
                    for (dx in -1..1) {
                        val nx = wx + dx
                        if (nx !in 0 until w) continue
                        if (labels[ny * w + nx] == blob.id) {
                            belongs = true
                            break@outer
                        }
                    }
                }
                dilatedMask[idx] = belongs
            }
        }

        val colorized = colorizeEnclosedRegions(srcPixels, localInk, cropW, cropH)
        val outPixels = IntArray(cropW * cropH) { i ->
            if (dilatedMask[i] || colorized[i] != srcPixels[i]) {
                val c = colorized[i]
                Color.argb(255, Color.red(c), Color.green(c), Color.blue(c))
            } else {
                0
            }
        }

        val raw = Bitmap.createBitmap(outPixels, cropW, cropH, Bitmap.Config.ARGB_8888)
        val longSide = max(cropW, cropH)
        if (longSide <= MAX_SPRITE_SIDE_PX) return raw
        val scale = MAX_SPRITE_SIDE_PX.toFloat() / longSide
        val tw = (cropW * scale).roundToInt().coerceAtLeast(1)
        val th = (cropH * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, tw, th, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }
}
