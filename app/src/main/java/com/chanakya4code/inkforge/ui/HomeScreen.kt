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
 * Phase 1 landscape Home screen launching hard-coded demo levels and debug verification spikes.
 */
@Composable
fun HomeScreen(
    isDebuggable: Boolean,
    sensorMissing: Boolean,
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
            horizontalArrangement = Arrangement.spacedBy(32.dp),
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
                        text = "OFFLINE • PHASE 1 DEMO",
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
                    text = "Sketch becomes a playable physics world.\n" +
                        "Phase 1: JBox2D physics, tilt + tap controls, triggers, enemies & haptics.",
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
                    text = "AI: unavailable (wired in Phase 3)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9EB0CC),
                )
            }

            Column(
                modifier = Modifier.weight(0.9f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onPlayDemo1,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF5CFF9D),
                        contentColor = Color(0xFF0B1020),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text("Play Demo Level 1 (Ramp & Spring)", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onPlayDemo2,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7CF7FF),
                        contentColor = Color(0xFF0B1020),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text("Play Demo Level 2 (Ice & Enemy)", fontWeight = FontWeight.SemiBold)
                }
                if (isDebuggable) {
                    OutlinedButton(
                        onClick = onOpenDebugSpikes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Text("Debug: Phase 0 Spikes (B–E)", color = Color(0xFFEAF1FF))
                    }
                }
            }
        }
    }
}
