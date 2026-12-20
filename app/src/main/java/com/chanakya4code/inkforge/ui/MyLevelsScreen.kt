package com.chanakya4code.inkforge.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.core.SavedLevelSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saved-levels list screen sorted newest first with Play and Delete actions (Part F6 / P2).
 */
@Composable
fun MyLevelsScreen(
    levels: List<SavedLevelSummary>,
    onPlay: (String) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D121D))
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "My Levels (${levels.size})",
                color = Color(0xFF7CF7FF),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            OutlinedButton(onClick = onBack) {
                Text("Back", color = Color.White)
            }
        }

        if (levels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No saved sketches yet. Scan a drawing and tap PLAY to autosave!",
                    color = Color(0xFF9EB0CC),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(levels, key = { it.id }) { item ->
                    Surface(
                        color = Color(0xFF151C2C),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val thumbBmp = remember(item.thumbFile?.absolutePath) {
                                item.thumbFile?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
                            }
                            if (thumbBmp != null) {
                                Image(
                                    bitmap = thumbBmp.asImageBitmap(),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(68.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(68.dp)
                                        .background(Color(0xFF202A3E)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${dateFmt.format(Date(item.createdAtMs))} • " +
                                        "${item.rulesCount} rules • ${item.coinCount} coins",
                                    color = Color(0xFF9EB0CC),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Button(
                                onClick = { onPlay(item.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF5CFF9D),
                                    contentColor = Color(0xFF0B1020),
                                ),
                            ) {
                                Text("Play", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { onDelete(item.id) }) {
                                Text("Delete", color = Color(0xFFFF8A80))
                            }
                        }
                    }
                }
            }
        }
    }
}
