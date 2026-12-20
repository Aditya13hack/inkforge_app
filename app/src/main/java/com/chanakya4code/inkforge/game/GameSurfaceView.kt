package com.chanakya4code.inkforge.game

import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.Window
import com.chanakya4code.inkforge.core.InkLog
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Display-synced [SurfaceView] hosting the single game/render thread (Part E2 / J5).
 */
class GameSurfaceView(
    context: Context,
    private val engine: GameEngine,
    private val renderer: Renderer,
    private val hostWindow: Window?,
    private val onError: (String) -> Unit,
) : SurfaceView(context), SurfaceHolder.Callback {

    private val running = AtomicBoolean(false)
    private var renderThread: Thread? = null
    private var surfaceReady = false
    private var lifecycleActive = true

    init {
        holder.addCallback(this)
    }

    /** Stops and joins the render thread on activity pause. */
    fun onHostPause() {
        lifecycleActive = false
        stopLoop()
    }

    /** Restarts the render thread on activity resume when the surface exists. */
    fun onHostResume() {
        lifecycleActive = true
        if (surfaceReady) startLoop()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        engine.telemetry.updateDisplay(display)
        val maxHz = engine.telemetry.maxRefreshRateHz
        if (maxHz > 0f) {
            hostWindow?.let { w ->
                val attrs = w.attributes
                attrs.preferredRefreshRate = maxHz
                w.attributes = attrs
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    holder.surface.setFrameRate(maxHz, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                }.onFailure {
                    InkLog.w("GameSurface", "setFrameRate failed", it)
                }
            }
        }
        if (lifecycleActive) startLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopLoop()
    }

    private fun startLoop() {
        if (running.getAndSet(true)) return
        engine.telemetry.resetFrames()
        val thread = Thread(::runLoop, "InkForge-GameThread")
        renderThread = thread
        thread.start()
    }

    private fun stopLoop() {
        running.set(false)
        val thread = renderThread
        renderThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            runCatching { thread.join(1_000L) }
        }
    }

    private fun runLoop() {
        var useHardware = true
        var lastNs = System.nanoTime()
        try {
            while (running.get()) {
                val nowNs = System.nanoTime()
                val rawDtSec = ((nowNs - lastNs) / 1_000_000_000.0).toFloat()
                lastNs = nowNs

                engine.update(rawDtSec)

                val canvas: Canvas? = try {
                    if (useHardware) holder.lockHardwareCanvas() else holder.lockCanvas()
                } catch (e: Throwable) {
                    if (useHardware) {
                        useHardware = false
                        InkLog.w("GameSurface", "lockHardwareCanvas failed; falling back to lockCanvas", e)
                        runCatching { holder.lockCanvas() }.getOrNull()
                    } else {
                        null
                    }
                }
                if (canvas != null) {
                    try {
                        renderer.draw(canvas, engine)
                    } finally {
                        runCatching { holder.unlockCanvasAndPost(canvas) }
                    }
                    engine.telemetry.recordFrame(System.nanoTime())
                } else {
                    runCatching { Thread.sleep(4L) }
                }
            }
        } catch (t: Throwable) {
            running.set(false)
            InkLog.e("GameSurface", "Unhandled exception in render loop", t)
            val msg = "Something went wrong: ${t.javaClass.simpleName}: ${t.message}"
            engine.reportRenderError(msg)
            post { onError(msg) }
        }
    }
}
