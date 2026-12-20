package com.chanakya4code.inkforge.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.Theme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure hysteresis tracker for ambient-light theme switching (Part J1).
 */
class LightThemeHysteresis(initialTheme: Theme = Theme.PAPER_DAY) {
    var currentTheme: Theme = initialTheme
        private set
    private var candidateTheme: Theme? = null
    private var candidateStartMs: Long = 0L

    fun update(lux: Float, nowMs: Long): Theme {
        val target = when {
            lux < Config.LUX_NIGHT -> Theme.NEON_NIGHT
            lux > Config.LUX_DAY -> Theme.PAPER_DAY
            else -> {
                candidateTheme = null
                return currentTheme
            }
        }
        if (target == currentTheme) {
            candidateTheme = null
            return currentTheme
        }
        if (candidateTheme != target) {
            candidateTheme = target
            candidateStartMs = nowMs
            return currentTheme
        }
        if (nowMs - candidateStartMs >= Config.LUX_HOLD_MS) {
            currentTheme = target
            candidateTheme = null
        }
        return currentTheme
    }
}

/**
 * Reads `Sensor.TYPE_LIGHT` for low-light capture warnings (< 40 lux) and auto theme switching (Part J1).
 */
class AmbientLightManager(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    val hasLightSensor: Boolean = lightSensor != null

    private val _lux = MutableStateFlow<Float?>(null)
    val lux: StateFlow<Float?> = _lux.asStateFlow()

    private val hysteresis = LightThemeHysteresis()
    private val _suggestedTheme = MutableStateFlow(Theme.PAPER_DAY)
    val suggestedTheme: StateFlow<Theme> = _suggestedTheme.asStateFlow()

    @Volatile var isActive: Boolean = false
        private set

    fun start() {
        val sensor = lightSensor ?: return
        isActive = sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL) ?: false
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        isActive = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val value = event?.values?.firstOrNull() ?: return
        _lux.value = value
        _suggestedTheme.value = hysteresis.update(value, SystemClock.elapsedRealtime())
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
