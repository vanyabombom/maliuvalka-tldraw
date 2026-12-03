package com.example.newproj.state

import android.app.Application
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.newproj.export.CanvasExporter
import com.example.newproj.model.ActiveStyle
import com.example.newproj.model.ArrowShape
import com.example.newproj.model.CanvasShape
import com.example.newproj.model.DashStyle
import com.example.newproj.model.EditorTool
import com.example.newproj.model.FillStyle
import com.example.newproj.model.FreehandShape
import com.example.newproj.model.GeoKind
import com.example.newproj.model.GeoShape
import com.example.newproj.model.ResizeCorner
import com.example.newproj.model.ShapeGeometry
import com.example.newproj.model.StickyNoteShape
import com.example.newproj.model.StrokeSize
import com.example.newproj.model.TextShape
import com.example.newproj.model.Vec2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val shapes: List<CanvasShape> = emptyList(),
    val activeTool: EditorTool = EditorTool.DRAW,
    val activeGeoKind: GeoKind = GeoKind.RECTANGLE,
    val activeStyle: ActiveStyle = ActiveStyle(),
    val selectedShapeId: String? = null,
    val cameraOffset: Offset = Offset.Zero,
    val zoom: Float = 1f,
    val showGrid: Boolean = true,
    val isDarkCanvas: Boolean = false,
    val isStylePanelOpen: Boolean = false,
    val inProgressShape: CanvasShape? = null,
    val eraserHighlightedIds: Set<String> = emptySet(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val snackbarMessage: String? = null,
    val shareImageUri: Uri? = null
) {
    val selectedShape: CanvasShape?
        get() = shapes.firstOrNull { it.id == selectedShapeId }
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<List<CanvasShape>>()
    private val redoStack = ArrayDeque<List<CanvasShape>>()
    private var preDragSnapshot: List<CanvasShape>? = null

    init {
        val loaded = CanvasPersistence.load(application)
        _uiState.update {
            it.copy(
                shapes = loaded.shapes,
                cameraOffset = Offset(loaded.cameraX, loaded.cameraY),
                zoom = loaded.zoom,
                showGrid = loaded.showGrid,
                isDarkCanvas = loaded.isDarkCanvas
            )
        }
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update {
            it.copy(
                activeTool = tool,
                selectedShapeId = if (tool == EditorTool.SELECT) it.selectedShapeId else null
            )
        }
    }

    fun selectGeoKind(kind: GeoKind) {
        _uiState.update {
            it.copy(
                activeTool = EditorTool.GEO,
                activeGeoKind = kind,
                selectedShapeId = null
            )
        }
    }

    fun toggleStylePanel() {
        _uiState.update { it.copy(isStylePanelOpen = !it.isStylePanelOpen) }
    }

    fun closeStylePanel() {
        _uiState.update { it.copy(isStylePanelOpen = false) }
    }

    fun updateStyle(
        colorHex: Long? = null,
        strokeSize: StrokeSize? = null,
        fillStyle: FillStyle? = null,
        dashStyle: DashStyle? = null,
        opacity: Float? = null
    ) {
        val current = _uiState.value
        val nextStyle = current.activeStyle.copy(
            colorHex = colorHex ?: current.activeStyle.colorHex,
            strokeSize = strokeSize ?: current.activeStyle.strokeSize,
            fillStyle = fillStyle ?: current.activeStyle.fillStyle,
            dashStyle = dashStyle ?: current.activeStyle.dashStyle,
            opacity = opacity ?: current.activeStyle.opacity
        )

        val selectedId = current.selectedShapeId
        if (selectedId != null && current.shapes.any { it.id == selectedId }) {
            pushUndo(current.shapes)
            val updatedShapes = current.shapes.map { shape ->
                if (shape.id == selectedId) {
                    ShapeGeometry.applyStyle(shape, colorHex, strokeSize, fillStyle, dashStyle, opacity)
                } else {
                    shape
                }
            }
            _uiState.update {
                it.copy(
                    activeStyle = nextStyle,
                    shapes = updatedShapes,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            }
            persistAsync()
        } else {
            _uiState.update { it.copy(activeStyle = nextStyle) }
        }
    }

    fun panAndZoom(panDeltaScreen: Offset, zoomFactor: Float, centroidScreen: Offset) {
        _uiState.update { state ->
            val oldZoom = state.zoom
            val newZoom = (oldZoom * zoomFactor).coerceIn(0.25f, 4.0f)
            val appliedFactor = newZoom / oldZoom

            // Keep the world point under centroid stationary while zooming, plus screen pan
            val newCamera = Offset(
                x = centroidScreen.x - (centroidScreen.x - state.cameraOffset.x) * appliedFactor + panDeltaScreen.x,
                y = centroidScreen.y - (centroidScreen.y - state.cameraOffset.y) * appliedFactor + panDeltaScreen.y
            )
            state.copy(cameraOffset = newCamera, zoom = newZoom)
        }
    }

    fun panBy(deltaScreen: Offset) {
        _uiState.update { state ->
            state.copy(cameraOffset = state.cameraOffset + deltaScreen)
        }
    }

    fun zoomByStep(factor: Float, viewportCenter: Offset) {
        panAndZoom(Offset.Zero, factor, viewportCenter)
        persistAsync()
    }

    fun resetCamera(viewportCenter: Offset) {
        _uiState.update {
            it.copy(cameraOffset = viewportCenter, zoom = 1f)
        }
        persistAsync()
    }

    fun zoomToFit(viewportWidth: Float, viewportHeight: Float) {
        val bounds = ShapeGeometry.combinedBounds(_uiState.value.shapes)
        if (bounds == null) {
            resetCamera(Offset(viewportWidth * 0.5f, viewportHeight * 0.5f))
            return
        }
        val pad = 200f
        val fitZoom = minOf(
            (viewportWidth - pad) / bounds.width,
            (viewportHeight - pad * 1.4f) / bounds.height
        ).coerceIn(0.3f, 1.45f)
        val center = bounds.center
        _uiState.update {
            it.copy(
                zoom = fitZoom,
                cameraOffset = Offset(
                    x = viewportWidth * 0.5f - center.x * fitZoom,
                    y = viewportHeight * 0.5f - center.y * fitZoom
                )
            )
        }
        persistAsync()
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
        persistAsync()
    }

    fun toggleDarkCanvas() {
        _uiState.update { it.copy(isDarkCanvas = !it.isDarkCanvas) }
        persistAsync()
    }

    fun setInProgressShape(shape: CanvasShape?) {
        _uiState.update { it.copy(inProgressShape = shape) }
    }

    fun commitNewShape(shape: CanvasShape, selectAfterCommit: Boolean = false) {
        val current = _uiState.value
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = current.shapes + shape,
                inProgressShape = null,
                selectedShapeId = if (selectAfterCommit) shape.id else it.selectedShapeId,
                activeTool = if (selectAfterCommit && it.activeTool in listOf(
                        EditorTool.GEO,
                        EditorTool.ARROW,
                        EditorTool.LINE,
                        EditorTool.NOTE
                    )
                ) it.activeTool else it.activeTool,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        persistAsync()
    }

    fun addTextShape(worldPos: Vec2, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val style = _uiState.value.activeStyle
        commitNewShape(
            TextShape(
                colorHex = style.colorHex,
                strokeSize = style.strokeSize,
                opacity = style.opacity,
                x = worldPos.x,
                y = worldPos.y,
                text = trimmed
            ),
            selectAfterCommit = true
        )
        _uiState.update { it.copy(activeTool = EditorTool.SELECT) }
    }

    fun addStickyNote(worldPos: Vec2, text: String) {
        val style = _uiState.value.activeStyle
        val noteColor = if (style.colorHex == 0xFF1E1E24L) 0xFFF59F00L else style.colorHex
        commitNewShape(
            StickyNoteShape(
                colorHex = noteColor,
                strokeSize = style.strokeSize,
                opacity = style.opacity,
                left = worldPos.x - 110f,
                top = worldPos.y - 100f,
                text = text.trim()
            ),
            selectAfterCommit = true
        )
        _uiState.update { it.copy(activeTool = EditorTool.SELECT) }
    }

    fun updateShapeText(shapeId: String, newText: String) {
        val current = _uiState.value
        pushUndo(current.shapes)
        val updated = current.shapes.map { shape ->
            when {
                shape.id == shapeId && shape is TextShape -> shape.copy(text = newText.trim())
                shape.id == shapeId && shape is StickyNoteShape -> shape.copy(text = newText.trim())
                shape.id == shapeId && shape is GeoShape -> shape.copy(label = newText.trim())
                else -> shape
            }
        }
        _uiState.update {
            it.copy(
                shapes = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        persistAsync()
    }

    fun selectAt(worldX: Float, worldY: Float, toleranceWorld: Float): String? {
        val hit = _uiState.value.shapes.asReversed().firstOrNull { shape ->
            ShapeGeometry.hitTest(shape, worldX, worldY, toleranceWorld)
        }
        _uiState.update { it.copy(selectedShapeId = hit?.id) }
        return hit?.id
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedShapeId = null) }
    }

    fun beginSelectionTransform() {
        if (preDragSnapshot == null) {
            preDragSnapshot = _uiState.value.shapes
        }
    }

    fun moveSelectedBy(dxWorld: Float, dyWorld: Float) {
        val selectedId = _uiState.value.selectedShapeId ?: return
        _uiState.update { state ->
            state.copy(
                shapes = state.shapes.map { shape ->
                    if (shape.id == selectedId) ShapeGeometry.translate(shape, dxWorld, dyWorld)
                    else shape
                }
            )
        }
    }

    fun resizeSelectedCorner(corner: ResizeCorner, newWorldX: Float, newWorldY: Float) {
        val selectedId = _uiState.value.selectedShapeId ?: return
        _uiState.update { state ->
            state.copy(
                shapes = state.shapes.map { shape ->
                    if (shape.id == selectedId) {
                        ShapeGeometry.resizeByCorner(shape, corner, newWorldX, newWorldY)
                    } else {
                        shape
                    }
                }
            )
        }
    }

    fun endSelectionTransform() {
        val snapshot = preDragSnapshot
        preDragSnapshot = null
        if (snapshot != null && snapshot != _uiState.value.shapes) {
            pushUndo(snapshot)
            _uiState.update {
                it.copy(
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            }
            persistAsync()
        }
    }

    fun markEraserAt(worldX: Float, worldY: Float, toleranceWorld: Float) {
        val hits = _uiState.value.shapes
            .filter { ShapeGeometry.hitTest(it, worldX, worldY, toleranceWorld) }
            .map { it.id }
        if (hits.isNotEmpty()) {
            _uiState.update { it.copy(eraserHighlightedIds = it.eraserHighlightedIds + hits) }
        }
    }

    fun commitErase() {
        val ids = _uiState.value.eraserHighlightedIds
        if (ids.isEmpty()) return
        val current = _uiState.value
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = current.shapes.filterNot { shape -> shape.id in ids },
                eraserHighlightedIds = emptySet(),
                selectedShapeId = if (current.selectedShapeId in ids) null else current.selectedShapeId,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        persistAsync()
    }

    fun cancelErase() {
        _uiState.update { it.copy(eraserHighlightedIds = emptySet()) }
    }

    fun duplicateSelected() {
        val current = _uiState.value
        val selected = current.selectedShape ?: return
        val copy = ShapeGeometry.duplicate(selected)
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = current.shapes + copy,
                selectedShapeId = copy.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                snackbarMessage = "Елемент дубльовано"
            )
        }
        persistAsync()
    }

    fun bringSelectedToFront() {
        val current = _uiState.value
        val selected = current.selectedShape ?: return
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = current.shapes.filterNot { s -> s.id == selected.id } + selected,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        persistAsync()
    }

    fun sendSelectedToBack() {
        val current = _uiState.value
        val selected = current.selectedShape ?: return
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = listOf(selected) + current.shapes.filterNot { s -> s.id == selected.id },
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        persistAsync()
    }

    fun deleteSelected() {
        val current = _uiState.value
        val selectedId = current.selectedShapeId ?: return
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = current.shapes.filterNot { it.id == selectedId },
                selectedShapeId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                snackbarMessage = "Елемент видалено"
            )
        }
        persistAsync()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value
        redoStack.addLast(current.shapes)
        val previous = undoStack.removeLast()
        _uiState.update {
            it.copy(
                shapes = previous,
                selectedShapeId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        persistAsync()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value
        undoStack.addLast(current.shapes)
        val next = redoStack.removeLast()
        _uiState.update {
            it.copy(
                shapes = next,
                selectedShapeId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        persistAsync()
    }

    fun clearCanvas() {
        val current = _uiState.value
        if (current.shapes.isEmpty()) return
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = emptyList(),
                selectedShapeId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                snackbarMessage = "Полотно очищено"
            )
        }
        persistAsync()
    }

    fun loadStarterTemplate() {
        val current = _uiState.value
        pushUndo(current.shapes)
        _uiState.update {
            it.copy(
                shapes = CanvasPersistence.createStarterCanvas(),
                selectedShapeId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                snackbarMessage = "Завантажено демонстраційний ескіз"
            )
        }
        persistAsync()
    }

    fun exportToGallery() {
        val snapshot = _uiState.value
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                CanvasExporter.savePngToGallery(
                    context = getApplication(),
                    shapes = snapshot.shapes,
                    isDarkCanvas = snapshot.isDarkCanvas,
                    includeGrid = snapshot.showGrid
                )
            }
            _uiState.update {
                it.copy(
                    snackbarMessage = if (saved) {
                        "Зображення збережено в Галерею (Pictures/Maliuvalka)"
                    } else {
                        "Помилка експорту зображення"
                    }
                )
            }
        }
    }

    fun exportForSharing() {
        val snapshot = _uiState.value
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                CanvasExporter.createShareablePngUri(
                    context = getApplication(),
                    shapes = snapshot.shapes,
                    isDarkCanvas = snapshot.isDarkCanvas,
                    includeGrid = snapshot.showGrid
                )
            }
            _uiState.update {
                if (uri != null) {
                    it.copy(shareImageUri = uri)
                } else {
                    it.copy(snackbarMessage = "Не вдалося підготувати PNG для надсилання")
                }
            }
        }
    }

    fun clearShareUri() {
        _uiState.update { it.copy(shareImageUri = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun pushUndo(snapshot: List<CanvasShape>) {
        if (undoStack.size >= 40) {
            undoStack.removeFirst()
        }
        undoStack.addLast(snapshot)
        redoStack.clear()
    }

    private fun persistAsync() {
        val s = _uiState.value
        val persisted = PersistedCanvas(
            shapes = s.shapes,
            cameraX = s.cameraOffset.x,
            cameraY = s.cameraOffset.y,
            zoom = s.zoom,
            showGrid = s.showGrid,
            isDarkCanvas = s.isDarkCanvas
        )
        viewModelScope.launch(Dispatchers.IO) {
            CanvasPersistence.save(getApplication(), persisted)
        }
    }
}
