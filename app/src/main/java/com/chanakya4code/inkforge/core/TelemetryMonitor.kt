package com.chanakya4code.inkforge.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.view.Display
import com.chanakya4code.inkforge.ai.AiTelemetrySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Complete real-measurement snapshot displayed by PhonePowerPanel (Part J4). */
data class PowerSnapshot(
    val fps: Float = 0f,
    val worstFrameMs: Float = 0f,
    val refreshRateHz: Float = 0f,
    val maxRefreshRateHz: Float = 0f,
    val aiStatus: AiStatus = AiStatus.NOT_STARTED,
    val aiBackend: String = "none",
    val aiLastTask: String = "none",
    val aiLastMs: Long? = null,
    val batteryPercent: Int? = null,
    val batteryTempC: Float? = null,
    val thermalStatus: String = "n/a",
    val javaHeapMb: Float = 0f,
    val nativeHeapMb: Float = 0f,
    val activeSensors: Set<String> = emptySet(),
) {
    /** Plain-text clipboard format for pasting real numbers into docs/TEST_LOG.md. */
    fun toClipboardText(): String = buildString {
        appendLine("InkForge AI Telemetry Snapshot")
        appendLine("FPS: ${if (fps > 0f) "%.1f".format(fps) else "n/a"} (worst ${if (worstFrameMs > 0f) "%.1f ms".format(worstFrameMs) else "n/a"})")
        appendLine("Display Hz: ${if (refreshRateHz > 0f) "%.0f / %.0f Hz".format(refreshRateHz, maxRefreshRateHz) else "n/a"}")
        appendLine("AI: $aiStatus (backend=$aiBackend, last=$aiLastTask ${aiLastMs?.let { "${it}ms" } ?: "n/a"})")
        appendLine("Battery: ${batteryPercent?.let { "$it%" } ?: "n/a"} | Temp: ${batteryTempC?.let { "%.1f°C".format(it) } ?: "n/a"}")
        appendLine("Thermal: $thermalStatus")
        appendLine("Memory: Java ${"%.1f".format(javaHeapMb)} MB | Native ${"%.1f".format(nativeHeapMb)} MB")
        appendLine("Active sensors: ${if (activeSensors.isEmpty()) "none" else activeSensors.sorted().joinToString(", ")}")
    }
}

/**
 * Real-only telemetry monitor: frame times written from the render thread,
 * OS/battery/thermal/heap sampled every [Config.TELEMETRY_PERIOD_MS] (Part J4).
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

    private val _powerSnapshot = MutableStateFlow(PowerSnapshot())
    val powerSnapshot: StateFlow<PowerSnapshot> = _powerSnapshot.asStateFlow()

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

    /** Samples real device battery, thermal status, and memory stats (Part J4). */
    fun sampleDevice(
        context: Context,
        ai: AiTelemetrySnapshot,
        activeSensors: Set<String>,
    ) {
        val appCtx = context.applicationContext
        val batteryManager = appCtx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pctRaw = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val batteryPct = if (pctRaw in 0..100) pctRaw else null

        val sticky = runCatching {
            appCtx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val tempTenths = sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val tempC = if (tempTenths != Int.MIN_VALUE) tempTenths / 10f else null

        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            when (pm?.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "NONE"
                PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
                PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
                PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
                PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "SHUTDOWN"
                else -> "n/a"
            }
        } else {
            "n/a"
        }

        val rt = Runtime.getRuntime()
        val javaHeapMb = (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
        val nativeHeapMb = Debug.getNativeHeapAllocatedSize() / (1024f * 1024f)

        _powerSnapshot.value = PowerSnapshot(
            fps = fps,
            worstFrameMs = worstFrameMs,
            refreshRateHz = refreshRateHz,
            maxRefreshRateHz = maxRefreshRateHz,
            aiStatus = ai.status,
            aiBackend = ai.backend,
            aiLastTask = ai.lastTask,
            aiLastMs = ai.lastMs,
            batteryPercent = batteryPct,
            batteryTempC = tempC,
            thermalStatus = thermalLabel,
            javaHeapMb = javaHeapMb,
            nativeHeapMb = nativeHeapMb,
            activeSensors = activeSensors,
        )
    }
}
