package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.core.Config
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin pixel masker implementing Parts G3, G4, and G5 without Android dependencies.
 */
object InkMasker {
    /**
     * Converts ARGB pixels into grayscale, block-max paper brightness field, ink mask, and colour class.
     * Clears the top RULES strip (`y < rulesStripPx`) and left/right/bottom margins (`edgeMarginPx`).
     */
    fun process(
        argb: IntArray,
        width: Int,
        height: Int,
        rulesStripPx: Int = Config.RULES_STRIP_PX,
        edgeMarginPx: Int = Config.EDGE_MARGIN_PX,
        blockPx: Int = Config.BLOCKMAX_BLOCK_PX,
    ): MaskResult {
        val total = width * height
        val gray = IntArray(total)
        val colorClassRaw = ByteArray(total)

        for (i in 0 until total) {
            val px = argb[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            gray[i] = (299 * r + 587 * g + 114 * b) / 1000
            colorClassRaw[i] = classifyHue(r, g, b).ordinal.toByte()
        }

        val bg = computeBlockMaxBackground(gray, width, height, blockPx)

        val inkMask = ByteArray(total)
        val colorClass = ByteArray(total)
        var inkCount = 0
        var stripInkCount = 0

        for (y in 0 until height) {
            val rowOff = y * width
            val inStrip = y < rulesStripPx
            val inBottomEdge = y >= height - edgeMarginPx
            for (x in 0 until width) {
                val idx = rowOff + x
                val gVal = gray[idx]
                val bgVal = bg[idx]
                val dark = gVal < Config.INK_RATIO * bgVal

                val px = argb[idx]
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val v = maxC / 255f
                val s = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC
                val colored = s >= Config.COLOR_SAT_MIN &&
                    v >= Config.COLOR_VAL_MIN &&
                    gVal < Config.INK_COLOR_BG_RATIO * bgVal

                val isInk = dark || colored
                if (inStrip) {
                    if (isInk) stripInkCount++
                    continue
                }
                if (inBottomEdge || x < edgeMarginPx || x >= width - edgeMarginPx) {
                    continue
                }
                if (isInk) {
                    inkMask[idx] = 1
                    inkCount++
                    if (colored) {
                        colorClass[idx] = colorClassRaw[idx]
                    }
                }
            }
        }

        return MaskResult(
            width = width,
            height = height,
            gray = gray,
            bg = bg,
            inkMask = inkMask,
            colorClass = colorClass,
            inkPixelCount = inkCount,
            inkRatio = inkCount.toFloat() / total.coerceAtLeast(1),
            stripInkCount = stripInkCount,
        )
    }

    /** Part G3 hue buckets for RED, YELLOW, GREEN, BLUE. */
    fun classifyHue(r: Int, g: Int, b: Int): ColorClass {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        if (maxC == 0 || delta == 0) return ColorClass.NONE
        val sat = delta.toFloat() / maxC
        val value = maxC / 255f
        if (sat < Config.COLOR_SAT_MIN || value < Config.COLOR_VAL_MIN) return ColorClass.NONE

        val hueRaw = when (maxC) {
            r -> 60f * (((g - b).toFloat() / delta) % 6f)
            g -> 60f * (((b - r).toFloat() / delta) + 2f)
            else -> 60f * (((r - g).toFloat() / delta) + 4f)
        }
        val hue = if (hueRaw < 0f) hueRaw + 360f else hueRaw

        return when {
            hue >= 345f || hue < 15f -> ColorClass.RED
            hue in 40f..70f -> ColorClass.YELLOW
            hue in 85f..170f -> ColorClass.GREEN
            hue in 190f..260f -> ColorClass.BLUE
            else -> ColorClass.NONE
        }
    }

    /**
     * Part G4 block-max paper brightness estimator:
     * blockMax -> one 3x3 box smooth -> bilinear interpolation from block centres -> max(bg, 60).
     */
    fun computeBlockMaxBackground(
        gray: IntArray,
        width: Int,
        height: Int,
        blockPx: Int = Config.BLOCKMAX_BLOCK_PX,
    ): IntArray {
        val gridW = (width + blockPx - 1) / blockPx
        val gridH = (height + blockPx - 1) / blockPx
        val blockMax = IntArray(gridW * gridH)

        for (by in 0 until gridH) {
            val y0 = by * blockPx
            val y1 = min(y0 + blockPx, height)
            for (bx in 0 until gridW) {
                val x0 = bx * blockPx
                val x1 = min(x0 + blockPx, width)
                var localMax = 0
                for (y in y0 until y1) {
                    val off = y * width
                    for (x in x0 until x1) {
                        val v = gray[off + x]
                        if (v > localMax) localMax = v
                    }
                }
                blockMax[by * gridW + bx] = localMax
            }
        }

        // One 3x3 box average over blockMax.
        val smoothed = FloatArray(gridW * gridH)
        for (by in 0 until gridH) {
            for (bx in 0 until gridW) {
                var sum = 0
                var count = 0
                for (dy in -1..1) {
                    val ny = by + dy
                    if (ny !in 0 until gridH) continue
                    for (dx in -1..1) {
                        val nx = bx + dx
                        if (nx !in 0 until gridW) continue
                        sum += blockMax[ny * gridW + nx]
                        count++
                    }
                }
                smoothed[by * gridW + bx] = sum.toFloat() / count.coerceAtLeast(1)
            }
        }

        // Bilinear interpolation using block centres (bx*blockPx + blockPx/2).
        val halfBlock = blockPx * 0.5f
        val bg = IntArray(width * height)
        for (y in 0 until height) {
            val fy = ((y - halfBlock) / blockPx).coerceIn(0f, (gridH - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(y0 + 1, gridH - 1)
            val ty = fy - y0
            val rowOff = y * width
            for (x in 0 until width) {
                val fx = ((x - halfBlock) / blockPx).coerceIn(0f, (gridW - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(x0 + 1, gridW - 1)
                val tx = fx - x0

                val v00 = smoothed[y0 * gridW + x0]
                val v10 = smoothed[y0 * gridW + x1]
                val v01 = smoothed[y1 * gridW + x0]
                val v11 = smoothed[y1 * gridW + x1]

                val top = v00 + (v10 - v00) * tx
                val bottom = v01 + (v11 - v01) * tx
                val interp = (top + (bottom - top) * ty).toInt()
                bg[rowOff + x] = max(interp, Config.BG_MIN_VALUE)
            }
        }
        return bg
    }
}
