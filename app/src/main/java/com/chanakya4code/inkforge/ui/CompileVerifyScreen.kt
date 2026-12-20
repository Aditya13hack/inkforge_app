package com.chanakya4code.inkforge.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.core.Config
import com.chanakya4code.inkforge.domain.HeroPower
import com.chanakya4code.inkforge.domain.IssueSeverity
import com.chanakya4code.inkforge.domain.LabelSource
import com.chanakya4code.inkforge.domain.NRect
import com.chanakya4code.inkforge.domain.ObjectType
import com.chanakya4code.inkforge.domain.Rule
import com.chanakya4code.inkforge.domain.Theme
import com.chanakya4code.inkforge.ui.components.TypeChip
import com.chanakya4code.inkforge.vision.AnalysisResult
import com.chanakya4code.inkforge.vision.BuildResult
import com.chanakya4code.inkforge.vision.CandidateLabel
import com.chanakya4code.inkforge.vision.LevelValidator

/** Ordered cycle when user taps a candidate box on the Review screen. */
private val objectTypeCycle = listOf(
    ObjectType.WALL,
    ObjectType.HERO,
    ObjectType.SPRING,
    ObjectType.SPIKE,
    ObjectType.LAVA,
    ObjectType.COIN,
    ObjectType.GOAL,
    ObjectType.ENEMY,
    ObjectType.ICE_PAD,
    ObjectType.FAN_UP,
)

