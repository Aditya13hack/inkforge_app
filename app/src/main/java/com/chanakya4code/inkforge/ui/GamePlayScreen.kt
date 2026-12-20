package com.chanakya4code.inkforge.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chanakya4code.inkforge.ai.GameMasterVoice
import com.chanakya4code.inkforge.domain.GamePhase
import com.chanakya4code.inkforge.game.GameEngine
import com.chanakya4code.inkforge.game.GameSurfaceView
import com.chanakya4code.inkforge.game.Renderer
import com.chanakya4code.inkforge.sensors.TiltSensorManager

/**
 * Full-screen landscape gameplay host binding [GameSurfaceView], HUD, touch fallback, captions, and result card.
 */
@Composable
fun GamePlayScreen(
    activity: Activity,
    engine: GameEngine,
    tiltSensor: TiltSensorManager,
    gameMasterVoice: GameMasterVoice? = null,
    forceTouchControls: Boolean = false,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snapshot by engine.snapshot.collectAsState()

    var showTouchControls by remember(forceTouchControls) {
        mutableStateOf(tiltSensor.isSensorMissing || forceTouchControls)
    }
    var leftHeld by remember { mutableStateOf(false) }
    var rightHeld by remember { mutableStateOf(false) }
    var renderError by remember { mutableStateOf<String?>(null) }
    var prevDeaths by remember(engine) { mutableStateOf(0) }
    var prevPhase by remember(engine) { mutableStateOf(GamePhase.PLAYING) }

    LaunchedEffect(engine, gameMasterVoice) {
        gameMasterVoice?.onCaption = { text -> engine.showCaption(text, 3.2f) }
        gameMasterVoice?.speakMissionStart(engine.blueprint.missionTitle, engine.blueprint.missionIntro)
    }
    LaunchedEffect(snapshot.deaths) {
        if (snapshot.deaths > prevDeaths) {
            prevDeaths = snapshot.deaths
            gameMasterVoice?.speakDeath()
        }
    }
    LaunchedEffect(snapshot.phase) {
        if (snapshot.phase == GamePhase.WON && prevPhase != GamePhase.WON) {
            gameMasterVoice?.speakWin()
        }
        prevPhase = snapshot.phase
    }

    val renderer = remember { Renderer() }
    val surfaceView = remember(engine) {
        GameSurfaceView(
            context = context,
            engine = engine,
            renderer = renderer,
            hostWindow = activity.window,
            onError = { renderError = it },
        )
    }

    // Feed tilt or touch fallback into the engine on a lightweight frame ticker via Choreographer-free hook.
    DisposableEffect(leftHeld, rightHeld, showTouchControls) {
        val touchTilt = when {
            rightHeld && !leftHeld -> 1f
            leftHeld && !rightHeld -> -1f
            else -> 0f
        }
        if (showTouchControls) {
            engine.tiltInput = touchTilt
        }
        onDispose { }
    }

    // Lifecycle-safe pause/resume for the render thread.
    DisposableEffect(lifecycleOwner, surfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> surfaceView.onHostPause()
                Lifecycle.Event.ON_RESUME -> surfaceView.onHostResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            surfaceView.onHostPause()
        }
    }

    // Push live sensor tilt while touch buttons aren't overriding.
    DisposableEffect(tiltSensor, engine, showTouchControls, leftHeld, rightHeld) {
        val feeder = Thread({
            while (!Thread.currentThread().isInterrupted) {
                val touchTilt = when {
                    rightHeld && !leftHeld -> 1f
                    leftHeld && !rightHeld -> -1f
                    else -> 0f
                }
                engine.tiltInput = if (touchTilt != 0f || showTouchControls) touchTilt else tiltSensor.tilt
                try {
                    Thread.sleep(8L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }, "InkForge-InputBridge").apply { isDaemon = true }
        feeder.start()
        onDispose { feeder.interrupt() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { surfaceView },
            modifier = Modifier.fillMaxSize(),
        )

        // Full-screen tap-to-jump layer sits above SurfaceView and below HUD/touch buttons.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine, snapshot.phase) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        if (snapshot.phase == GamePhase.PLAYING) {
                            engine.pressJump()
                            engine.jumpHeld = true
                        }
                        waitForUpOrCancellation()
                        engine.jumpHeld = false
                    }
                },
        )

        // Top HUD bar (coins, deaths, time, live FPS/Hz, controls).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = Color(0xBB0F1522),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Coins ${snapshot.coinsCollected}/${snapshot.coinsTotal}",
                        color = Color(0xFFFFE066),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "Deaths ${snapshot.deaths}",
                        color = Color(0xFFFF8A80),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "${"%.1f".format(snapshot.elapsedSec)}s",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Surface(
                color = Color(0xBB0F1522),
                shape = RoundedCornerShape(12.dp),
            ) {
                val fpsText = if (snapshot.fps > 0f) "${"%.1f".format(snapshot.fps)} fps" else "fps n/a"
                val hzText = if (snapshot.refreshRateHz > 0f) {
                    "${"%.0f".format(snapshot.refreshRateHz)}/${"%.0f".format(snapshot.maxRefreshRateHz)} Hz"
                } else {
                    "Hz n/a"
                }
                Text(
                    text = "$fpsText • $hzText",
                    color = Color(0xFF7CF7FF),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudSmallButton("Zero") { tiltSensor.zero() }
                if (!tiltSensor.isSensorMissing) {
                    HudSmallButton(if (showTouchControls) "Tilt" else "Touch") {
                        showTouchControls = !showTouchControls
                        leftHeld = false
                        rightHeld = false
                    }
                }
                HudSmallButton(if (snapshot.phase == GamePhase.PAUSED) "Resume" else "Pause") {
                    engine.togglePause()
                }
                HudSmallButton("Exit", onClick = onExit)
            }
        }

        // Bottom touch fallback controls when enabled or sensor missing.
        if (showTouchControls && snapshot.phase == GamePhase.PLAYING) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HoldCircleButton(
                        label = "◀",
                        onHoldChanged = { leftHeld = it },
                    )
                    HoldCircleButton(
                        label = "▶",
                        onHoldChanged = { rightHeld = it },
                    )
                }
                HoldCircleButton(
                    label = "▲",
                    color = Color(0xCC5CFF9D),
                    contentColor = Color(0xFF0B1020),
                    onPress = { engine.pressJump() },
                    onHoldChanged = { engine.jumpHeld = it },
                )
            }
        }

        // Caption pill (always shown when set).
        snapshot.caption?.let { text ->
            Surface(
                color = Color(0xCC0B1020),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            ) {
                Text(
                    text = text,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        // Pause overlay.
        if (snapshot.phase == GamePhase.PAUSED) {
            OverlayCard(
                title = "Paused",
                subtitle = snapshot.levelTitle,
                primaryLabel = "Resume",
                onPrimary = { engine.togglePause() },
                secondaryLabel = "Restart",
                onSecondary = { engine.restartLevel() },
                tertiaryLabel = "Home",
                onTertiary = onExit,
            )
        }

        // Win overlay.
        if (snapshot.phase == GamePhase.WON) {
            OverlayCard(
                title = "Level Cleared!",
                subtitle = "Time ${"%.1f".format(snapshot.elapsedSec)}s • " +
                    "Coins ${snapshot.coinsCollected}/${snapshot.coinsTotal} • " +
                    "Deaths ${snapshot.deaths}",
                primaryLabel = "Play Again",
                onPrimary = { engine.restartLevel() },
                secondaryLabel = "Home",
                onSecondary = onExit,
            )
        }

        // Unhandled render error fallback.
        val errorMsg = renderError ?: snapshot.renderError
        if (errorMsg != null) {
            OverlayCard(
                title = "Something went wrong",
                subtitle = errorMsg,
                primaryLabel = "Back",
                onPrimary = onExit,
            )
        }
    }
}

@Composable
private fun HudSmallButton(label: String, onClick: () -> Unit) {
    Surface(
        color = Color(0xCC1B2436),
        shape = RoundedCornerShape(10.dp),
        onClick = onClick,
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun HoldCircleButton(
    label: String,
    color: Color = Color(0xBB101726),
    contentColor: Color = Color.White,
    onPress: (() -> Unit)? = null,
    onHoldChanged: (Boolean) -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(64.dp)
            .background(color, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPress?.invoke()
                    onHoldChanged(true)
                    waitForUpOrCancellation()
                    onHoldChanged(false)
                }
            },
    ) {
        Text(
            text = label,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun OverlayCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    tertiaryLabel: String? = null,
    onTertiary: (() -> Unit)? = null,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000)),
    ) {
        Surface(
            color = Color(0xFF151C2C),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    color = Color(0xFFC8D3E8),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onPrimary,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF5CFF9D),
                            contentColor = Color(0xFF0B1020),
                        ),
                    ) {
                        Text(primaryLabel, fontWeight = FontWeight.SemiBold)
                    }
                    if (secondaryLabel != null && onSecondary != null) {
                        OutlinedButton(onClick = onSecondary) {
                            Text(secondaryLabel, color = Color.White)
                        }
                    }
                    if (tertiaryLabel != null && onTertiary != null) {
                        OutlinedButton(onClick = onTertiary) {
                            Text(tertiaryLabel, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
