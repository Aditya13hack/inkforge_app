package com.chanakya4code.inkforge

import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.chanakya4code.inkforge.core.HapticsManager
import com.chanakya4code.inkforge.core.TelemetryMonitor
import com.chanakya4code.inkforge.game.GameEngine
import com.chanakya4code.inkforge.game.SampleLevels
import com.chanakya4code.inkforge.sensors.TiltSensorManager
import com.chanakya4code.inkforge.ui.DebugSpikeScreen
import com.chanakya4code.inkforge.ui.GamePlayScreen
import com.chanakya4code.inkforge.ui.HomeScreen
import com.chanakya4code.inkforge.ui.theme.InkForgeAITheme

private enum class AppScreen { HOME, PLAY, DEBUG_SPIKES }

/**
 * Single-activity host for InkForge AI with rotation-safe state navigation and immersive Play mode.
 */
class MainActivity : ComponentActivity() {
    private lateinit var tiltSensor: TiltSensorManager
    private lateinit var haptics: HapticsManager
    private val telemetry = TelemetryMonitor()

    private var currentScreen by mutableStateOf(AppScreen.HOME)
    private var activeEngine by mutableStateOf<GameEngine?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tiltSensor = TiltSensorManager(this)
        haptics = HapticsManager(this)
        updateDisplayRotation()

        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        setContent {
            InkForgeAITheme {
                BackHandler(enabled = currentScreen != AppScreen.HOME) {
                    activeEngine = null
                    currentScreen = AppScreen.HOME
                }

                LaunchedEffect(currentScreen) {
                    applyWindowMode(immersive = currentScreen == AppScreen.PLAY)
                }

                when (currentScreen) {
                    AppScreen.HOME -> HomeScreen(
                        isDebuggable = isDebuggable,
                        sensorMissing = tiltSensor.isSensorMissing,
                        onPlayDemo1 = {
                            activeEngine = GameEngine(SampleLevels.demoLevel1(), haptics, telemetry)
                            currentScreen = AppScreen.PLAY
                        },
                        onPlayDemo2 = {
                            activeEngine = GameEngine(SampleLevels.demoLevel2(), haptics, telemetry)
                            currentScreen = AppScreen.PLAY
                        },
                        onOpenDebugSpikes = {
                            currentScreen = AppScreen.DEBUG_SPIKES
                        },
                    )
                    AppScreen.PLAY -> {
                        val engine = activeEngine
                        if (engine != null) {
                            GamePlayScreen(
                                activity = this,
                                engine = engine,
                                tiltSensor = tiltSensor,
                                onExit = {
                                    activeEngine = null
                                    currentScreen = AppScreen.HOME
                                },
                            )
                        } else {
                            currentScreen = AppScreen.HOME
                        }
                    }
                    AppScreen.DEBUG_SPIKES -> {
                        if (isDebuggable) {
                            DebugSpikeScreen(activity = this)
                        } else {
                            currentScreen = AppScreen.HOME
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateDisplayRotation()
        tiltSensor.start()
    }

    override fun onPause() {
        tiltSensor.stop()
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateDisplayRotation()
    }

    @Suppress("DEPRECATION")
    private fun updateDisplayRotation() {
        val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_90
        } else {
            windowManager.defaultDisplay?.rotation ?: Surface.ROTATION_90
        }
        tiltSensor.displayRotation = rotation
    }

    private fun applyWindowMode(immersive: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attrs
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (immersive) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
