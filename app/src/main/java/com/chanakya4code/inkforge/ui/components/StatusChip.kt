package com.chanakya4code.inkforge.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.inkforge.core.AiStatus

/**
 * Honest AI backend status chip (Part C rules 5 and 10 — never claims NPU unless verified).
 */
@Composable
fun StatusChip(
    status: AiStatus,
    modifier: Modifier = Modifier,
) {
    val (label, bg, fg) = when (status) {
        AiStatus.NOT_STARTED -> Triple("AI: starting…", Color(0x339EB0CC), Color(0xFFD6E0F5))
        AiStatus.MODEL_MISSING -> Triple("AI: unavailable — using rules", Color(0x33FFB300), Color(0xFFFFE082))
        AiStatus.LOADING -> Triple("AI: loading…", Color(0x337CF7FF), Color(0xFF7CF7FF))
        AiStatus.READY_GPU -> Triple("AI: on-device (GPU)", Color(0x335CFF9D), Color(0xFF5CFF9D))
        AiStatus.READY_CPU -> Triple("AI: on-device (CPU)", Color(0x337CF7FF), Color(0xFF7CF7FF))
        AiStatus.ERROR -> Triple("AI: error — rules only", Color(0x44FF5252), Color(0xFFFF8A80))
        AiStatus.UNLOADED -> Triple("AI: unloaded", Color(0x339EB0CC), Color(0xFFD6E0F5))
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
