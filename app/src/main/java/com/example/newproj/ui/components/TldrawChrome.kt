package com.example.newproj.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.FlipToFront
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.newproj.model.CanvasShape
import com.example.newproj.model.GeoShape
import com.example.newproj.model.StickyNoteShape
import com.example.newproj.model.TextShape
import com.example.newproj.ui.canvas.CanvasRenderer
import kotlin.math.roundToInt

@Composable
fun TldrawFloatingSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
        content = content
    )
}

@Composable
fun TldrawTopLeftMenuPill(
    showGrid: Boolean,
    isDarkCanvas: Boolean,
    onClearCanvas: () -> Unit,
    onLoadStarter: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleDarkCanvas: () -> Unit,
    onExportGallery: () -> Unit,
    onSharePng: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        TldrawFloatingSurface {
            Row(
                modifier = Modifier
                    .clickable { menuExpanded = true }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Меню",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Малювалка",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Експорт PNG у Галерею") },
                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onExportGallery()
                }
            )
            DropdownMenuItem(
                text = { Text("Поділитися PNG") },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onSharePng()
                }
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(if (showGrid) "Приховати сітку точок" else "Показати сітку точок") },
                leadingIcon = { Icon(Icons.Rounded.GridOn, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onToggleGrid()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isDarkCanvas) "Світле полотно" else "Темне полотно") },
                leadingIcon = {
                    Icon(
                        if (isDarkCanvas) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = null
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleDarkCanvas()
                }
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Демо-схема (tldraw)") },
                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onLoadStarter()
                }
            )
            DropdownMenuItem(
                text = { Text("Очистити полотно", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.LayersClear,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = {
                    menuExpanded = false
                    onClearCanvas()
                }
            )
        }
    }
}

@Composable
fun TldrawTopRightActionsPill(
    canUndo: Boolean,
    canRedo: Boolean,
    activeColorHex: Long,
    isDarkCanvas: Boolean,
    isStyleOpen: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleStylePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    TldrawFloatingSurface(modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Скасувати",
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Повторити",
                    modifier = Modifier.size(19.dp)
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isStyleOpen) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent
                    )
                    .clickable(onClick = onToggleStylePanel)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(CanvasRenderer.adaptInkColor(activeColorHex, isDarkCanvas))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Стиль",
                        modifier = Modifier.size(17.dp),
                        tint = if (isStyleOpen) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SelectionActionPill(
    selectedShape: CanvasShape,
    onDuplicate: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onEditText: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canEditText = selectedShape is TextShape || selectedShape is StickyNoteShape || selectedShape is GeoShape
    TldrawFloatingSurface(modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canEditText) {
                SmallActionIcon(
                    icon = Icons.Rounded.Edit,
                    desc = "Редагувати текст",
                    onClick = onEditText
                )
            }
            SmallActionIcon(
                icon = Icons.Rounded.ContentCopy,
                desc = "Дублювати",
                onClick = onDuplicate
            )
            SmallActionIcon(
                icon = Icons.Rounded.FlipToFront,
                desc = "На передній план",
                onClick = onBringFront
            )
            SmallActionIcon(
                icon = Icons.Rounded.FlipToBack,
                desc = "На задній план",
                onClick = onSendBack
            )
            SmallActionIcon(
                icon = Icons.Rounded.DeleteOutline,
                desc = "Видалити",
                tint = MaterialTheme.colorScheme.error,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun SmallActionIcon(
    icon: ImageVector,
    desc: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(36.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun ZoomControlsPill(
    zoom: Float,
    onZoomOut: () -> Unit,
    onResetOrFit: () -> Unit,
    onZoomIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    TldrawFloatingSurface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            IconButton(onClick = onZoomOut, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Remove, contentDescription = "Зменшити", modifier = Modifier.size(16.dp))
            }
            Text(
                text = "${(zoom * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onResetOrFit)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            )
            IconButton(onClick = onZoomIn, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "Збільшити", modifier = Modifier.size(16.dp))
            }
        }
    }
}
