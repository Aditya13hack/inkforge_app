package com.chanakya4code.inkforge.game

import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.NRect
import kotlin.math.min

/** Axis-aligned rectangle in JBox2D world meters (y UP, centre + size). */
data class WorldRect(
    val cx: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
)

/** 2D point in any coordinate space. */
data class Point2D(
    val x: Float,
    val y: Float,
)

/** Computed 16:9 letterboxed screen viewport mapping world meters to canvas pixels. */
data class ScreenViewport(
    val screenW: Float,
    val screenH: Float,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

/**
 * Pure coordinate conversions between Canvas Pixels (CS), Normalized (N),
 * JBox2D World Meters (WS), and Screen Pixels (Part E3).
 */
object CoordinateMapper {
    fun csToN(px: Float, py: Float): Point2D =
        Point2D(px / Config.CANVAS_W, py / Config.CANVAS_H)

    fun nToCs(u: Float, v: Float): Point2D =
        Point2D(u * Config.CANVAS_W, v * Config.CANVAS_H)

    fun nToWorld(u: Float, v: Float): Point2D =
        Point2D(u * Config.WORLD_W_M, (1f - v) * Config.WORLD_H_M)

    fun worldToN(x: Float, y: Float): Point2D =
        Point2D(x / Config.WORLD_W_M, 1f - (y / Config.WORLD_H_M))

    fun nToWorldRect(rect: NRect): WorldRect = WorldRect(
        cx = rect.cx * Config.WORLD_W_M,
        cy = (1f - rect.cy) * Config.WORLD_H_M,
        w = rect.w * Config.WORLD_W_M,
        h = rect.h * Config.WORLD_H_M,
    )

    fun worldToNRect(rect: WorldRect): NRect = NRect(
        cx = rect.cx / Config.WORLD_W_M,
        cy = 1f - (rect.cy / Config.WORLD_H_M),
        w = rect.w / Config.WORLD_W_M,
        h = rect.h / Config.WORLD_H_M,
    )

    fun computeViewport(screenW: Float, screenH: Float): ScreenViewport {
        val scale = min(screenW / Config.WORLD_W_M, screenH / Config.WORLD_H_M)
        val drawW = Config.WORLD_W_M * scale
        val drawH = Config.WORLD_H_M * scale
        return ScreenViewport(
            screenW = screenW,
            screenH = screenH,
            scale = scale,
            offsetX = (screenW - drawW) * 0.5f,
            offsetY = (screenH - drawH) * 0.5f,
        )
    }

    fun worldToScreen(x: Float, y: Float, vp: ScreenViewport): Point2D = Point2D(
        x = vp.offsetX + x * vp.scale,
        y = vp.offsetY + (Config.WORLD_H_M - y) * vp.scale,
    )

    fun screenToWorld(sx: Float, sy: Float, vp: ScreenViewport): Point2D = Point2D(
        x = (sx - vp.offsetX) / vp.scale,
        y = Config.WORLD_H_M - (sy - vp.offsetY) / vp.scale,
    )
}
