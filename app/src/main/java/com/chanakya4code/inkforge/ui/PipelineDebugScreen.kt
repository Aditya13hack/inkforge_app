package com.chanakya4code.inkforge.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.ui.components.TypeChip
import com.chanakya4code.inkforge.vision.AnalysisResult
import com.chanakya4code.inkforge.vision.BuildResult
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private enum class PipelineStage {
    WARPED,
    GRAY,
    BG,
    INK_MASK,
    BLOBS,
    CANDIDATES,
    WALL_RECTS,
    JSON,
}

/**
 * Debug-only visual inspector for every stage of the vision pipeline and per-stage timings (Part G16).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PipelineDebugScreen(
    analysis: AnalysisResult,
    buildResult: BuildResult,
    onBack: () -> Unit,
) {
    var stage by remember { mutableStateOf(PipelineStage.INK_MASK) }

    val jsonString = remember(buildResult) {
        val serializer = Json { prettyPrint = false; encodeDefaults = true }
        serializer.encodeToString(buildResult.blueprint)
    }

    val stageBitmap = remember(stage, analysis, buildResult) {
        when (stage) {
            PipelineStage.WARPED -> null
            PipelineStage.GRAY -> renderGrayBitmap(analysis.core.mask.gray, analysis.core.width, analysis.core.height)
            PipelineStage.BG -> renderGrayBitmap(analysis.core.mask.bg, analysis.core.width, analysis.core.height)
            PipelineStage.INK_MASK -> renderInkBitmap(analysis.core.mask.inkMask, analysis.core.width, analysis.core.height)
            PipelineStage.BLOBS -> renderBlobsBitmap(analysis.core.components.labels, analysis.core.width, analysis.core.height)
            PipelineStage.CANDIDATES -> renderCandidatesBitmap(analysis)
            PipelineStage.WALL_RECTS -> renderWallRectsBitmap(buildResult)
            PipelineStage.JSON -> null
        }
    }

    DisposableEffect(stageBitmap) {
        onDispose {
            if (stageBitmap != null && !stageBitmap.isRecycled) {
                stageBitmap.recycle()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D121D))
            .safeDrawingPadding()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val t = analysis.timings
            Text(
                text = "Pipeline Debug • warp=${t.warpMs}ms mask=${t.maskMs}ms cc=${t.componentsMs}ms " +
                    "cand=${t.candidatesMs}ms ocr=${t.ocrMs}ms json=${jsonString.toByteArray().size}B",
                color = Color(0xFF7CF7FF),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
            )
            OutlinedButton(onClick = onBack) {
                Text("Back", color = Color.White)
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PipelineStage.entries.forEach { s ->
                TypeChip(
                    label = s.name,
                    selected = stage == s,
                    selectedColor = Color(0xFF7CF7FF),
                    onClick = { stage = s },
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF151C2C)),
            contentAlignment = Alignment.Center,
        ) {
            when (stage) {
                PipelineStage.WARPED -> Image(
                    bitmap = analysis.warped.asImageBitmap(),
                    contentDescription = "Warped",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                PipelineStage.JSON -> Text(
                    text = jsonString.take(8_000),
                    color = Color(0xFFEAF1FF),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                )
                else -> stageBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = stage.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

private fun renderGrayBitmap(values: IntArray, w: Int, h: Int): Bitmap {
    val pixels = IntArray(w * h) { i ->
        val v = values[i].coerceIn(0, 255)
        AndroidColor.rgb(v, v, v)
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

private fun renderInkBitmap(mask: ByteArray, w: Int, h: Int): Bitmap {
    val pixels = IntArray(w * h) { i ->
        if (mask[i].toInt() != 0) AndroidColor.WHITE else AndroidColor.BLACK
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

private fun renderBlobsBitmap(labels: IntArray, w: Int, h: Int): Bitmap {
    val palette = intArrayOf(
        AndroidColor.rgb(229, 57, 53),
        AndroidColor.rgb(30, 136, 229),
        AndroidColor.rgb(67, 160, 71),
        AndroidColor.rgb(251, 140, 0),
        AndroidColor.rgb(142, 36, 170),
        AndroidColor.rgb(0, 172, 193),
        AndroidColor.rgb(255, 214, 0),
    )
    val pixels = IntArray(w * h) { i ->
        val id = labels[i]
        if (id == 0) AndroidColor.BLACK else palette[(id - 1) % palette.size]
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

private fun renderCandidatesBitmap(analysis: AnalysisResult): Bitmap {
    val copy = analysis.warped.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = AndroidCanvas(copy)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 26f
    }
    paint.color = AndroidColor.CYAN
    for (c in analysis.core.candidates) {
        canvas.drawRect(c.minX.toFloat(), c.minY.toFloat(), c.maxX.toFloat(), c.maxY.toFloat(), paint)
        canvas.drawText("#${c.id}", c.minX.toFloat() + 4f, (c.minY + 28f).coerceAtMost(copy.height.toFloat()), textPaint)
    }
    return copy
}

private fun renderWallRectsBitmap(buildResult: BuildResult): Bitmap {
    val bmp = Bitmap.createBitmap(Config.CANVAS_W, Config.CANVAS_H, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(AndroidColor.BLACK)
    val fill = Paint().apply {
        style = Paint.Style.FILL
        color = AndroidColor.argb(120, 124, 247, 255)
    }
    val stroke = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = AndroidColor.CYAN
    }
    for (r in buildResult.blueprint.wallRects) {
        val l = (r.cx - r.w * 0.5f) * Config.CANVAS_W
        val t = (r.cy - r.h * 0.5f) * Config.CANVAS_H
        val right = (r.cx + r.w * 0.5f) * Config.CANVAS_W
        val b = (r.cy + r.h * 0.5f) * Config.CANVAS_H
        canvas.drawRect(l, t, right, b, fill)
        canvas.drawRect(l, t, right, b, stroke)
    }
    return bmp
}
