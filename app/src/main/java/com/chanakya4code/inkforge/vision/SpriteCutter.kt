package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Crops HERO / ENEMY doodles into transparent sprites using a 1 px dilated blob mask (Part G12).
 */
object SpriteCutter {
    private const val CROP_PAD_PX = 4
    private const val MAX_SPRITE_SIDE_PX = 128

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

        val outPixels = IntArray(cropW * cropH)
        val srcPixels = IntArray(cropW * cropH)
        warped.getPixels(srcPixels, 0, cropW, x0, y0, cropW, cropH)

        for (cy in 0 until cropH) {
            val wy = y0 + cy
            for (cx in 0 until cropW) {
                val wx = x0 + cx
                // 1 px dilated membership check.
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
                val idx = cy * cropW + cx
                outPixels[idx] = if (belongs) {
                    val c = srcPixels[idx]
                    Color.argb(255, Color.red(c), Color.green(c), Color.blue(c))
                } else {
                    0
                }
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
