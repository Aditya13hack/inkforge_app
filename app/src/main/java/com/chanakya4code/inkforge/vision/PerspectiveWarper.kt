package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.chanakya4code.inkforge.core.Config
import kotlin.math.abs

/**
 * Computes the 16:9 guide quad and warps any quad into a 1280x720 sheet via Matrix.setPolyToPoly (Part G2).
 * Corner ordering is always TL, TR, BR, BL (8 floats).
 */
object PerspectiveWarper {
    /** Computes the centred 16:9 guide quad covering ~88% of image height (Part G1). */
    fun guideQuad(imageW: Int, imageH: Int): FloatArray {
        val w = imageW.toFloat()
        val h = imageH.toFloat()
        var guideH = Config.GUIDE_HEIGHT_FRACTION * h
        var guideW = guideH * 16f / 9f
        if (guideW > w * 0.96f) {
            guideW = w * 0.96f
            guideH = guideW * 9f / 16f
        }
        val left = (w - guideW) * 0.5f
        val top = (h - guideH) * 0.5f
        val right = left + guideW
        val bottom = top + guideH
        return floatArrayOf(
            left, top,
            right, top,
            right, bottom,
            left, bottom,
        )
    }

    /** Returns signed shoelace area fraction of a 4-corner quad relative to image area. */
    fun quadAreaFraction(quad: FloatArray, imageW: Int, imageH: Int): Float {
        if (quad.size != 8 || imageW <= 0 || imageH <= 0) return 0f
        var sum = 0f
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val xi = quad[i * 2]
            val yi = quad[i * 2 + 1]
            val xj = quad[j * 2]
            val yj = quad[j * 2 + 1]
            sum += (xi * yj - xj * yi)
        }
        val area = abs(sum) * 0.5f
        return area / (imageW.toFloat() * imageH.toFloat())
    }

    /** Warps [source] using [srcQuad] (TL, TR, BR, BL) into a 1280x720 ARGB_8888 Bitmap. */
    fun warp(source: Bitmap, srcQuad: FloatArray): Bitmap {
        val safeQuad = if (quadAreaFraction(srcQuad, source.width, source.height) >= Config.QUAD_MIN_AREA_FRACTION) {
            srcQuad
        } else {
            guideQuad(source.width, source.height)
        }
        val dst = floatArrayOf(
            0f, 0f,
            Config.CANVAS_W.toFloat(), 0f,
            Config.CANVAS_W.toFloat(), Config.CANVAS_H.toFloat(),
            0f, Config.CANVAS_H.toFloat(),
        )
        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(safeQuad, 0, dst, 0, 4)
        val out = Bitmap.createBitmap(Config.CANVAS_W, Config.CANVAS_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        if (ok) {
            canvas.drawBitmap(source, matrix, paint)
        } else {
            val scaled = Bitmap.createScaledBitmap(source, Config.CANVAS_W, Config.CANVAS_H, true)
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            if (scaled !== source) scaled.recycle()
        }
        return out
    }
}
