package com.chanakya4code.inkforge.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.core.InkLog
import kotlin.math.abs
import kotlin.math.sin

/**
 * Pure tilt calibration math (Part E4) separated for JVM unit testing.
 */
object TiltMapper {
    private val fullTiltG = (9.81 * sin(Math.toRadians(Config.TILT_FULL_ANGLE_DEG.toDouble()))).toFloat()

    /** Maps raw device-frame y-acceleration into signed tilt axis for landscape rotations. */
    fun rawAxisForRotation(ay: Float, displayRotation: Int): Float = when (displayRotation) {
        Surface.ROTATION_90 -> +ay
        Surface.ROTATION_270 -> -ay
        else -> +ay
    }

    /** Applies baseline zeroing, normalization, dead zone, sensitivity, and optional inversion. */
    fun map(
        ay: Float,
        displayRotation: Int,
        baseline: Float,
        sensitivity: Float = 1f,
        invert: Boolean = false,
        deadzone: Float = Config.TILT_DEADZONE,
    ): Float {
        val raw = rawAxisForRotation(ay, displayRotation)
        var norm = ((raw - baseline) / fullTiltG).coerceIn(-1f, 1f)
        if (abs(norm) < deadzone) return 0f
        norm *= sensitivity
        if (invert) norm = -norm
        return norm.coerceIn(-1f, 1f)
    }

    /** Single-step exponential low-pass filter used for accelerometer fallback and smoothing. */
    fun lowPass(previous: Float, sample: Float, alpha: Float = Config.TILT_LOWPASS): Float =
        previous + alpha * (sample - previous)
}

/**
 * Reads TYPE_GRAVITY (fallback: low-passed TYPE_ACCELEROMETER) and publishes thread-safe tilt.
 * Clockwise steering-wheel rotation maps to positive tilt (hero moves right) in both landscapes.
 */
class TiltSensorManager(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val activeSensor: Sensor? = gravitySensor ?: accelSensor
    private val usesAccelFallback: Boolean = gravitySensor == null && accelSensor != null

    /** True when neither gravity nor accelerometer hardware is present (forces touch buttons on). */
    val isSensorMissing: Boolean = activeSensor == null

    @Volatile var tilt: Float = 0f
        private set

    @Volatile var displayRotation: Int = Surface.ROTATION_90

    @Volatile var sensitivity: Float = 1f

    @Volatile var invertTilt: Boolean = false

    @Volatile var isActive: Boolean = false
        private set

    @Volatile private var baseline: Float = 0f
    @Volatile private var lastRawAxis: Float = 0f
    private var filteredAy: Float = 0f
    private var filteredInitialized: Boolean = false

    /** Captures current resting tilt as neutral zero. */
    fun zero() {
        baseline = lastRawAxis
        tilt = 0f
    }

    /** Registers listener using SENSOR_DELAY_GAME. Safe when sensor is missing. */
    fun start() {
        val sensor = activeSensor ?: run {
            InkLog.w("TiltSensor", "No gravity/accelerometer sensor; touch controls forced on")
            return
        }
        val registered = sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME) ?: false
        isActive = registered
    }

    /** Unregisters listener and clears tilt output. */
    fun stop() {
        sensorManager?.unregisterListener(this)
        isActive = false
        tilt = 0f
        filteredInitialized = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        if (event.values.size < 2) return
        val aySample = event.values[1]
        val ay = if (usesAccelFallback) {
            filteredAy = if (!filteredInitialized) {
                filteredInitialized = true
                aySample
            } else {
                TiltMapper.lowPass(filteredAy, aySample, Config.TILT_LOWPASS)
            }
            filteredAy
        } else {
            aySample
        }
        val raw = TiltMapper.rawAxisForRotation(ay, displayRotation)
        lastRawAxis = raw
        val mapped = TiltMapper.map(
            ay = ay,
            displayRotation = displayRotation,
            baseline = baseline,
            sensitivity = sensitivity,
            invert = invertTilt,
        )
        tilt = TiltMapper.lowPass(tilt, mapped, Config.TILT_LOWPASS)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
