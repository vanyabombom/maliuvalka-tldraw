package com.example.newproj.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.rememberTextMeasurer
import com.example.newproj.model.ArrowShape
import com.example.newproj.model.CanvasShape
import com.example.newproj.model.EditorTool
import com.example.newproj.model.FreehandShape
import com.example.newproj.model.GeoShape
import com.example.newproj.model.ResizeCorner
import com.example.newproj.model.ShapeGeometry
import com.example.newproj.model.StickyNoteShape
import com.example.newproj.model.TextShape
import com.example.newproj.model.Vec2
import com.example.newproj.state.EditorUiState
import com.example.newproj.state.EditorViewModel
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun InteractiveCanvas(
    uiState: EditorUiState,
    viewModel: EditorViewModel,
    onRequestTextPlacement: (worldPos: Vec2, isStickyNote: Boolean) -> Unit,
    onRequestEditShapeText: (shape: CanvasShape) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val latestState by rememberUpdatedState(uiState)
    val latestTextPlacement by rememberUpdatedState(onRequestTextPlacement)
    val latestEditShapeText by rememberUpdatedState(onRequestEditShapeText)

    val bgColor = if (uiState.isDarkCanvas) Color(0xFF111216) else Color(0xFFF9FAFB)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .pointerInput(Unit) {
                var lastTapTime = 0L
                var lastTapShapeId: String? = null

                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val stateAtDown = latestState
                    val startScreen = firstDown.position
                    val startWorld = screenToWorld(startScreen, stateAtDown.cameraOffset, stateAtDown.zoom)

                    var isMultiTouch = false
                    var movedDistance = 0f
                    var activeResizeCorner: ResizeCorner? = null
                    var draggingSelected = false
                    var panningEmptyInSelect = false
                    val freehandPoints = mutableListOf<Vec2>()

                    when (stateAtDown.activeTool) {
                        EditorTool.SELECT -> {
                            val selected = stateAtDown.selectedShape
                            if (selected != null) {
                                val padded = ShapeGeometry.boundsOf(selected).padded(6f / stateAtDown.zoom)
                                activeResizeCorner = ShapeGeometry.hitTestCorner(
                                    bounds = padded,
                                    worldX = startWorld.x,
                                    worldY = startWorld.y,
                                    handleRadiusWorld = 28f / stateAtDown.zoom
                                )
                            }

                            if (activeResizeCorner != null) {
                                viewModel.beginSelectionTransform()
                            } else {
                                val hitId = viewModel.selectAt(
                                    worldX = startWorld.x,
                                    worldY = startWorld.y,
                                    toleranceWorld = 18f / stateAtDown.zoom
                                )
                                if (hitId != null) {
                                    draggingSelected = true
                                    viewModel.beginSelectionTransform()
                                } else {
                                    panningEmptyInSelect = true
                                }
                            }
                        }

                        EditorTool.DRAW, EditorTool.HIGHLIGHTER -> {
                            freehandPoints.add(startWorld)
                            viewModel.setInProgressShape(
                                FreehandShape(
                                    colorHex = stateAtDown.activeStyle.colorHex,
                                    strokeSize = stateAtDown.activeStyle.strokeSize,
                                    dashStyle = stateAtDown.activeStyle.dashStyle,
                                    opacity = stateAtDown.activeStyle.opacity,
                                    points = freehandPoints.toList(),
                                    isHighlighter = stateAtDown.activeTool == EditorTool.HIGHLIGHTER
                                )
                            )
                        }

                        EditorTool.ERASER -> {
                            viewModel.markEraserAt(
                                worldX = startWorld.x,
                                worldY = startWorld.y,
                                toleranceWorld = 20f / stateAtDown.zoom
                            )
                        }

                        else -> Unit
                    }

                    var lastScreen = startScreen

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedPointers = event.changes.filter { it.pressed }

                        if (pressedPointers.size >= 2) {
                            if (!isMultiTouch) {
                                isMultiTouch = true
                                viewModel.setInProgressShape(null)
                                viewModel.cancelErase()
                                viewModel.endSelectionTransform()
                            }
                            val pan = event.calculatePan()
                            val zoomFactor = event.calculateZoom()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            viewModel.panAndZoom(pan, zoomFactor, centroid)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            continue
                        }

                        val change = event.changes.firstOrNull { it.id == firstDown.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }

                        if (isMultiTouch) {
                            lastScreen = change.position
                            continue
                        }

                        val curScreen = change.position
                        val deltaScreen = curScreen - lastScreen
                        movedDistance += hypot(deltaScreen.x, deltaScreen.y)
                        lastScreen = curScreen

                        val curState = latestState
                        val curWorld = screenToWorld(curScreen, curState.cameraOffset, curState.zoom)
                        val deltaWorld = Offset(deltaScreen.x / curState.zoom, deltaScreen.y / curState.zoom)

                        when (curState.activeTool) {
                            EditorTool.HAND -> {
                                viewModel.panBy(deltaScreen)
                            }

                            EditorTool.SELECT -> {
                                when {
                                    activeResizeCorner != null -> {
                                        viewModel.resizeSelectedCorner(
                                            activeResizeCorner!!,
                                            curWorld.x,
                                            curWorld.y
                                        )
                                    }
                                    draggingSelected -> {
                                        viewModel.moveSelectedBy(deltaWorld.x, deltaWorld.y)
                                    }
                                    panningEmptyInSelect -> {
                                        viewModel.panBy(deltaScreen)
                                    }
                                }
                            }

                            EditorTool.DRAW, EditorTool.HIGHLIGHTER -> {
                                val prev = freehandPoints.lastOrNull()
                                if (prev == null || hypot(curWorld.x - prev.x, curWorld.y - prev.y) >= 2.2f) {
                                    freehandPoints.add(curWorld)
                                    viewModel.setInProgressShape(
                                        FreehandShape(
                                            colorHex = curState.activeStyle.colorHex,
                                            strokeSize = curState.activeStyle.strokeSize,
                                            dashStyle = curState.activeStyle.dashStyle,
                                            opacity = curState.activeStyle.opacity,
                                            points = freehandPoints.toList(),
                                            isHighlighter = curState.activeTool == EditorTool.HIGHLIGHTER
                                        )
                                    )
                                }
                            }

                            EditorTool.GEO -> {
                                viewModel.setInProgressShape(
                                    GeoShape(
                                        colorHex = curState.activeStyle.colorHex,
                                        strokeSize = curState.activeStyle.strokeSize,
                                        dashStyle = curState.activeStyle.dashStyle,
                                        fillStyle = curState.activeStyle.fillStyle,
                                        opacity = curState.activeStyle.opacity,
                                        kind = curState.activeGeoKind,
                                        left = startWorld.x,
                                        top = startWorld.y,
                                        right = curWorld.x,
                                        bottom = curWorld.y
                                    )
                                )
                            }

                            EditorTool.ARROW, EditorTool.LINE -> {
                                viewModel.setInProgressShape(
                                    ArrowShape(
                                        colorHex = curState.activeStyle.colorHex,
                                        strokeSize = curState.activeStyle.strokeSize,
                                        dashStyle = curState.activeStyle.dashStyle,
                                        opacity = curState.activeStyle.opacity,
                                        start = startWorld,
                                        end = curWorld,
                                        isArrow = curState.activeTool == EditorTool.ARROW
                                    )
                                )
                            }

                            EditorTool.ERASER -> {
                                viewModel.markEraserAt(
                                    worldX = curWorld.x,
                                    worldY = curWorld.y,
                                    toleranceWorld = 20f / curState.zoom
                                )
                            }

                            EditorTool.TEXT, EditorTool.NOTE -> Unit
                        }

                        if (change.positionChanged()) {
                            change.consume()
                        }
                    }

                    // Pointer up handling
                    if (isMultiTouch) return@awaitEachGesture

                    val endState = latestState
                    val endWorld = screenToWorld(lastScreen, endState.cameraOffset, endState.zoom)

                    when (endState.activeTool) {
                        EditorTool.SELECT -> {
                            viewModel.endSelectionTransform()
                            if (movedDistance < 12f) {
                                val selected = endState.selectedShape
                                val now = System.currentTimeMillis()
                                if (selected != null &&
                                    selected.id == lastTapShapeId &&
                                    now - lastTapTime < 350L &&
                                    (selected is TextShape || selected is StickyNoteShape || selected is GeoShape)
                                ) {
                                    latestEditShapeText(selected)
                                    lastTapShapeId = null
                                } else {
                                    lastTapTime = now
                                    lastTapShapeId = selected?.id
                                }
                            }
                        }

                        EditorTool.DRAW, EditorTool.HIGHLIGHTER -> {
                            val shape = endState.inProgressShape
                            if (shape != null) {
                                viewModel.commitNewShape(shape)
                            }
                        }

                        EditorTool.GEO -> {
                            val dx = abs(endWorld.x - startWorld.x)
                            val dy = abs(endWorld.y - startWorld.y)
                            val finalGeo = if (dx < 14f && dy < 14f) {
                                GeoShape(
                                    colorHex = endState.activeStyle.colorHex,
                                    strokeSize = endState.activeStyle.strokeSize,
                                    dashStyle = endState.activeStyle.dashStyle,
                                    fillStyle = endState.activeStyle.fillStyle,
                                    opacity = endState.activeStyle.opacity,
                                    kind = endState.activeGeoKind,
                                    left = startWorld.x - 80f,
                                    top = startWorld.y - 60f,
                                    right = startWorld.x + 80f,
                                    bottom = startWorld.y + 60f
                                )
                            } else {
                                endState.inProgressShape
                            }
                            if (finalGeo != null) {
                                viewModel.commitNewShape(finalGeo, selectAfterCommit = true)
                            }
                        }

                        EditorTool.ARROW, EditorTool.LINE -> {
                            val len = hypot(endWorld.x - startWorld.x, endWorld.y - startWorld.y)
                            val finalArrow = if (len < 14f) {
                                ArrowShape(
                                    colorHex = endState.activeStyle.colorHex,
                                    strokeSize = endState.activeStyle.strokeSize,
                                    dashStyle = endState.activeStyle.dashStyle,
                                    opacity = endState.activeStyle.opacity,
                                    start = startWorld,
                                    end = Vec2(startWorld.x + 140f, startWorld.y),
                                    isArrow = endState.activeTool == EditorTool.ARROW
                                )
                            } else {
                                endState.inProgressShape
                            }
                            if (finalArrow != null) {
                                viewModel.commitNewShape(finalArrow, selectAfterCommit = true)
                            }
                        }

                        EditorTool.ERASER -> {
                            viewModel.commitErase()
                        }

                        EditorTool.TEXT -> {
                            if (movedDistance < 18f) {
                                latestTextPlacement(startWorld, false)
                            }
                        }

                        EditorTool.NOTE -> {
                            if (movedDistance < 18f) {
                                latestTextPlacement(startWorld, true)
                            }
                        }

                        EditorTool.HAND -> Unit
                    }
                }
            }
    ) {
        if (uiState.showGrid) {
            CanvasRenderer.drawDotGrid(
                drawScope = this,
                cameraOffset = uiState.cameraOffset,
                zoom = uiState.zoom,
                isDarkCanvas = uiState.isDarkCanvas
            )
        }

        CanvasRenderer.drawWorldContent(
            drawScope = this,
            shapes = uiState.shapes,
            inProgressShape = uiState.inProgressShape,
            selectedShapeId = uiState.selectedShapeId,
            eraserHighlightedIds = uiState.eraserHighlightedIds,
            cameraOffset = uiState.cameraOffset,
            zoom = uiState.zoom,
            isDarkCanvas = uiState.isDarkCanvas,
            textMeasurer = textMeasurer
        )
    }
}

private fun screenToWorld(screen: Offset, cameraOffset: Offset, zoom: Float): Vec2 = Vec2(
    x = (screen.x - cameraOffset.x) / zoom,
    y = (screen.y - cameraOffset.y) / zoom
)