/**
 * "Compile & Verify" Review screen (Part D1 / G9 / F5).
 * Tapping a candidate box cycles its ObjectType; tapping empty sheet places goal if missing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompileVerifyScreen(
    analysis: AnalysisResult,
    buildResult: BuildResult,
    candidateLabels: Map<Int, CandidateLabel>,
    selectedRules: List<Rule>,
    selectedTheme: Theme,
    selectedHeroPower: HeroPower,
    isDemo: Boolean,
    isDebuggable: Boolean,
    aiStatusNote: String? = null,
    isRescan: Boolean = false,
    keepPreviousRules: Boolean = true,
    onToggleKeepPreviousRules: (Boolean) -> Unit = {},
    canAdjustCorners: Boolean = false,
    onAdjustCorners: () -> Unit = {},
    onCycleCandidate: (candidateId: Int, next: ObjectType) -> Unit,
    onPlaceGoal: (NRect) -> Unit,
    onToggleRule: (Rule) -> Unit,
    onSelectTheme: (Theme) -> Unit,
    onSelectHeroPower: (HeroPower) -> Unit,
    onPlay: () -> Unit,
    onRescan: () -> Unit,
    onOpenDebug: () -> Unit,
    onBack: () -> Unit,
) {
    val canPlay = LevelValidator.canPlay(buildResult.issues)
    val needsGoal = buildResult.blueprint.goal == null
    val imageBitmap = analysis.warped.asImageBitmap()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D121D))
            .safeDrawingPadding()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Left: Warped sheet with interactive candidate + colour overlays.
        Column(
            modifier = Modifier
                .weight(0.60f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Compile & Verify",
                    color = Color(0xFF7CF7FF),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (isDemo) {
                    Surface(
                        color = Color(0x44FFE066),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "Demo sketch",
                            color = Color(0xFFFFE066),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Surface(
                    color = Color(0x337CF7FF),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    val label = aiStatusNote
                        ?: if (buildResult.blueprint.stats.aiUsed) {
                            "AI: labelled (${buildResult.blueprint.stats.aiMs ?: 0}ms)"
                        } else {
                            "AI: unavailable — using rules"
                        }
                    Text(
                        text = label,
                        color = Color(0xFF7CF7FF),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
                    .pointerInput(analysis, candidateLabels, needsGoal) {
                        detectTapGestures { offset ->
                            val u = (offset.x / size.width).coerceIn(0f, 1f)
                            val v = (offset.y / size.height).coerceIn(0f, 1f)
                            val px = u * Config.CANVAS_W
                            val py = v * Config.CANVAS_H
                            val hit = analysis.core.candidates.firstOrNull { cand ->
                                px >= cand.minX - 10 && px <= cand.maxX + 10 &&
                                    py >= cand.minY - 10 && py <= cand.maxY + 10
                            }
                            if (hit != null) {
                                val current = candidateLabels[hit.id]?.type ?: ObjectType.WALL
                                val next = objectTypeCycle[(objectTypeCycle.indexOf(current) + 1) % objectTypeCycle.size]
                                onCycleCandidate(hit.id, next)
                            } else if (needsGoal) {
                                onPlaceGoal(NRect(cx = u, cy = v, w = 0.055f, h = 0.12f))
                            }
                        }
                    },
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Straightened sketch",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sx = size.width / Config.CANVAS_W
                    val sy = size.height / Config.CANVAS_H

                    // RULES strip outline.
                    drawRect(
                        color = Color(0xAA7CF7FF),
                        topLeft = Offset.Zero,
                        size = Size(size.width, Config.RULES_STRIP_PX * sy),
                        style = Stroke(width = 2f),
                    )

                    // Colour-coded objects.
                    for (cObj in analysis.core.colorObjects) {
                        val l = (cObj.rect.cx - cObj.rect.w * 0.5f) * size.width
                        val t = (cObj.rect.cy - cObj.rect.h * 0.5f) * size.height
                        drawRect(
                            color = colorForType(cObj.type),
                            topLeft = Offset(l, t),
                            size = Size(cObj.rect.w * size.width, cObj.rect.h * size.height),
                            style = Stroke(width = 3f),
                        )
                    }

                    // Candidate boxes (tap to cycle).
                    for (cand in analysis.core.candidates) {
                        val type = candidateLabels[cand.id]?.type ?: ObjectType.WALL
                        drawRect(
                            color = colorForType(type),
                            topLeft = Offset(cand.minX * sx, cand.minY * sy),
                            size = Size((cand.maxX - cand.minX + 1) * sx, (cand.maxY - cand.minY + 1) * sy),
                            style = Stroke(width = 4f),
                        )
                    }

                    // Placed goal highlight.
                    buildResult.blueprint.goal?.let { g ->
                        drawRect(
                            color = Color(0xFF5CFF9D),
                            topLeft = Offset((g.cx - g.w * 0.5f) * size.width, (g.cy - g.h * 0.5f) * size.height),
                            size = Size(g.w * size.width, g.h * size.height),
                            style = Stroke(width = 4f),
                        )
                    }

                    // Hero spawn circle marker.
                    val hx = buildResult.blueprint.hero.x * size.width
                    val hy = buildResult.blueprint.hero.y * size.height
                    drawCircle(
                        color = Color(0xFFFFE066),
                        radius = Config.HERO_RADIUS_M * buildResult.blueprint.physics.heroScale * Config.PX_PER_M * sx,
                        center = Offset(hx, hy),
                        style = Stroke(width = 3f),
                    )
                }
            }

            Text(
                text = "${buildResult.blueprint.missionTitle} — ${buildResult.blueprint.missionIntro}",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
            )
            Text(
                text = "Tap a box to cycle its type" +
                    (if (needsGoal) " • Tap empty sheet to place GOAL" else "") +
                    " • OCR: \"${analysis.ocrText.ifBlank { "(none)" }}\"",
                color = Color(0xFFB8C4D9),
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // Right: Validator, chips, candidate list, and Play/Rescan controls.
        Column(
            modifier = Modifier
                .weight(0.40f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Validator banner.
            val errors = buildResult.issues.filter { it.severity == IssueSeverity.ERROR }
            val warnings = buildResult.issues.filter { it.severity == IssueSeverity.WARNING }
            Surface(
                color = if (errors.isNotEmpty()) Color(0x55E53935) else if (warnings.isNotEmpty()) Color(0x44FFB300) else Color(0x335CFF9D),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when {
                            errors.isNotEmpty() -> "${errors.size} error(s) — PLAY disabled"
                            warnings.isNotEmpty() -> "Ready with ${warnings.size} warning(s)"
                            else -> "All checks passed — ready to play"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    buildResult.issues.forEach { issue ->
                        Text(
                            text = "[${issue.code}] ${issue.message}",
                            color = Color(0xFFEAF1FF),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            // Candidate manual quick-cycle chips.
            if (analysis.core.candidates.isNotEmpty()) {
                Text("Doodle boxes (tap to cycle):", color = Color(0xFF9EB0CC), style = MaterialTheme.typography.labelSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (cand in analysis.core.candidates) {
                        val info = candidateLabels[cand.id]
                        val type = info?.type ?: ObjectType.WALL
                        val src = info?.source ?: LabelSource.DEFAULT
                        TypeChip(
                            label = "#${cand.id} ${type.name} (${src.name})",
                            selected = type != ObjectType.WALL,
                            selectedColor = colorForType(type),
                            onClick = {
                                val next = objectTypeCycle[(objectTypeCycle.indexOf(type) + 1) % objectTypeCycle.size]
                                onCycleCandidate(cand.id, next)
                            },
                        )
                    }
                }
            }

            // Rule toggles.
            if (isRescan) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Checkbox(
                        checked = keepPreviousRules,
                        onCheckedChange = onToggleKeepPreviousRules,
                    )
                    Text(
                        text = "Keep previous rules if strip empty",
                        color = Color(0xFFEAF1FF),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text("Rules:", color = Color(0xFF9EB0CC), style = MaterialTheme.typography.labelSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Rule.entries.forEach { rule ->
                    TypeChip(
                        label = rule.name,
                        selected = selectedRules.contains(rule),
                        onClick = { onToggleRule(rule) },
                    )
                }
            }

            // Theme selector.
            Text("Theme:", color = Color(0xFF9EB0CC), style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Theme.entries.forEach { theme ->
                    TypeChip(
                        label = theme.name,
                        selected = selectedTheme == theme,
                        selectedColor = Color(0xFF7CF7FF),
                        onClick = { onSelectTheme(theme) },
                    )
                }
            }

            // Hero power selector.
            Text("Hero power:", color = Color(0xFF9EB0CC), style = MaterialTheme.typography.labelSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HeroPower.entries.forEach { power ->
                    TypeChip(
                        label = power.name,
                        selected = selectedHeroPower == power,
                        selectedColor = Color(0xFFFFE066),
                        onClick = { onSelectHeroPower(power) },
                    )
                }
            }

            // Stats line.
            Text(
                text = "cv=${buildResult.blueprint.stats.cvMs}ms ocr=${analysis.timings.ocrMs}ms " +
                    "blobs=${analysis.core.components.blobs.size} walls=${buildResult.blueprint.wallRects.size} " +
                    "ink=${"%.2f".format(analysis.core.mask.inkRatio * 100f)}%",
                color = Color(0xFF9EB0CC),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
            )

            // Action buttons.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = canPlay,
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF5CFF9D),
                        contentColor = Color(0xFF0B1020),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("PLAY", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onRescan) {
                    Text("Rescan", color = Color.White)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (canAdjustCorners) {
                    OutlinedButton(onClick = onAdjustCorners, modifier = Modifier.weight(1f)) {
                        Text("Corners", color = Color(0xFFFFE066))
                    }
                }
                if (isDebuggable) {
                    OutlinedButton(onClick = onOpenDebug, modifier = Modifier.weight(1f)) {
                        Text("Debug Stages", color = Color(0xFF7CF7FF))
                    }
                }
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text("Home", color = Color(0xFFC8D3E8))
                }
            }
        }
    }
}

private fun colorForType(type: ObjectType): Color = when (type) {
    ObjectType.WALL -> Color(0xFF90A4AE)
    ObjectType.HERO -> Color(0xFFFFE066)
    ObjectType.SPRING -> Color(0xFF4DA3FF)
    ObjectType.SPIKE -> Color(0xFFBCAAA4)
    ObjectType.LAVA -> Color(0xFFFF5252)
    ObjectType.COIN -> Color(0xFFFFD54F)
    ObjectType.GOAL -> Color(0xFF5CFF9D)
    ObjectType.ENEMY -> Color(0xFFD26BFF)
    ObjectType.ICE_PAD -> Color(0xFF7CF7FF)
    ObjectType.FAN_UP -> Color(0xFF4DFFDF)
}
