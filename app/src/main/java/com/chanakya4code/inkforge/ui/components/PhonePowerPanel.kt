package com.chanakya4code.inkforge.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.core.PowerSnapshot

/**
 * Collapsible Phone Power Panel showing ONLY measured values with a Copy Snapshot button (Part J4 / C8).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhonePowerPanel(
    snapshot: PowerSnapshot,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var copiedFlash by remember { mutableStateOf(false) }

    Surface(
        color = Color(0xCC0F1522),
        shape = RoundedCornerShape(12.dp),
        onClick = { expanded = !expanded },
        modifier = modifier,
    ) {
        val fpsText = if (snapshot.fps > 0f) "${"%.1f".format(snapshot.fps)} fps" else "fps n/a"
        val hzText = if (snapshot.refreshRateHz > 0f) {
            "${"%.0f".format(snapshot.refreshRateHz)}/${"%.0f".format(snapshot.maxRefreshRateHz)} Hz"
        } else {
            "Hz n/a"
        }

        if (!expanded) {
            Text(
                text = "$fpsText • $hzText • AI:${snapshot.aiBackend} ▾",
                color = Color(0xFF7CF7FF),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Phone Power Panel (measured) ▴",
                        color = Color(0xFF7CF7FF),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        color = Color(0xFF22304A),
                        shape = RoundedCornerShape(6.dp),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("InkForge Telemetry", snapshot.toClipboardText()))
                            copiedFlash = true
                        },
                    ) {
                        Text(
                            text = if (copiedFlash) "Copied!" else "Copy snapshot",
                            color = Color(0xFF5CFF9D),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = "FPS $fpsText (worst ${if (snapshot.worstFrameMs > 0f) "${"%.1f".format(snapshot.worstFrameMs)}ms" else "n/a"}) • $hzText",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    text = "AI: ${snapshot.aiBackend} • ${snapshot.aiLastTask} ${snapshot.aiLastMs?.let { "${it}ms" } ?: "n/a"}",
                    color = Color(0xFFC8D3E8),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    text = "Bat: ${snapshot.batteryPercent?.let { "$it%" } ?: "n/a"} • " +
                        "${snapshot.batteryTempC?.let { "%.1f°C".format(it) } ?: "n/a"} • " +
                        "Thermal: ${snapshot.thermalStatus}",
                    color = Color(0xFFC8D3E8),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    text = "Heap: JVM ${"%.1f".format(snapshot.javaHeapMb)}MB • Native ${"%.1f".format(snapshot.nativeHeapMb)}MB",
                    color = Color(0xFFC8D3E8),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall,
                )
                if (snapshot.activeSensors.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        snapshot.activeSensors.sorted().forEach { s ->
                            Surface(color = Color(0x335CFF9D), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    text = s,
                                    color = Color(0xFF5CFF9D),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
