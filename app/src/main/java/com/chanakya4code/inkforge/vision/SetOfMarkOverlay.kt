package com.chanakya4code.inkforge.vision

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.chanakya4code.inkforge.core.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pure integer rectangle layout computed by [SetOfMarkOverlay.computeLayout] for JVM testing. */
data class MarkBoxLayout(
    val id: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val pillLeft: Int,
    val pillTop: Int,
    val pillRight: Int,
    val pillBottom: Int,
)

/**
 * Draws numbered colour-coded boxes over candidate doodles and outlines the RULES strip (Part G14).
 */
object SetOfMarkOverlay {
    private const val BOX_PAD_PX = 4
    private const val PILL_W_PX = 46
    private const val PILL_H_PX = 36

    /** Pure layout geometry clamped strictly inside `[0..canvasW, 0..canvasH]`. */
    fun computeLayout(
        candidates: List<CandidateBox>,
        canvasW: Int = Config.CANVAS_W,
        canvasH: Int = Config.CANVAS_H,
    ): List<MarkBoxLayout> = candidates.map { cand ->
        val left = max(0, cand.minX - BOX_PAD_PX)
        val top = max(0, cand.minY - BOX_PAD_PX)
        val right = min(canvasW - 1, cand.maxX + BOX_PAD_PX)
        val bottom = min(canvasH - 1, cand.maxY + BOX_PAD_PX)

        val pillLeft = left.coerceIn(0, (canvasW - PILL_W_PX).coerceAtLeast(0))
        val preferredTop = if (top - PILL_H_PX >= 0) top - PILL_H_PX else top
        val pillTop = preferredTop.coerceIn(0, (canvasH - PILL_H_PX).coerceAtLeast(0))
        MarkBoxLayout(
            id = cand.id,
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            pillLeft = pillLeft,
            pillTop = pillTop,
            pillRight = min(canvasW, pillLeft + PILL_W_PX),
            pillBottom = min(canvasH, pillTop + PILL_H_PX),
        )
    }

    /** Renders the marked JPEG scaled so the long side equals [Config.AI_IMAGE_LONG_SIDE] (768 px). */
    fun writeMarkedJpeg(
        warped: Bitmap,
        candidates: List<CandidateBox>,
        outputFile: File,
    ): File {
        val copy = warped.copy(Bitmap.Config.ARGB_8888, true)
        try {
            val canvas = Canvas(copy)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            // Outline the RULES strip.
            strokePaint.color = Color.rgb(33, 150, 243)
            canvas.drawRect(2f, 2f, copy.width - 2f, Config.RULES_STRIP_PX.toFloat(), strokePaint)
            fillPaint.color = Color.rgb(33, 150, 243)
            canvas.drawRoundRect(RectF(8f, 6f, 126f, 40f), 8f, 8f, fillPaint)
            canvas.drawText("RULES", 67f, 32f, textPaint)

            // Draw numbered candidate boxes.
            val boxColors = intArrayOf(
                Color.rgb(229, 57, 53),
                Color.rgb(30, 136, 229),
                Color.rgb(67, 160, 71),
                Color.rgb(251, 140, 0),
                Color.rgb(142, 36, 170),
                Color.rgb(0, 137, 123),
            )
            val layouts = computeLayout(candidates, copy.width, copy.height)
            layouts.forEachIndexed { idx, layout ->
                val color = boxColors[idx % boxColors.size]
                strokePaint.color = color
                fillPaint.color = color
                canvas.drawRect(
                    layout.left.toFloat(),
                    layout.top.toFloat(),
                    layout.right.toFloat(),
                    layout.bottom.toFloat(),
                    strokePaint,
                )
                val pill = RectF(
                    layout.pillLeft.toFloat(),
                    layout.pillTop.toFloat(),
                    layout.pillRight.toFloat(),
                    layout.pillBottom.toFloat(),
                )
                canvas.drawRoundRect(pill, 6f, 6f, fillPaint)
                canvas.drawText(
                    layout.id.toString(),
                    pill.centerX(),
                    pill.centerY() + 10f,
                    textPaint,
                )
            }

            val longSide = max(copy.width, copy.height)
            val scale = Config.AI_IMAGE_LONG_SIDE.toFloat() / longSide
            val targetW = (copy.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (copy.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(copy, targetW, targetH, true)
            try {
                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
            } finally {
                if (scaled !== copy) scaled.recycle()
            }
            return outputFile
        } finally {
            copy.recycle()
        }
    }
}
