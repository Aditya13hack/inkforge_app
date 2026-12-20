package com.chanakya4code.inkforge.vision

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.game.Point2D
import kotlin.math.ceil
import kotlin.math.floor

/** Result of deterministic spawn search (Part G11). */
sealed interface SpawnSearchResult {
    data class Found(val normX: Float, val normY: Float) : SpawnSearchResult
    data object NoGround : SpawnSearchResult
    data object Blocked : SpawnSearchResult
}

/**
 * Finds a free hero spawn point above the first wall encountered across x = 10%..50% (Part G11).
 */
object SpawnFinder {
    private val sampleXFractions = listOf(0.10f, 0.15f, 0.20f, 0.25f, 0.30f, 0.35f, 0.40f, 0.45f, 0.50f)
    private const val NUDGE_STEP_M = 0.25f
    private const val MAX_NUDGE_M = 2.0f

    fun find(
        wallGrid: WallGridResult,
        canvasW: Int = Config.CANVAS_W,
        canvasH: Int = Config.CANVAS_H,
        heroScale: Float = 1f,
    ): SpawnSearchResult {
        val radiusM = Config.HERO_RADIUS_M * heroScale
        val startRow = (Config.RULES_STRIP_PX / wallGrid.cellPx).coerceIn(0, wallGrid.gridH - 1)
        val radiusPx = radiusM * Config.PX_PER_M
        var sawGround = false

        for (xFrac in sampleXFractions) {
            val px = (xFrac * canvasW).toInt().coerceIn(0, canvasW - 1)
            val gx = (px / wallGrid.cellPx).coerceIn(0, wallGrid.gridW - 1)
            var wallRow = -1
            for (gy in startRow until wallGrid.gridH) {
                if (wallGrid.dilatedCells[gy * wallGrid.gridW + gx].toInt() != 0) {
                    wallRow = gy
                    break
                }
            }
            if (wallRow < 0) continue
            sawGround = true

            val wallTopPx = wallRow * wallGrid.cellPx.toFloat()
            val baseSpawnPy = wallTopPx - (radiusM + 0.2f) * Config.PX_PER_M
            var nudgeM = 0f
            while (nudgeM <= MAX_NUDGE_M + 1e-4f) {
                val py = baseSpawnPy - nudgeM * Config.PX_PER_M
                if (py - radiusPx >= Config.RULES_STRIP_PX && !overlapsWall(wallGrid, px.toFloat(), py, radiusPx)) {
                    val norm = Point2D(px.toFloat() / canvasW, py / canvasH)
                    return SpawnSearchResult.Found(norm.x, norm.y)
                }
                nudgeM += NUDGE_STEP_M
            }
        }

        return if (sawGround) SpawnSearchResult.Blocked else SpawnSearchResult.NoGround
    }

    /** Returns true if a circle in canvas pixels overlaps any occupied dilated wall cell. */
    fun overlapsWall(
        wallGrid: WallGridResult,
        cxPx: Float,
        cyPx: Float,
        radiusPx: Float,
    ): Boolean {
        val cell = wallGrid.cellPx.toFloat()
        val gx0 = floor((cxPx - radiusPx) / cell).toInt().coerceIn(0, wallGrid.gridW - 1)
        val gx1 = ceil((cxPx + radiusPx) / cell).toInt().coerceIn(0, wallGrid.gridW - 1)
        val gy0 = floor((cyPx - radiusPx) / cell).toInt().coerceIn(0, wallGrid.gridH - 1)
        val gy1 = ceil((cyPx + radiusPx) / cell).toInt().coerceIn(0, wallGrid.gridH - 1)
        val rSq = radiusPx * radiusPx

        for (gy in gy0..gy1) {
            val top = gy * cell
            val bottom = top + cell
            val nearY = cyPx.coerceIn(top, bottom)
            val dy = cyPx - nearY
            for (gx in gx0..gx1) {
                if (wallGrid.dilatedCells[gy * wallGrid.gridW + gx].toInt() == 0) continue
                val left = gx * cell
                val right = left + cell
                val nearX = cxPx.coerceIn(left, right)
                val dx = cxPx - nearX
                if (dx * dx + dy * dy <= rSq) return true
            }
        }
        return false
    }

    /** Returns true if a canvas-pixel axis-aligned rectangle overlaps any occupied dilated wall cell. */
    fun rectOverlapsWall(
        wallGrid: WallGridResult,
        leftPx: Float,
        topPx: Float,
        rightPx: Float,
        bottomPx: Float,
    ): Boolean {
        val cell = wallGrid.cellPx.toFloat()
        val gx0 = floor(leftPx / cell).toInt().coerceIn(0, wallGrid.gridW - 1)
        val gx1 = floor((rightPx - 1f).coerceAtLeast(leftPx) / cell).toInt().coerceIn(0, wallGrid.gridW - 1)
        val gy0 = floor(topPx / cell).toInt().coerceIn(0, wallGrid.gridH - 1)
        val gy1 = floor((bottomPx - 1f).coerceAtLeast(topPx) / cell).toInt().coerceIn(0, wallGrid.gridH - 1)
        for (gy in gy0..gy1) {
            for (gx in gx0..gx1) {
                if (wallGrid.dilatedCells[gy * wallGrid.gridW + gx].toInt() != 0) return true
            }
        }
        return false
    }
}
