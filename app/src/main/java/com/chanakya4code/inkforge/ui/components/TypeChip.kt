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

/** Compact selectable pill chip used for rule toggles, themes, hero powers, and status badges. */
@Composable
fun TypeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    selectedColor: Color = Color(0xFF5CFF9D),
    unselectedColor: Color = Color(0xFF202A3E),
) {
    Surface(
        color = if (selected) selectedColor else unselectedColor,
        shape = RoundedCornerShape(999.dp),
        onClick = onClick,
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF0B1020) else Color(0xFFD6E0F5),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
