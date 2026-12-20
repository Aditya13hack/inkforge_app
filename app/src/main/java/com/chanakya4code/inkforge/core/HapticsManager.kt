package com.chanakya4code.inkforge.core

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Gameplay events mapped to haptic patterns (Part J2). */
enum class HapticEvent {
    COIN,
    SPRING,
    DEATH,
    HARD_LANDING,
    STOMP,
    GOAL,
}

/**
 * Rate-limited haptic feedback wrapper supporting API 30+ primitives and API 26+ fallbacks.
 */
class HapticsManager(context: Context) {
    private val vibrator: Vibrator? = resolveVibrator(context)
    @Volatile var enabled: Boolean = true
    private var lastTriggerMs: Long = 0L

    /** Fires a haptic pattern if enabled, supported, and past the minimum interval. */
    fun play(event: HapticEvent) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs < Config.HAPTIC_MIN_INTERVAL_MS) return
        lastTriggerMs = now

        val effect = buildEffect(v, event) ?: return
        runCatching { v.vibrate(effect) }
            .onFailure { InkLog.w("Haptics", "vibrate failed for $event", it) }
    }

    private fun buildEffect(v: Vibrator, event: HapticEvent): VibrationEffect? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val primitives = when (event) {
                HapticEvent.COIN -> listOf(VibrationEffect.Composition.PRIMITIVE_TICK to 0.6f)
                HapticEvent.SPRING -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_CLICK to 1.0f,
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE to 0.6f,
                )
                HapticEvent.DEATH -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_THUD to 1.0f,
                    VibrationEffect.Composition.PRIMITIVE_THUD to 1.0f,
                )
                HapticEvent.HARD_LANDING -> listOf(VibrationEffect.Composition.PRIMITIVE_LOW_TICK to 0.5f)
                HapticEvent.STOMP -> listOf(VibrationEffect.Composition.PRIMITIVE_CLICK to 0.8f)
                HapticEvent.GOAL -> listOf(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE to 0.7f,
                    VibrationEffect.Composition.PRIMITIVE_SLOW_RISE to 0.8f,
                    VibrationEffect.Composition.PRIMITIVE_CLICK to 1.0f,
                )
            }
            val ids = primitives.map { it.first }.toIntArray()
            val supported = runCatching { v.areAllPrimitivesSupported(*ids) }.getOrDefault(false)
            if (supported) {
                val composition = VibrationEffect.startComposition()
                primitives.forEach { (id, scale) -> composition.addPrimitive(id, scale) }
                return composition.compose()
            }
        }

        return when (event) {
            HapticEvent.COIN -> VibrationEffect.createOneShot(15L, 80)
            HapticEvent.SPRING -> VibrationEffect.createWaveform(
                longArrayOf(0L, 25L, 40L, 25L),
                intArrayOf(0, 200, 0, 255),
                -1,
            )
            HapticEvent.DEATH -> VibrationEffect.createOneShot(120L, 255)
            HapticEvent.HARD_LANDING -> VibrationEffect.createOneShot(20L, 120)
            HapticEvent.STOMP -> VibrationEffect.createOneShot(30L, 180)
            HapticEvent.GOAL -> VibrationEffect.createWaveform(
                longArrayOf(0L, 30L, 40L, 60L, 40L, 90L),
                intArrayOf(0, 80, 0, 160, 0, 255),
                -1,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
