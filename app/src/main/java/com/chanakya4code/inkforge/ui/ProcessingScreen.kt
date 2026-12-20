package com.chanakya4code.inkforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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

/**
 * Live pipeline progress screen showing each deterministic step with cancel support (Part D1).
 */
@Composable
fun ProcessingScreen(
    currentStepIndex: Int,
    detail: String,
    onCancel: () -> Unit,
) {
    val steps = listOf(
        "Straighten sheet",
        "Find ink & colour masks",
        "Find doodles",
        "Read RULES strip (OCR)",
        "AI reading doodles & mission",
        "Build level",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1020))
            .padding(24.dp),
    ) {
        Surface(
            color = Color(0xFF151C2C),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.widthIn(max = 520.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(color = Color(0xFF7CF7FF))
                    Column {
                        Text(
                            text = "Compiling Sketch…",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = detail,
                            color = Color(0xFF9EB0CC),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                steps.forEachIndexed { idx, label ->
                    val prefix = when {
                        idx < currentStepIndex -> "✓"
                        idx == currentStepIndex -> "▸"
                        else -> "·"
                    }
                    val color = when {
                        idx < currentStepIndex -> Color(0xFF5CFF9D)
                        idx == currentStepIndex -> Color(0xFF7CF7FF)
                        else -> Color(0xFF6B7B99)
                    }
                    Text(
                        text = "$prefix  $label",
                        color = color,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Cancel", color = Color.White)
                }
            }
        }
    }
}
