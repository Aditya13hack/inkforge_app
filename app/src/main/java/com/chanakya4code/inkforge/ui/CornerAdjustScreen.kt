package com.chanakya4code.inkforge.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.vision.PerspectiveWarper
import kotlin.math.hypot

/**
 * P1 interactive 4-corner perspective handle adjuster (TL, TR, BR, BL) before warping to 1280x720.
 */
@Composable
fun CornerAdjustScreen(
    sourceBitmap: Bitmap,
    onApply: (FloatArray) -> Unit,
    onCancel: () -> Unit,
) {
    // Normalized corner points (0..1) ordered TL, TR, BR, BL.
    var corners by remember(sourceBitmap) {
        val q = PerspectiveWarper.guideQuad(sourceBitmap.width, sourceBitmap.height)
        val w = sourceBitmap.width.toFloat()
        val h = sourceBitmap.height.toFloat()
        mutableStateOf(
            listOf(
                Offset(q[0] / w, q[1] / h),
                Offset(q[2] / w, q[3] / h),
                Offset(q[4] / w, q[5] / h),
                Offset(q[6] / w, q[7] / h),
            )
        )
    }
    var activeIdx by remember { mutableStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D121D))
            .safeDrawingPadding()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Drag the 4 corners onto the paper edges",
                color = Color(0xFF7CF7FF),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCancel) {
                    Text("Cancel", color = Color.White)
                }
                Button(
                    onClick = {
                        val w = sourceBitmap.width.toFloat()
                        val h = sourceBitmap.height.toFloat()
                        val quad = FloatArray(8)
                        corners.forEachIndexed { i, pt ->
                            quad[i * 2] = pt.x * w
                            quad[i * 2 + 1] = pt.y * h
                        }
                        onApply(quad)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF5CFF9D),
                        contentColor = Color(0xFF0B1020),
                    ),
                ) {
                    Text("Apply & Re-scan", fontWeight = FontWeight.Bold)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = sourceBitmap.asImageBitmap(),
                contentDescription = "Source photo",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val nx = start.x / w
                                val ny = start.y / h
                                var best = -1
                                var bestDist = 0.14f
                                corners.forEachIndexed { i, pt ->
                                    val d = hypot(pt.x - nx, pt.y - ny)
                                    if (d < bestDist) {
                                        bestDist = d
                                        best = i
                                    }
                                }
                                activeIdx = best
                            },
                            onDragEnd = { activeIdx = -1 },
                            onDragCancel = { activeIdx = -1 },
                            onDrag = { change, _ ->
                                val idx = activeIdx
                                if (idx in 0..3) {
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val nx = (change.position.x / w).coerceIn(0f, 1f)
                                    val ny = (change.position.y / h).coerceIn(0f, 1f)
                                    corners = corners.toMutableList().apply { set(idx, Offset(nx, ny)) }
                                }
                            },
                        )
                    },
            ) {
                val pts = corners.map { Offset(it.x * size.width, it.y * size.height) }
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    lineTo(pts[1].x, pts[1].y)
                    lineTo(pts[2].x, pts[2].y)
                    lineTo(pts[3].x, pts[3].y)
                    close()
                }
                drawPath(path, color = Color(0xFF5CFF9D), style = Stroke(width = 4f))
                pts.forEachIndexed { i, pt ->
                    drawCircle(
                        color = if (i == activeIdx) Color(0xFFFFE066) else Color(0xFF7CF7FF),
                        radius = 22f,
                        center = pt,
                    )
                    drawCircle(color = Color(0xFF0B1020), radius = 10f, center = pt)
                }
            }
        }
    }
}
