package com.example.newproj.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.newproj.model.ActiveStyle
import com.example.newproj.model.DashStyle
import com.example.newproj.model.FillStyle
import com.example.newproj.model.StrokeSize
import com.example.newproj.model.TldrawPalette
import com.example.newproj.ui.canvas.CanvasRenderer
import kotlin.math.roundToInt

@Composable
fun TldrawStylePanel(
    style: ActiveStyle,
    isDarkCanvas: Boolean,
    onColorSelected: (Long) -> Unit,
    onFillSelected: (FillStyle) -> Unit,
    onDashSelected: (DashStyle) -> Unit,
    onSizeSelected: (StrokeSize) -> Unit,
    onOpacityChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    TldrawFloatingSurface(
        modifier = modifier.width(236.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Color swatches (2 rows x 5)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Колір",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val rows = TldrawPalette.swatches.chunked(5)
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        row.forEach { hex ->
                            val selected = style.colorHex == hex
                            val color = CanvasRenderer.adaptInkColor(hex, isDarkCanvas)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                2.dp,
                                                MaterialTheme.colorScheme.primary,
                                                CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable { onColorSelected(hex) }
                            )
                        }
                    }
                }
            }

            // Fill style
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Заливка фігур",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FillStyle.entries.forEach { fill ->
                        val selected = style.fillStyle == fill
                        SegmentPill(
                            label = when (fill) {
                                FillStyle.NONE -> "Пусто"
                                FillStyle.SEMI -> "Напів"
                                FillStyle.SOLID -> "Повна"
                            },
                            selected = selected,
                            onClick = { onFillSelected(fill) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Dash style
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Штрих",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DashStyle.entries.forEach { dash ->
                        val selected = style.dashStyle == dash
                        SegmentPill(
                            label = when (dash) {
                                DashStyle.SOLID -> "Лінія"
                                DashStyle.DASHED -> "Штрих"
                                DashStyle.DOTTED -> "Точки"
                            },
                            selected = selected,
                            onClick = { onDashSelected(dash) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Stroke / text size
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Товщина / Розмір",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StrokeSize.entries.forEach { size ->
                        val selected = style.strokeSize == size
                        SegmentPill(
                            label = size.shortLabel,
                            selected = selected,
                            onClick = { onSizeSelected(size) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Opacity slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Прозорість",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(style.opacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Slider(
                    value = style.opacity,
                    onValueChange = onOpacityChanged,
                    valueRange = 0.2f..1f
                )
            }
        }
    }
}

@Composable
private fun SegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
