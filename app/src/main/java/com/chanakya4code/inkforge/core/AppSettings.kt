package com.chanakya4code.inkforge.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Theme selection preference in Settings (Part J1). */
enum class ThemeMode {
    AUTO,
    DAY,
    NIGHT,
}

/** Immutable snapshot of persisted app preferences. */
data class AppSettingsState(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val tiltSensitivity: Float = 1f,
    val invertTilt: Boolean = false,
    val forceTouchControls: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val showPowerPanel: Boolean = true,
)

/**
 * Lightweight SharedPreferences-backed settings store (no Room or DI dependencies).
 */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettingsState> = _state.asStateFlow()

    fun update(transform: (AppSettingsState) -> AppSettingsState) {
        val next = transform(_state.value)
        _state.value = next
        save(next)
    }

    private fun load(): AppSettingsState {
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.AUTO.name) ?: ThemeMode.AUTO.name
        val mode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.AUTO)
        return AppSettingsState(
            themeMode = mode,
            tiltSensitivity = prefs.getFloat(KEY_TILT_SENS, 1f).coerceIn(0.5f, 2.0f),
            invertTilt = prefs.getBoolean(KEY_INVERT_TILT, false),
            forceTouchControls = prefs.getBoolean(KEY_TOUCH_CONTROLS, false),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            soundEnabled = prefs.getBoolean(KEY_SOUND, true),
            showPowerPanel = prefs.getBoolean(KEY_POWER_PANEL, true),
        )
    }

    private fun save(s: AppSettingsState) {
        prefs.edit()
            .putString(KEY_THEME_MODE, s.themeMode.name)
            .putFloat(KEY_TILT_SENS, s.tiltSensitivity)
            .putBoolean(KEY_INVERT_TILT, s.invertTilt)
            .putBoolean(KEY_TOUCH_CONTROLS, s.forceTouchControls)
            .putBoolean(KEY_HAPTICS, s.hapticsEnabled)
            .putBoolean(KEY_SOUND, s.soundEnabled)
            .putBoolean(KEY_POWER_PANEL, s.showPowerPanel)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "inkforge_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_TILT_SENS = "tilt_sens"
        private const val KEY_INVERT_TILT = "invert_tilt"
        private const val KEY_TOUCH_CONTROLS = "touch_controls"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_SOUND = "sound"
        private const val KEY_POWER_PANEL = "power_panel"
    }
}
