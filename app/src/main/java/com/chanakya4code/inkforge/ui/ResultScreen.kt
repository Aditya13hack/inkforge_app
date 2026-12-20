package com.chanakya4code.inkforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.domain.GameSnapshot

/**
 * Won summary screen showing real measured time, deaths, coins, Play Again, Rescan to fix, and New sketch (Part D1).
 */
@Composable
fun ResultScreen(
    snapshot: GameSnapshot,
    canRescan: Boolean,
    onPlayAgain: () -> Unit,
    onRescanToFix: () -> Unit,
    onNewSketch: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA000000))
            .padding(24.dp),
    ) {
        Surface(
            color = Color(0xFF151C2C),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 26.dp),
            ) {
                Text(
                    text = "Level Cleared!",
                    color = Color(0xFF5CFF9D),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = snapshot.levelTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    MetricPill("Time", "${"%.1f".format(snapshot.elapsedSec)} s", Color(0xFF7CF7FF))
                    MetricPill("Coins", "${snapshot.coinsCollected}/${snapshot.coinsTotal}", Color(0xFFFFE066))
                    MetricPill("Deaths", "${snapshot.deaths}", Color(0xFFFF8A80))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onPlayAgain,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF5CFF9D),
                            contentColor = Color(0xFF0B1020),
                        ),
                    ) {
                        Text("Play Again", fontWeight = FontWeight.Bold)
                    }
                    if (canRescan) {
                        OutlinedButton(onClick = onRescanToFix) {
                            Text("Rescan to fix", color = Color(0xFF7CF7FF))
                        }
                    }
                    OutlinedButton(onClick = onNewSketch) {
                        Text("New sketch", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String, valueColor: Color) {
    Surface(color = Color(0xFF202A3E), shape = RoundedCornerShape(12.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(text = label, color = Color(0xFF9EB0CC), style = MaterialTheme.typography.labelSmall)
            Text(
                text = value,
                color = valueColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
