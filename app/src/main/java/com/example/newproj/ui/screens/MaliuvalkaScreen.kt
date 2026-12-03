package com.example.newproj.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.newproj.model.CanvasShape
import com.example.newproj.model.GeoShape
import com.example.newproj.model.StickyNoteShape
import com.example.newproj.model.TextShape
import com.example.newproj.model.Vec2
import com.example.newproj.state.EditorViewModel
import com.example.newproj.ui.canvas.InteractiveCanvas
import com.example.newproj.ui.components.SelectionActionPill
import com.example.newproj.ui.components.TextInputDialog
import com.example.newproj.ui.components.TldrawStylePanel
import com.example.newproj.ui.components.TldrawToolDock
import com.example.newproj.ui.components.TldrawTopLeftMenuPill
import com.example.newproj.ui.components.TldrawTopRightActionsPill
import com.example.newproj.ui.components.ZoomControlsPill
import com.example.newproj.ui.theme.MaliuvalkaTheme

@Composable
fun MaliuvalkaScreen(viewModel: EditorViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var centeredOnce by remember { mutableStateOf(false) }

    var pendingTextPlacement by remember { mutableStateOf<Pair<Vec2, Boolean>?>(null) }
    var editingTextShape by remember { mutableStateOf<CanvasShape?>(null) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    LaunchedEffect(state.shareImageUri) {
        val uri = state.shareImageUri ?: return@LaunchedEffect
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Поділитися малюнком"))
        viewModel.clearShareUri()
    }

    MaliuvalkaTheme(darkTheme = state.isDarkCanvas) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        viewportSize = size
                        if (!centeredOnce && size.width > 0 && size.height > 0) {
                            centeredOnce = true
                            if (state.cameraOffset == Offset.Zero) {
                                viewModel.zoomToFit(size.width.toFloat(), size.height.toFloat())
                            }
                        }
                    }
            ) {
                InteractiveCanvas(
                    uiState = state,
                    viewModel = viewModel,
                    onRequestTextPlacement = { pos, isNote ->
                        pendingTextPlacement = pos to isNote
                    },
                    onRequestEditShapeText = { shape ->
                        editingTextShape = shape
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top floating bar (tldraw style)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TldrawTopLeftMenuPill(
                        showGrid = state.showGrid,
                        isDarkCanvas = state.isDarkCanvas,
                        onClearCanvas = viewModel::clearCanvas,
                        onLoadStarter = {
                            viewModel.loadStarterTemplate()
                            if (viewportSize.width > 0) {
                                viewModel.zoomToFit(viewportSize.width.toFloat(), viewportSize.height.toFloat())
                            }
                        },
                        onToggleGrid = viewModel::toggleGrid,
                        onToggleDarkCanvas = viewModel::toggleDarkCanvas,
                        onExportGallery = viewModel::exportToGallery,
                        onSharePng = viewModel::exportForSharing
                    )

                    TldrawTopRightActionsPill(
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        activeColorHex = state.activeStyle.colorHex,
                        isDarkCanvas = state.isDarkCanvas,
                        isStyleOpen = state.isStylePanelOpen,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onToggleStylePanel = viewModel::toggleStylePanel
                    )
                }

                // Floating selection actions bar (when an item is selected)
                val selected = state.selectedShape
                AnimatedVisibility(
                    visible = selected != null && !state.isStylePanelOpen,
                    enter = fadeIn() + scaleIn(initialScale = 0.92f),
                    exit = fadeOut() + scaleOut(targetScale = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 64.dp)
                ) {
                    if (selected != null) {
                        SelectionActionPill(
                            selectedShape = selected,
                            onDuplicate = viewModel::duplicateSelected,
                            onBringFront = viewModel::bringSelectedToFront,
                            onSendBack = viewModel::sendSelectedToBack,
                            onEditText = { editingTextShape = selected },
                            onDelete = viewModel::deleteSelected
                        )
                    }
                }

                // Floating right-side Style Panel (tldraw signature)
                AnimatedVisibility(
                    visible = state.isStylePanelOpen,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 64.dp, end = 12.dp)
                ) {
                    TldrawStylePanel(
                        style = state.activeStyle,
                        isDarkCanvas = state.isDarkCanvas,
                        onColorSelected = { viewModel.updateStyle(colorHex = it) },
                        onFillSelected = { viewModel.updateStyle(fillStyle = it) },
                        onDashSelected = { viewModel.updateStyle(dashStyle = it) },
                        onSizeSelected = { viewModel.updateStyle(strokeSize = it) },
                        onOpacityChanged = { viewModel.updateStyle(opacity = it) }
                    )
                }

                // Bottom area: Zoom pill + tldraw Tool Dock
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        val center = Offset(viewportSize.width * 0.5f, viewportSize.height * 0.5f)
                        ZoomControlsPill(
                            zoom = state.zoom,
                            onZoomOut = { viewModel.zoomByStep(0.8f, center) },
                            onResetOrFit = {
                                if (viewportSize.width > 0) {
                                    viewModel.zoomToFit(viewportSize.width.toFloat(), viewportSize.height.toFloat())
                                }
                            },
                            onZoomIn = { viewModel.zoomByStep(1.25f, center) }
                        )
                    }

                    TldrawToolDock(
                        activeTool = state.activeTool,
                        activeGeoKind = state.activeGeoKind,
                        onSelectTool = viewModel::selectTool,
                        onSelectGeoKind = viewModel::selectGeoKind
                    )
                }
            }
        }
    }

    pendingTextPlacement?.let { (worldPos, isStickyNote) ->
        TextInputDialog(
            title = if (isStickyNote) "Текст на стікері" else "Додати текст",
            initialText = "",
            placeholder = if (isStickyNote) "Введіть нотатку..." else "Введіть текст...",
            onDismiss = { pendingTextPlacement = null },
            onConfirm = { text ->
                if (isStickyNote) {
                    viewModel.addStickyNote(worldPos, text)
                } else {
                    viewModel.addTextShape(worldPos, text)
                }
                pendingTextPlacement = null
            }
        )
    }

    editingTextShape?.let { shape ->
        val currentText = when (shape) {
            is TextShape -> shape.text
            is StickyNoteShape -> shape.text
            is GeoShape -> shape.label
            else -> ""
        }
        TextInputDialog(
            title = "Редагувати текст",
            initialText = currentText,
            placeholder = "Введіть текст...",
            onDismiss = { editingTextShape = null },
            onConfirm = { newText ->
                viewModel.updateShapeText(shape.id, newText)
                editingTextShape = null
            }
        )
    }
}
