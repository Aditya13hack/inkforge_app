package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.chanakya4code.inkforge.core.Config

/**
 * Generates a synthetic 1280x720 paper-sketch Bitmap with RULES strip, colour-coded objects,
 * a ramp, a lava pit, coins, a spring, a goal flag, and a separate stick-figure hero doodle (Part G1).
 */
object DemoSketchFactory {
    fun create(): Bitmap {
        val bmp = Bitmap.createBitmap(Config.CANVAS_W, Config.CANVAS_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(248, 245, 236))

        // Top RULES strip with bold block-capital "MOON" for OCR.
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 20, 20)
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("MOON", Config.CANVAS_W * 0.5f, 60f, textPaint)

        // Dark pen walls: left ground -> ramp -> pit -> right ground.
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 24)
            style = Paint.Style.STROKE
            strokeWidth = 18f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val leftAndRamp = Path().apply {
            moveTo(40f, 590f)
            lineTo(440f, 590f)
            lineTo(710f, 490f)
        }
        canvas.drawPath(leftAndRamp, inkPaint)
        canvas.drawLine(890f, 590f, 1240f, 590f, inkPaint)

        // Separate stick-figure HERO doodle (black, gap above floor so it is Candidate #1).
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 24)
            style = Paint.Style.STROKE
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawCircle(140f, 468f, 18f, heroPaint)
        canvas.drawLine(140f, 486f, 140f, 530f, heroPaint)
        canvas.drawLine(116f, 504f, 164f, 504f, heroPaint)
        canvas.drawLine(140f, 530f, 120f, 560f, heroPaint)
        canvas.drawLine(140f, 530f, 160f, 560f, heroPaint)

        // Blue SPRING pad (gap above ground).
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 118, 210)
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }
        val springPath = Path().apply {
            moveTo(310f, 558f)
            lineTo(375f, 542f)
            lineTo(310f, 526f)
            lineTo(375f, 510f)
        }
        canvas.drawPath(springPath, bluePaint)

        // Red LAVA waves in the pit.
        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(229, 57, 53)
            style = Paint.Style.FILL
        }
        val lavaPath = Path().apply {
            moveTo(735f, 650f)
            lineTo(735f, 608f)
            lineTo(765f, 588f)
            lineTo(800f, 610f)
            lineTo(835f, 588f)
            lineTo(865f, 608f)
            lineTo(865f, 650f)
            close()
        }
        canvas.drawPath(lavaPath, redPaint)

        // Yellow COIN circles.
        val yellowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 200, 0)
            style = Paint.Style.FILL
        }
        val coins = listOf(245f to 470f, 540f to 415f, 800f to 375f, 995f to 495f)
        for ((cx, cy) in coins) {
            canvas.drawCircle(cx, cy, 20f, yellowPaint)
        }

        // Green GOAL flag (gap above right floor).
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(46, 155, 62)
            style = Paint.Style.FILL
        }
        canvas.drawRect(1110f, 445f, 1124f, 560f, greenPaint)
        val flagPath = Path().apply {
            moveTo(1124f, 445f)
            lineTo(1192f, 474f)
            lineTo(1124f, 502f)
            close()
        }
        canvas.drawPath(flagPath, greenPaint)

        return bmp
    }
}
