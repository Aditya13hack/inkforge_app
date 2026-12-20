package com.chanakya4code.inkforge.core

import android.view.Display

/**
 * Lightweight frame-timing and display-refresh monitor (extended with battery/thermal/AI in Phase 5).
 * Written from the render thread; read safely via volatile snapshots.
 */
class TelemetryMonitor {
    private val timestamps = LongArray(Config.FPS_WINDOW_FRAMES)
    private var idx = 0
    private var count = 0
    private var lastFrameNs = 0L

    @Volatile var fps: Float = 0f
        private set

    @Volatile var worstFrameMs: Float = 0f
        private set

    @Volatile var refreshRateHz: Float = 0f
        private set

    @Volatile var maxRefreshRateHz: Float = 0f
        private set

    /** Records a rendered frame timestamp (monotonic nanoseconds) from the render thread. */
    fun recordFrame(nowNs: Long) {
        if (lastFrameNs != 0L) {
            val frameMs = (nowNs - lastFrameNs) / 1_000_000f
            if (frameMs > worstFrameMs && frameMs < 2_000f) {
                worstFrameMs = frameMs
            }
        }
        lastFrameNs = nowNs

        timestamps[idx] = nowNs
        idx = (idx + 1) % timestamps.size
        if (count < timestamps.size) count++
        if (count >= 2) {
            val oldest = timestamps[(idx - count + timestamps.size) % timestamps.size]
            val spanSec = (nowNs - oldest) / 1_000_000_000.0
            if (spanSec > 0.0) {
                fps = ((count - 1) / spanSec).toFloat()
            }
        }
    }

    /** Resets rolling frame stats when restarting a game surface loop. */
    fun resetFrames() {
        idx = 0
        count = 0
        lastFrameNs = 0L
        fps = 0f
        worstFrameMs = 0f
    }

    /** Reads measured display refresh rate and max supported mode rate (never hard-coded). */
    fun updateDisplay(display: Display?) {
        if (display == null) {
            refreshRateHz = 0f
            maxRefreshRateHz = 0f
            return
        }
        refreshRateHz = display.refreshRate
        maxRefreshRateHz = display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
    }
}
