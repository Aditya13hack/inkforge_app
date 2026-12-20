package com.chanakya4code.inkforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Landscape Home screen launching paper scan, synthetic demo sketch, hard-coded demo levels, and debug spikes.
 */
@Composable
fun HomeScreen(
    isDebuggable: Boolean,
    sensorMissing: Boolean,
    onScanPaper: () -> Unit,
    onPlayDemoSketch: () -> Unit,
    onPlayDemo1: () -> Unit,
    onPlayDemo2: () -> Unit,
    onOpenDebugSpikes: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B1020), Color(0xFF1B1038)),
                )
            )
            .safeDrawingPadding()
            .padding(24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = Color(0x337CF7FF),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = "OFFLINE • PHASE 2 VISION PIPELINE",
                        color = Color(0xFF7CF7FF),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = "InkForge AI",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "Any paper sketch becomes a playable physics game.\n" +
                        "Phase 2: CameraX capture, pure-Kotlin CV, RULES strip OCR, manual Review & Validator.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC8D3E8),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (sensorMissing) {
                        "Tilt sensor: unavailable (touch controls forced ON)"
                    } else {
                        "Tilt sensor: ready (clockwise = move right)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9EB0CC),
                )
                Text(
                    text = "AI: unavailable — using rules (wired in Phase 3)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9EB0CC),
                )
            }

            Column(
                modifier = Modifier.weight(0.95f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onScanPaper,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF5CFF9D),
                        contentColor = Color(0xFF0B1020),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Text("Scan Paper (Camera / Gallery)", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onPlayDemoSketch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7CF7FF),
                        contentColor = Color(0xFF0B1020),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Play Demo Sketch (CV + OCR)", fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onPlayDemo1,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Demo Level 1", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = onPlayDemo2,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Demo Level 2", color = Color.White)
                    }
                }
                if (isDebuggable) {
                    OutlinedButton(
                        onClick = onOpenDebugSpikes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                    ) {
                        Text("Debug: Phase 0 Spikes (B–E)", color = Color(0xFFEAF1FF))
                    }
                }
            }
        }
    }
}
