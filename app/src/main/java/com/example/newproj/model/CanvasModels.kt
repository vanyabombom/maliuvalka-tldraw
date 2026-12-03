package com.example.newproj.model

import androidx.compose.ui.geometry.Offset
import java.util.UUID

enum class EditorTool(val labelUa: String) {
    SELECT("Вибір"),
    HAND("Рука"),
    DRAW("Олівець"),
    HIGHLIGHTER("Маркер"),
    ERASER("Гумка"),
    ARROW("Стрілка"),
    LINE("Лінія"),
    GEO("Фігура"),
    TEXT("Текст"),
    NOTE("Стікер")
}

enum class GeoKind(val labelUa: String) {
    RECTANGLE("Прямокутник"),
    ELLIPSE("Еліпс"),
    DIAMOND("Ромб"),
    TRIANGLE("Трикутник"),
    STAR("Зірка")
}

enum class StrokeSize(val shortLabel: String, val widthPx: Float, val textSizeSp: Float) {
    S("S", 3.5f, 18f),
    M("M", 6.5f, 24f),
    L("L", 11.5f, 34f),
    XL("XL", 19f, 48f)
}

enum class FillStyle(val labelUa: String) {
    NONE("Контур"),
    SEMI("Напівпрозора"),
    SOLID("Заливка")
}

enum class DashStyle(val labelUa: String) {
    SOLID("Суцільна"),
    DASHED("Пунктир"),
    DOTTED("Крапки")
}

enum class ResizeCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

object TldrawPalette {
    val swatches: List<Long> = listOf(
        0xFF1E1E24L, // Ink Black
        0xFF868E96L, // Slate
        0xFF9C36B5L, // Violet
        0xFF4263EBL, // Cobalt Blue
        0xFF1098ADL, // Cyan
        0xFF2F9E44L, // Green
        0xFFF59F00L, // Amber Yellow
        0xFFE8590CL, // Orange
        0xFFE03131L, // Red
        0xFFD6336CL  // Rose Pink
    )

    val selectionBlue: Long = 0xFF2F80EDL
}

data class Vec2(val x: Float, val y: Float) {
    fun toOffset(): Offset = Offset(x, y)
}

data class WorldBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val center: Vec2 get() = Vec2((left + right) * 0.5f, (top + bottom) * 0.5f)

    fun padded(pad: Float): WorldBounds = WorldBounds(
        left = left - pad,
        top = top - pad,
        right = right + pad,
        bottom = bottom + pad
    )

    fun contains(x: Float, y: Float, tolerance: Float = 0f): Boolean =
        x >= left - tolerance && x <= right + tolerance &&
            y >= top - tolerance && y <= bottom + tolerance
}

data class ActiveStyle(
    val colorHex: Long = TldrawPalette.swatches[0],
    val strokeSize: StrokeSize = StrokeSize.M,
    val fillStyle: FillStyle = FillStyle.SEMI,
    val dashStyle: DashStyle = DashStyle.SOLID,
    val opacity: Float = 1f
)

sealed interface CanvasShape {
    val id: String
    val colorHex: Long
    val strokeSize: StrokeSize
    val dashStyle: DashStyle
    val opacity: Float
}

data class FreehandShape(
    override val id: String = UUID.randomUUID().toString(),
    override val colorHex: Long,
    override val strokeSize: StrokeSize,
    override val dashStyle: DashStyle = DashStyle.SOLID,
    override val opacity: Float = 1f,
    val points: List<Vec2>,
    val isHighlighter: Boolean = false
) : CanvasShape

data class GeoShape(
    override val id: String = UUID.randomUUID().toString(),
    override val colorHex: Long,
    override val strokeSize: StrokeSize,
    override val dashStyle: DashStyle = DashStyle.SOLID,
    override val opacity: Float = 1f,
    val kind: GeoKind,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val fillStyle: FillStyle = FillStyle.SEMI,
    val label: String = ""
) : CanvasShape

data class ArrowShape(
    override val id: String = UUID.randomUUID().toString(),
    override val colorHex: Long,
    override val strokeSize: StrokeSize,
    override val dashStyle: DashStyle = DashStyle.SOLID,
    override val opacity: Float = 1f,
    val start: Vec2,
    val end: Vec2,
    val isArrow: Boolean = true
) : CanvasShape

data class TextShape(
    override val id: String = UUID.randomUUID().toString(),
    override val colorHex: Long,
    override val strokeSize: StrokeSize,
    override val dashStyle: DashStyle = DashStyle.SOLID,
    override val opacity: Float = 1f,
    val x: Float,
    val y: Float,
    val text: String
) : CanvasShape

data class StickyNoteShape(
    override val id: String = UUID.randomUUID().toString(),
    override val colorHex: Long,
    override val strokeSize: StrokeSize = StrokeSize.M,
    override val dashStyle: DashStyle = DashStyle.SOLID,
    override val opacity: Float = 1f,
    val left: Float,
    val top: Float,
    val width: Float = 220f,
    val height: Float = 210f,
    val text: String = ""
) : CanvasShape
