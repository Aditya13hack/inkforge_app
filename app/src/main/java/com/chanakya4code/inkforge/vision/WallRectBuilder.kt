package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.NRect
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class OpenRect(val c0: Int, val c1: Int, val r0: Int, var r1: Int)

/**
 * Pure-Kotlin occupancy-grid wall rectangle builder with 1-cell dilation and horizontal-run merging (Part G10).
 */
object WallRectBuilder {
    fun build(
        wallMask: ByteArray,
        width: Int = Config.CANVAS_W,
        height: Int = Config.CANVAS_H,
        initialCellPx: Int = Config.WALL_CELL_PX,
        minInkPerCell: Int = Config.WALL_CELL_INK_MIN,
        dilateCells: Int = Config.WALL_DILATE_CELLS,
        maxRects: Int = Config.MAX_WALL_RECTS,
    ): WallGridResult {
        var cellPx = initialCellPx.coerceAtLeast(1)
        var lastResult: WallGridResult? = null

        for (attempt in 0..2) {
            val gridW = ceil(width.toFloat() / cellPx).toInt()
            val gridH = ceil(height.toFloat() / cellPx).toInt()
            val occupied = ByteArray(gridW * gridH)
            val scaledMinInk = if (attempt == 0) {
                minInkPerCell
            } else {
                max(minInkPerCell, (minInkPerCell * (cellPx.toFloat() / initialCellPx)).roundToInt())
            }

            for (gy in 0 until gridH) {
                val y0 = gy * cellPx
                val y1 = min(y0 + cellPx, height)
                for (gx in 0 until gridW) {
                    val x0 = gx * cellPx
                    val x1 = min(x0 + cellPx, width)
                    var ink = 0
                    outer@ for (y in y0 until y1) {
                        val off = y * width
                        for (x in x0 until x1) {
                            if (wallMask[off + x].toInt() != 0) {
                                ink++
                                if (ink >= scaledMinInk) {
                                    occupied[gy * gridW + gx] = 1
                                    break@outer
                                }
                            }
                        }
                    }
                }
            }

            val dilated = if (dilateCells > 0) dilate(occupied, gridW, gridH, dilateCells) else occupied
            val merged = mergeRuns(dilated, gridW, gridH)
            val nRects = merged.map { r ->
                val x0 = (r.c0 * cellPx).coerceIn(0, width).toFloat()
                val x1 = min(r.c1 * cellPx, width).toFloat()
                val y0 = (r.r0 * cellPx).coerceIn(0, height).toFloat()
                val y1 = min(r.r1 * cellPx, height).toFloat()
                NRect(
                    cx = ((x0 + x1) * 0.5f) / width,
                    cy = ((y0 + y1) * 0.5f) / height,
                    w = (x1 - x0) / width,
                    h = (y1 - y0) / height,
                )
            }

            val res = WallGridResult(
                rects = nRects,
                cellPx = cellPx,
                gridW = gridW,
                gridH = gridH,
                dilatedCells = dilated,
                exceededMaxRects = nRects.size > maxRects,
            )
            lastResult = res
            if (!res.exceededMaxRects) return res
            cellPx = max(cellPx + 1, (cellPx * 1.5f).roundToInt())
        }

        return lastResult!!
    }

    private fun dilate(src: ByteArray, gridW: Int, gridH: Int, radius: Int): ByteArray {
        val dst = ByteArray(gridW * gridH)
        for (y in 0 until gridH) {
            val yMin = max(0, y - radius)
            val yMax = min(gridH - 1, y + radius)
            for (x in 0 until gridW) {
                if (src[y * gridW + x].toInt() == 0) continue
                val xMin = max(0, x - radius)
                val xMax = min(gridW - 1, x + radius)
                for (ny in yMin..yMax) {
                    val off = ny * gridW
                    for (nx in xMin..xMax) {
                        dst[off + nx] = 1
                    }
                }
            }
        }
        return dst
    }

    private fun mergeRuns(grid: ByteArray, gridW: Int, gridH: Int): List<OpenRect> {
        val closed = mutableListOf<OpenRect>()
        var open = LinkedHashMap<Long, OpenRect>()

        for (r in 0 until gridH) {
            val nextOpen = LinkedHashMap<Long, OpenRect>()
            val rowOff = r * gridW
            var c = 0
            while (c < gridW) {
                while (c < gridW && grid[rowOff + c].toInt() == 0) c++
                if (c >= gridW) break
                val c0 = c
                while (c < gridW && grid[rowOff + c].toInt() != 0) c++
                val c1 = c
                val key = (c0.toLong() shl 32) or (c1.toLong() and 0xFFFF_FFFFL)
                val existing = open.remove(key)
                if (existing != null) {
                    existing.r1 = r + 1
                    nextOpen[key] = existing
                } else {
                    nextOpen[key] = OpenRect(c0, c1, r, r + 1)
                }
            }
            closed.addAll(open.values)
            open = nextOpen
        }
        closed.addAll(open.values)
        return closed
    }
}
