package com.chanakya4code.inkforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.ai.AiTelemetrySnapshot
import com.chanakya4code.inkforge.core.AiStatus
import com.chanakya4code.inkforge.core.AppSettingsState
import com.chanakya4code.inkforge.core.ThemeMode
import com.chanakya4code.inkforge.ui.components.StatusChip
import com.chanakya4code.inkforge.ui.components.TypeChip

/**
 * Settings screen covering model path/status, unload/reload AI, theme mode, tilt, touch, haptics, sound, and Power Panel (Part K Phase 3).
 */
@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    aiTelemetry: AiTelemetrySnapshot,
    onUpdateSettings: ((AppSettingsState) -> AppSettingsState) -> Unit,
    onUnloadAi: () -> Unit,
    onReloadAi: () -> Unit,
    onZeroTilt: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D121D))
            .safeDrawingPadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Settings",
                color = Color(0xFF7CF7FF),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            OutlinedButton(onClick = onBack) {
                Text("Back", color = Color.White)
            }
        }

        // On-device AI card.
        Surface(color = Color(0xFF151C2C), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("On-Device AI (Gemma 4 E2B)", color = Color.White, fontWeight = FontWeight.SemiBold)
                    StatusChip(status = aiTelemetry.status)
                }
                Text(
                    text = "Model path: ${aiTelemetry.modelPath.ifBlank { "n/a" }}",
                    color = Color(0xFF9EB0CC),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                )
                val sizeLabel = if (aiTelemetry.modelSizeBytes > 0L) {
                    "${"%.2f".format(aiTelemetry.modelSizeBytes / (1024.0 * 1024.0 * 1024.0))} GB"
                } else {
                    "not found"
                }
                Text(
                    text = "Size: $sizeLabel • Backend: ${aiTelemetry.backend} • " +
                        "Last: ${aiTelemetry.lastTask} (${aiTelemetry.lastMs?.let { "${it}ms" } ?: "n/a"})",
                    color = Color(0xFFC8D3E8),
                    style = MaterialTheme.typography.bodySmall,
                )
                aiTelemetry.lastError?.let { err ->
                    Text(text = "Note: $err", color = Color(0xFFFFAB91), style = MaterialTheme.typography.labelSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val loaded = aiTelemetry.status == AiStatus.READY_GPU || aiTelemetry.status == AiStatus.READY_CPU
                    Button(enabled = loaded, onClick = onUnloadAi) {
                        Text("Unload AI")
                    }
                    OutlinedButton(onClick = onReloadAi) {
                        Text("Load / Retry AI", color = Color.White)
                    }
                }
            }
        }

        // Controls & Theme card.
        Surface(color = Color(0xFF151C2C), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Theme Mode", color = Color.White, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        TypeChip(
                            label = mode.name,
                            selected = settings.themeMode == mode,
                            selectedColor = Color(0xFF7CF7FF),
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                        )
                    }
                }

                Text(
                    text = "Tilt sensitivity: ${"%.2f".format(settings.tiltSensitivity)}×",
                    color = Color.White,
                )
                Slider(
                    value = settings.tiltSensitivity,
                    onValueChange = { v -> onUpdateSettings { it.copy(tiltSensitivity = v) } },
                    valueRange = 0.5f..2.0f,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onZeroTilt) {
                        Text("Zero Tilt Baseline", color = Color.White)
                    }
                }

                SettingSwitchRow("Invert tilt", settings.invertTilt) { v ->
                    onUpdateSettings { it.copy(invertTilt = v) }
                }
                SettingSwitchRow("Touch controls fallback", settings.forceTouchControls) { v ->
                    onUpdateSettings { it.copy(forceTouchControls = v) }
                }
                SettingSwitchRow("Haptics", settings.hapticsEnabled) { v ->
                    onUpdateSettings { it.copy(hapticsEnabled = v) }
                }
                SettingSwitchRow("Sound & TTS captions voice", settings.soundEnabled) { v ->
                    onUpdateSettings { it.copy(soundEnabled = v) }
                }
                SettingSwitchRow("Show Phone Power Panel", settings.showPowerPanel) { v ->
                    onUpdateSettings { it.copy(showPowerPanel = v) }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = Color(0xFFEAF1FF), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
