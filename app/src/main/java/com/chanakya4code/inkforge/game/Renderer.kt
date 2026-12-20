package com.chanakya4code.inkforge.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.GamePhase
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.Theme
import java.nio.ByteBuffer
import kotlin.math.sin

private data class Palette(
    val bgTop: Int,
    val bgBottom: Int,
    val ink: Int,
    val lava: Int,
    val spike: Int,
    val coin: Int,
    val goal: Int,
    val spring: Int,
    val enemy: Int,
    val ice: Int,
    val fan: Int,
    val hero: Int,
)

/**
 * Hardware-canvas 2D renderer implementing Part J5 palettes, letterbox 16:9 world, and layers.
 */
class Renderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rectF = RectF()
    private var cachedNightShaderHeight = -1f
    private var nightGradient: Shader? = null
    private var cachedGlowSource: Bitmap? = null
    private var cachedGlowBitmap: Bitmap? = null

    private val dayPalette = Palette(
        bgTop = Color.parseColor("#F6F1E4"),
        bgBottom = Color.parseColor("#F6F1E4"),
        ink = Color.parseColor("#1F1B16"),
        lava = Color.parseColor("#E64A19"),
        spike = Color.parseColor("#6D4C41"),
        coin = Color.parseColor("#FFC107"),
        goal = Color.parseColor("#2E7D32"),
        spring = Color.parseColor("#1E88E5"),
        enemy = Color.parseColor("#8E24AA"),
        ice = Color.parseColor("#4FC3F7"),
        fan = Color.parseColor("#26A69A"),
        hero = Color.parseColor("#283593"),
    )

    private val nightPalette = Palette(
        bgTop = Color.parseColor("#0B1020"),
        bgBottom = Color.parseColor("#1B1038"),
        ink = Color.parseColor("#7CF7FF"),
        lava = Color.parseColor("#FF3D71"),
        spike = Color.parseColor("#C792EA"),
        coin = Color.parseColor("#FFE066"),
        goal = Color.parseColor("#5CFF9D"),
        spring = Color.parseColor("#4DA3FF"),
        enemy = Color.parseColor("#D26BFF"),
        ice = Color.parseColor("#7CE8FF"),
        fan = Color.parseColor("#4DFFDF"),
        hero = Color.parseColor("#FFFFFF"),
    )

    /** Draws one full frame for [engine] onto [canvas]. */
    fun draw(canvas: Canvas, engine: GameEngine) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val vp = CoordinateMapper.computeViewport(w, h)
        val palette = if (engine.theme == Theme.NEON_NIGHT) nightPalette else dayPalette

        drawBackground(canvas, w, h, engine.theme, palette)
        drawParallaxLayers(canvas, vp, engine.tiltInput, engine.theme, palette)
        drawWalls(canvas, engine, vp, palette)
        drawObjects(canvas, engine, vp, palette)
        drawCheckpoints(canvas, engine, vp, palette)
        drawEnemies(canvas, engine, vp, palette)
        if (engine.phase != GamePhase.DYING) {
            drawHero(canvas, engine, vp, palette)
        }
        drawParticles(canvas, engine, vp)
    }

    private fun drawBackground(canvas: Canvas, w: Float, h: Float, theme: Theme, p: Palette) {
        paint.style = Paint.Style.FILL
        if (theme == Theme.NEON_NIGHT) {
            if (nightGradient == null || cachedNightShaderHeight != h) {
                nightGradient = LinearGradient(0f, 0f, 0f, h, p.bgTop, p.bgBottom, Shader.TileMode.CLAMP)
                cachedNightShaderHeight = h
            }
            paint.shader = nightGradient
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        } else {
            paint.shader = null
            paint.color = p.bgTop
            canvas.drawRect(0f, 0f, w, h, paint)
        }
    }

    private fun drawParallaxLayers(canvas: Canvas, vp: ScreenViewport, tilt: Float, theme: Theme, p: Palette) {
        val layer1Offset = tilt * 10f
        val layer2Offset = tilt * 20f
        paint.style = Paint.Style.FILL
        paint.color = if (theme == Theme.NEON_NIGHT) {
            Color.argb(26, 124, 247, 255)
        } else {
            Color.argb(18, 31, 27, 22)
        }
        val step1 = vp.screenW / 6f
        for (i in -1..6) {
            val cx = i * step1 + layer1Offset
            canvas.drawCircle(cx, vp.screenH * 0.28f, vp.screenH * 0.10f, paint)
        }
        paint.color = if (theme == Theme.NEON_NIGHT) {
            Color.argb(22, 210, 107, 255)
        } else {
            Color.argb(14, Color.red(p.goal), Color.green(p.goal), Color.blue(p.goal))
        }
        val step2 = vp.screenW / 4f
        for (i in -1..4) {
            val x = i * step2 + layer2Offset
            canvas.drawRect(x, vp.screenH * 0.72f, x + step2 * 0.45f, vp.screenH, paint)
        }
    }

    private fun drawWalls(canvas: Canvas, engine: GameEngine, vp: ScreenViewport, p: Palette) {
        val mask = engine.wallMaskBitmap
        if (mask != null && !mask.isRecycled) {
            val topLeft = CoordinateMapper.worldToScreen(0f, Config.WORLD_H_M, vp)
            val botRight = CoordinateMapper.worldToScreen(Config.WORLD_W_M, 0f, vp)
            rectF.set(topLeft.x, topLeft.y, botRight.x, botRight.y)

            // Pre-baked NEON_NIGHT glow (downscaled 640x360, 3 box-blur passes radius 6 — zero per-frame blur).
            if (engine.theme == Theme.NEON_NIGHT) {
                val glow = obtainGlowBitmap(mask)
                if (glow != null && !glow.isRecycled) {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb(102, Color.red(p.ink), Color.green(p.ink), Color.blue(p.ink))
                    paint.isFilterBitmap = true
                    canvas.drawBitmap(glow, null, rectF, paint)
                }
            }

            paint.style = Paint.Style.FILL
            paint.color = p.ink
            paint.isFilterBitmap = true
            canvas.drawBitmap(mask, null, rectF, paint)
            return
        }

        paint.style = Paint.Style.FILL
        paint.color = p.ink
        for (nRect in engine.blueprint.wallRects) {
            val wr = CoordinateMapper.nToWorldRect(nRect)
            toScreenRect(wr, vp, rectF)
            canvas.drawRect(rectF, paint)
        }
    }

    private fun obtainGlowBitmap(sourceMask: Bitmap): Bitmap? {
        if (cachedGlowSource === sourceMask && cachedGlowBitmap != null && !cachedGlowBitmap!!.isRecycled) {
            return cachedGlowBitmap
        }
        return runCatching {
            val gw = 640
            val gh = 360
            val small = Bitmap.createScaledBitmap(sourceMask, gw, gh, true)
            val buf = ByteBuffer.allocate(gw * gh)
            small.copyPixelsToBuffer(buf)
            small.recycle()
            val cur = buf.array()
            val tmp = ByteArray(gw * gh)
            // 3 separable box-blur passes with radius 6 (Part J5).
            repeat(3) {
                boxBlurH(cur, tmp, gw, gh, 6)
                boxBlurV(tmp, cur, gw, gh, 6)
            }
            val glow = Bitmap.createBitmap(gw, gh, Bitmap.Config.ALPHA_8)
            glow.copyPixelsFromBuffer(ByteBuffer.wrap(cur))
            cachedGlowSource = sourceMask
            cachedGlowBitmap?.recycle()
            cachedGlowBitmap = glow
            glow
        }.getOrNull()
    }

    private fun boxBlurH(src: ByteArray, dst: ByteArray, w: Int, h: Int, r: Int) {
        val diam = r * 2 + 1
        for (y in 0 until h) {
            val off = y * w
            var sum = 0
            for (dx in -r..r) {
                sum += src[off + dx.coerceIn(0, w - 1)].toInt() and 0xFF
            }
            for (x in 0 until w) {
                dst[off + x] = (sum / diam).toByte()
                val removeX = (x - r).coerceIn(0, w - 1)
                val addX = (x + r + 1).coerceIn(0, w - 1)
                sum += (src[off + addX].toInt() and 0xFF) - (src[off + removeX].toInt() and 0xFF)
            }
        }
    }

    private fun boxBlurV(src: ByteArray, dst: ByteArray, w: Int, h: Int, r: Int) {
        val diam = r * 2 + 1
        for (x in 0 until w) {
            var sum = 0
            for (dy in -r..r) {
                sum += src[dy.coerceIn(0, h - 1) * w + x].toInt() and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (sum / diam).toByte()
                val removeY = (y - r).coerceIn(0, h - 1)
                val addY = (y + r + 1).coerceIn(0, h - 1)
                sum += (src[addY * w + x].toInt() and 0xFF) - (src[removeY * w + x].toInt() and 0xFF)
            }
        }
    }

    private fun drawObjects(canvas: Canvas, engine: GameEngine, vp: ScreenViewport, p: Palette) {
        val t = engine.worldTimeSec
        for (obj in engine.triggerSystem.runtimeObjects) {
            if (obj.collected) continue
            toScreenRect(obj.rect, vp, rectF)
            when (obj.type) {
                ObjectType.LAVA -> drawLava(canvas, rectF, t, p.lava)
                ObjectType.SPIKE -> drawSpikes(canvas, rectF, p.spike)
                ObjectType.SPRING -> drawSpring(canvas, rectF, obj.springAnimTimer > 0f, p.spring)
                ObjectType.COIN -> drawCoin(canvas, rectF, t, p.coin)
                ObjectType.GOAL -> drawGoal(canvas, rectF, t, p.goal)
                ObjectType.ICE_PAD -> drawIcePad(canvas, rectF, p.ice)
                ObjectType.FAN_UP -> drawFanUp(canvas, rectF, t, p.fan)
                ObjectType.WALL, ObjectType.HERO, ObjectType.ENEMY -> Unit
            }
        }
        engine.triggerSystem.goalWorldRect?.let { g ->
            toScreenRect(g, vp, rectF)
            drawGoal(canvas, rectF, t, p.goal)
        }
    }

    private fun drawLava(canvas: Canvas, r: RectF, t: Float, color: Int) {
        path.reset()
        val segments = 12
        val waveAmp = (r.height() * 0.14f).coerceAtLeast(3f)
        path.moveTo(r.left, r.bottom)
        path.lineTo(r.left, r.top)
        for (i in 0..segments) {
            val f = i.toFloat() / segments
            val x = r.left + f * r.width()
            val y = r.top + sin(f * 10f + t * 6f) * waveAmp
            path.lineTo(x, y)
        }
        path.lineTo(r.right, r.bottom)
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private fun drawSpikes(canvas: Canvas, r: RectF, color: Int) {
        val count = (r.width() / (r.height().coerceAtLeast(10f) * 0.7f)).toInt().coerceIn(2, 10)
        val step = r.width() / count
        path.reset()
        for (i in 0 until count) {
            val x0 = r.left + i * step
            path.moveTo(x0, r.bottom)
            path.lineTo(x0 + step * 0.5f, r.top)
            path.lineTo(x0 + step, r.bottom)
            path.close()
        }
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private fun drawSpring(canvas: Canvas, r: RectF, squished: Boolean, color: Int) {
        val h = if (squished) r.height() * 0.55f else r.height()
        val topY = r.bottom - h
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        paint.color = color
        path.reset()
        path.moveTo(r.left, r.bottom)
        path.lineTo(r.right, r.bottom - h * 0.33f)
        path.lineTo(r.left, r.bottom - h * 0.66f)
        path.lineTo(r.right, topY)
        canvas.drawPath(path, paint)

        paint.style = Paint.Style.FILL
        canvas.drawRect(r.left - 2f, topY - 4f, r.right + 2f, topY + 4f, paint)
    }

    private fun drawCoin(canvas: Canvas, r: RectF, t: Float, color: Int) {
        val pulse = kotlin.math.abs(sin(t * 4f + r.centerX() * 0.03f)).coerceAtLeast(0.25f)
        val cx = r.centerX()
        val cy = r.centerY()
        val halfW = r.width() * 0.48f * pulse
        val halfH = r.height() * 0.48f
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawOval(cx - halfW, cy - halfH, cx + halfW, cy + halfH, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = Color.argb(140, 255, 255, 255)
        canvas.drawOval(cx - halfW, cy - halfH, cx + halfW, cy + halfH, paint)
    }

    private fun drawGoal(canvas: Canvas, r: RectF, t: Float, color: Int) {
        val pulse = 1f + 0.07f * sin(t * 5f)
        val poleX = r.left + r.width() * 0.2f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.color = color
        canvas.drawLine(poleX, r.bottom, poleX, r.top, paint)

        paint.style = Paint.Style.FILL
        path.reset()
        path.moveTo(poleX, r.top)
        path.lineTo(poleX + r.width() * 0.78f * pulse, r.top + r.height() * 0.25f)
        path.lineTo(poleX, r.top + r.height() * 0.5f)
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawIcePad(canvas: Canvas, r: RectF, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(165, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawRoundRect(r, 6f, 6f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = color
        canvas.drawRoundRect(r, 6f, 6f, paint)
    }

    private fun drawFanUp(canvas: Canvas, r: RectF, t: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(65, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawRect(r, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = color
        val cx = r.centerX()
        for (i in 0..2) {
            val phase = ((t * 2f + i / 3f) % 1f)
            val y = r.bottom - phase * r.height()
            val half = r.width() * 0.28f
            canvas.drawLine(cx - half, y + 8f, cx, y, paint)
            canvas.drawLine(cx, y, cx + half, y + 8f, paint)
        }
    }

    private fun drawCheckpoints(canvas: Canvas, engine: GameEngine, vp: ScreenViewport, p: Palette) {
        for (cp in engine.triggerSystem.checkpoints) {
            val pt = CoordinateMapper.worldToScreen(cp.x, cp.y, vp)
            val flagColor = if (cp.activated) p.goal else p.spring
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            paint.color = flagColor
            canvas.drawLine(pt.x, pt.y + 18f, pt.x, pt.y - 24f, paint)
            paint.style = Paint.Style.FILL
            path.reset()
            path.moveTo(pt.x, pt.y - 24f)
            path.lineTo(pt.x + 20f, pt.y - 14f)
            path.lineTo(pt.x, pt.y - 4f)
            path.close()
            canvas.drawPath(path, paint)
        }
    }

    private fun drawEnemies(canvas: Canvas, engine: GameEngine, vp: ScreenViewport, p: Palette) {
        for (enemy in engine.enemySystem.enemies) {
            if (!enemy.alive) continue
            val wr = WorldRect(enemy.x, enemy.y, enemy.halfSize * 2f, enemy.halfSize * 2f)
            toScreenRect(wr, vp, rectF)
            paint.style = Paint.Style.FILL
            paint.color = p.enemy
            canvas.drawRoundRect(rectF, rectF.width() * 0.35f, rectF.height() * 0.35f, paint)

            val eyeOffset = rectF.width() * 0.18f * enemy.dir
            val eyeY = rectF.centerY() - rectF.height() * 0.1f
            paint.color = Color.WHITE
            canvas.drawCircle(rectF.centerX() + eyeOffset - 4f, eyeY, rectF.width() * 0.11f, paint)
            canvas.drawCircle(rectF.centerX() + eyeOffset + 6f, eyeY, rectF.width() * 0.11f, paint)
        }
    }

    private fun drawHero(canvas: Canvas, engine: GameEngine, vp: ScreenViewport, p: Palette) {
        if (engine.invulnTimer > 0f && ((engine.worldTimeSec * 16f).toInt() % 2 == 0)) {
            return
        }
        val pos = engine.builtWorld.heroBody.position
        val rWorld = engine.builtWorld.heroRadius
        val screenPos = CoordinateMapper.worldToScreen(pos.x, pos.y, vp)
        val rPx = rWorld * vp.scale
        val facing = engine.heroController.facing.toFloat()
        val gFlip = engine.gravitySign.toFloat()

        canvas.save()
        canvas.translate(screenPos.x, screenPos.y)
        canvas.scale(facing, gFlip)

        val sprite = engine.heroSpriteBitmap
        if (sprite != null && !sprite.isRecycled) {
            val half = rPx * 1.2f
            rectF.set(-half, -half, half, half)
            paint.isFilterBitmap = true
            canvas.drawBitmap(sprite, null, rectF, paint)
        } else {
            paint.style = Paint.Style.FILL
            paint.color = p.hero
            canvas.drawCircle(0f, 0f, rPx, paint)
            paint.color = Color.WHITE
            canvas.drawCircle(rPx * 0.30f, -rPx * 0.22f, rPx * 0.22f, paint)
            paint.color = Color.BLACK
            canvas.drawCircle(rPx * 0.36f, -rPx * 0.22f, rPx * 0.10f, paint)
        }
        canvas.restore()
    }

    private fun drawParticles(canvas: Canvas, engine: GameEngine, vp: ScreenViewport) {
        paint.style = Paint.Style.FILL
        for (particle in engine.particles) {
            if (!particle.active) continue
            val pt = CoordinateMapper.worldToScreen(particle.x, particle.y, vp)
            val alpha = ((particle.life / particle.maxLife).coerceIn(0f, 1f) * 255).toInt()
            paint.color = Color.argb(
                alpha,
                Color.red(particle.colorArgb),
                Color.green(particle.colorArgb),
                Color.blue(particle.colorArgb),
            )
            canvas.drawCircle(pt.x, pt.y, (particle.size * vp.scale).coerceAtLeast(2f), paint)
        }
    }

    private fun toScreenRect(wr: WorldRect, vp: ScreenViewport, out: RectF) {
        val left = vp.offsetX + (wr.cx - wr.w * 0.5f) * vp.scale
        val right = vp.offsetX + (wr.cx + wr.w * 0.5f) * vp.scale
        val top = vp.offsetY + (Config.WORLD_H_M - (wr.cy + wr.h * 0.5f)) * vp.scale
        val bottom = vp.offsetY + (Config.WORLD_H_M - (wr.cy - wr.h * 0.5f)) * vp.scale
        out.set(left, top, right, bottom)
    }
}
