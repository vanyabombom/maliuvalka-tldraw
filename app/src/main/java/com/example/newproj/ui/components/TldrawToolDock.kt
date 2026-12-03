package com.example.newproj.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Pentagon
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.newproj.model.EditorTool
import com.example.newproj.model.GeoKind

@Composable
fun TldrawToolDock(
    activeTool: EditorTool,
    activeGeoKind: GeoKind,
    onSelectTool: (EditorTool) -> Unit,
    onSelectGeoKind: (GeoKind) -> Unit,
    modifier: Modifier = Modifier
) {
    var showGeoPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = showGeoPicker && activeTool == EditorTool.GEO,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            TldrawFloatingSurface(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GeoKind.entries.forEach { kind ->
                        val selected = activeGeoKind == kind
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent
                                )
                                .clickable {
                                    onSelectGeoKind(kind)
                                    showGeoPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = kind.toIcon(),
                                contentDescription = kind.labelUa,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        TldrawFloatingSurface(shape = RoundedCornerShape(18.dp)) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorTool.entries.forEach { tool ->
                    val isSelected = activeTool == tool
                    val icon = if (tool == EditorTool.GEO) activeGeoKind.toIcon() else tool.toIcon()

                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .clickable {
                                if (tool == EditorTool.GEO) {
                                    if (activeTool == EditorTool.GEO) {
                                        showGeoPicker = !showGeoPicker
                                    } else {
                                        onSelectTool(EditorTool.GEO)
                                        showGeoPicker = true
                                    }
                                } else {
                                    showGeoPicker = false
                                    onSelectTool(tool)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tool.labelUa,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tool.labelUa,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun EditorTool.toIcon(): ImageVector = when (this) {
    EditorTool.SELECT -> Icons.Rounded.NearMe
    EditorTool.HAND -> Icons.Rounded.PanTool
    EditorTool.DRAW -> Icons.Rounded.Draw
    EditorTool.HIGHLIGHTER -> Icons.Rounded.BorderColor
    EditorTool.ERASER -> Icons.Rounded.AutoFixNormal
    EditorTool.ARROW -> Icons.Rounded.NorthEast
    EditorTool.LINE -> Icons.Rounded.HorizontalRule
    EditorTool.GEO -> Icons.Rounded.CheckBoxOutlineBlank
    EditorTool.TEXT -> Icons.Rounded.Title
    EditorTool.NOTE -> Icons.AutoMirrored.Rounded.StickyNote2
}

private fun GeoKind.toIcon(): ImageVector = when (this) {
    GeoKind.RECTANGLE -> Icons.Rounded.CheckBoxOutlineBlank
    GeoKind.ELLIPSE -> Icons.Rounded.RadioButtonUnchecked
    GeoKind.DIAMOND -> Icons.Rounded.Pentagon
    GeoKind.TRIANGLE -> Icons.Rounded.ChangeHistory
    GeoKind.STAR -> Icons.Rounded.StarOutline
}
