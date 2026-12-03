package com.example.newproj.model

import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object ShapeGeometry {

    fun boundsOf(shape: CanvasShape): WorldBounds = when (shape) {
        is FreehandShape -> {
            if (shape.points.isEmpty()) {
                WorldBounds(0f, 0f, 1f, 1f)
            } else {
                var minX = Float.POSITIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY
                var maxX = Float.NEGATIVE_INFINITY
                var maxY = Float.NEGATIVE_INFINITY
                shape.points.forEach { p ->
                    if (p.x < minX) minX = p.x
                    if (p.y < minY) minY = p.y
                    if (p.x > maxX) maxX = p.x
                    if (p.y > maxY) maxY = p.y
                }
                val pad = shape.strokeSize.widthPx * (if (shape.isHighlighter) 1.5f else 0.7f)
                WorldBounds(minX - pad, minY - pad, maxX + pad, maxY + pad)
            }
        }
        is GeoShape -> WorldBounds(
            left = min(shape.left, shape.right),
            top = min(shape.top, shape.bottom),
            right = max(shape.left, shape.right),
            bottom = max(shape.top, shape.bottom)
        )
        is ArrowShape -> WorldBounds(
            left = min(shape.start.x, shape.end.x),
            top = min(shape.start.y, shape.end.y),
            right = max(shape.start.x, shape.end.x),
            bottom = max(shape.start.y, shape.end.y)
        ).padded(12f)
        is TextShape -> {
            val lines = shape.text.split('\n')
            val maxChars = lines.maxOfOrNull { it.length } ?: 1
            val lineHeight = shape.strokeSize.textSizeSp * 1.35f
            val estWidth = max(60f, maxChars * shape.strokeSize.textSizeSp * 0.62f)
            val estHeight = max(lineHeight, lines.size * lineHeight)
            WorldBounds(
                left = shape.x,
                top = shape.y,
                right = shape.x + estWidth,
                bottom = shape.y + estHeight
            )
        }
        is StickyNoteShape -> WorldBounds(
            left = shape.left,
            top = shape.top,
            right = shape.left + shape.width,
            bottom = shape.top + shape.height
        )
    }

    fun combinedBounds(shapes: List<CanvasShape>): WorldBounds? {
        if (shapes.isEmpty()) return null
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        shapes.forEach { shape ->
            val b = boundsOf(shape)
            if (b.left < left) left = b.left
            if (b.top < top) top = b.top
            if (b.right > right) right = b.right
            if (b.bottom > bottom) bottom = b.bottom
        }
        return WorldBounds(left, top, right, bottom)
    }

    fun hitTest(shape: CanvasShape, worldX: Float, worldY: Float, tolerance: Float): Boolean {
        return when (shape) {
            is FreehandShape -> {
                if (shape.points.size == 1) {
                    val p = shape.points.first()
                    hypot(worldX - p.x, worldY - p.y) <= tolerance + shape.strokeSize.widthPx
                } else {
                    val threshold = tolerance + shape.strokeSize.widthPx * (if (shape.isHighlighter) 1.5f else 0.8f)
                    for (i in 0 until shape.points.lastIndex) {
                        if (distancePointToSegment(
                                worldX,
                                worldY,
                                shape.points[i],
                                shape.points[i + 1]
                            ) <= threshold
                        ) {
                            return true
                        }
                    }
                    false
                }
            }
            is ArrowShape -> {
                distancePointToSegment(worldX, worldY, shape.start, shape.end) <=
                    tolerance + shape.strokeSize.widthPx + 8f
            }
            is GeoShape, is TextShape, is StickyNoteShape -> {
                boundsOf(shape).contains(worldX, worldY, tolerance)
            }
        }
    }

    fun translate(shape: CanvasShape, dx: Float, dy: Float): CanvasShape = when (shape) {
        is FreehandShape -> shape.copy(
            points = shape.points.map { Vec2(it.x + dx, it.y + dy) }
        )
        is GeoShape -> shape.copy(
            left = shape.left + dx,
            top = shape.top + dy,
            right = shape.right + dx,
            bottom = shape.bottom + dy
        )
        is ArrowShape -> shape.copy(
            start = Vec2(shape.start.x + dx, shape.start.y + dy),
            end = Vec2(shape.end.x + dx, shape.end.y + dy)
        )
        is TextShape -> shape.copy(x = shape.x + dx, y = shape.y + dy)
        is StickyNoteShape -> shape.copy(left = shape.left + dx, top = shape.top + dy)
    }

    fun resizeByCorner(
        shape: CanvasShape,
        corner: ResizeCorner,
        newWorldX: Float,
        newWorldY: Float
    ): CanvasShape {
        val minSize = 36f
        return when (shape) {
            is GeoShape -> {
                val b = boundsOf(shape)
                var l = b.left
                var t = b.top
                var r = b.right
                var bt = b.bottom
                when (corner) {
                    ResizeCorner.TOP_LEFT -> {
                        l = min(newWorldX, r - minSize)
                        t = min(newWorldY, bt - minSize)
                    }
                    ResizeCorner.TOP_RIGHT -> {
                        r = max(newWorldX, l + minSize)
                        t = min(newWorldY, bt - minSize)
                    }
                    ResizeCorner.BOTTOM_LEFT -> {
                        l = min(newWorldX, r - minSize)
                        bt = max(newWorldY, t + minSize)
                    }
                    ResizeCorner.BOTTOM_RIGHT -> {
                        r = max(newWorldX, l + minSize)
                        bt = max(newWorldY, t + minSize)
                    }
                }
                shape.copy(left = l, top = t, right = r, bottom = bt)
            }
            is StickyNoteShape -> {
                var l = shape.left
                var t = shape.top
                var r = shape.left + shape.width
                var bt = shape.top + shape.height
                when (corner) {
                    ResizeCorner.TOP_LEFT -> {
                        l = min(newWorldX, r - 120f)
                        t = min(newWorldY, bt - 120f)
                    }
                    ResizeCorner.TOP_RIGHT -> {
                        r = max(newWorldX, l + 120f)
                        t = min(newWorldY, bt - 120f)
                    }
                    ResizeCorner.BOTTOM_LEFT -> {
                        l = min(newWorldX, r - 120f)
                        bt = max(newWorldY, t + 120f)
                    }
                    ResizeCorner.BOTTOM_RIGHT -> {
                        r = max(newWorldX, l + 120f)
                        bt = max(newWorldY, t + 120f)
                    }
                }
                shape.copy(left = l, top = t, width = r - l, height = bt - t)
            }
            is ArrowShape -> {
                when (corner) {
                    ResizeCorner.TOP_LEFT, ResizeCorner.BOTTOM_LEFT ->
                        shape.copy(start = Vec2(newWorldX, newWorldY))
                    ResizeCorner.TOP_RIGHT, ResizeCorner.BOTTOM_RIGHT ->
                        shape.copy(end = Vec2(newWorldX, newWorldY))
                }
            }
            is FreehandShape -> {
                val b = boundsOf(shape)
                val oldW = b.width
                val oldH = b.height
                var newL = b.left
                var newT = b.top
                var newR = b.right
                var newB = b.bottom
                when (corner) {
                    ResizeCorner.TOP_LEFT -> {
                        newL = min(newWorldX, newR - minSize)
                        newT = min(newWorldY, newB - minSize)
                    }
                    ResizeCorner.TOP_RIGHT -> {
                        newR = max(newWorldX, newL + minSize)
                        newT = min(newWorldY, newB - minSize)
                    }
                    ResizeCorner.BOTTOM_LEFT -> {
                        newL = min(newWorldX, newR - minSize)
                        newB = max(newWorldY, newT + minSize)
                    }
                    ResizeCorner.BOTTOM_RIGHT -> {
                        newR = max(newWorldX, newL + minSize)
                        newB = max(newWorldY, newT + minSize)
                    }
                }
                val sx = (newR - newL) / oldW
                val sy = (newB - newT) / oldH
                shape.copy(
                    points = shape.points.map { p ->
                        Vec2(
                            x = newL + (p.x - b.left) * sx,
                            y = newT + (p.y - b.top) * sy
                        )
                    }
                )
            }
            is TextShape -> {
                val b = boundsOf(shape)
                val nextSize = when (corner) {
                    ResizeCorner.BOTTOM_RIGHT, ResizeCorner.TOP_RIGHT -> {
                        val ratio = ((newWorldX - b.left) / b.width).coerceIn(0.6f, 2.2f)
                        when {
                            ratio < 0.78f -> StrokeSize.S
                            ratio < 1.15f -> StrokeSize.M
                            ratio < 1.5f -> StrokeSize.L
                            else -> StrokeSize.XL
                        }
                    }
                    else -> shape.strokeSize
                }
                shape.copy(strokeSize = nextSize)
            }
        }
    }

    fun duplicate(shape: CanvasShape, offset: Float = 36f): CanvasShape {
        val newId = UUID.randomUUID().toString()
        val shifted = translate(shape, offset, offset)
        return when (shifted) {
            is FreehandShape -> shifted.copy(id = newId)
            is GeoShape -> shifted.copy(id = newId)
            is ArrowShape -> shifted.copy(id = newId)
            is TextShape -> shifted.copy(id = newId)
            is StickyNoteShape -> shifted.copy(id = newId)
        }
    }

    fun applyStyle(
        shape: CanvasShape,
        colorHex: Long? = null,
        strokeSize: StrokeSize? = null,
        fillStyle: FillStyle? = null,
        dashStyle: DashStyle? = null,
        opacity: Float? = null
    ): CanvasShape = when (shape) {
        is FreehandShape -> shape.copy(
            colorHex = colorHex ?: shape.colorHex,
            strokeSize = strokeSize ?: shape.strokeSize,
            dashStyle = dashStyle ?: shape.dashStyle,
            opacity = opacity ?: shape.opacity
        )
        is GeoShape -> shape.copy(
            colorHex = colorHex ?: shape.colorHex,
            strokeSize = strokeSize ?: shape.strokeSize,
            fillStyle = fillStyle ?: shape.fillStyle,
            dashStyle = dashStyle ?: shape.dashStyle,
            opacity = opacity ?: shape.opacity
        )
        is ArrowShape -> shape.copy(
            colorHex = colorHex ?: shape.colorHex,
            strokeSize = strokeSize ?: shape.strokeSize,
            dashStyle = dashStyle ?: shape.dashStyle,
            opacity = opacity ?: shape.opacity
        )
        is TextShape -> shape.copy(
            colorHex = colorHex ?: shape.colorHex,
            strokeSize = strokeSize ?: shape.strokeSize,
            opacity = opacity ?: shape.opacity
        )
        is StickyNoteShape -> shape.copy(
            colorHex = colorHex ?: shape.colorHex,
            strokeSize = strokeSize ?: shape.strokeSize,
            opacity = opacity ?: shape.opacity
        )
    }

    fun hitTestCorner(
        bounds: WorldBounds,
        worldX: Float,
        worldY: Float,
        handleRadiusWorld: Float
    ): ResizeCorner? {
        val corners = listOf(
            ResizeCorner.TOP_LEFT to Vec2(bounds.left, bounds.top),
            ResizeCorner.TOP_RIGHT to Vec2(bounds.right, bounds.top),
            ResizeCorner.BOTTOM_LEFT to Vec2(bounds.left, bounds.bottom),
            ResizeCorner.BOTTOM_RIGHT to Vec2(bounds.right, bounds.bottom)
        )
        return corners.firstOrNull { (_, pos) ->
            hypot(worldX - pos.x, worldY - pos.y) <= handleRadiusWorld
        }?.first
    }

    fun distancePointToSegment(px: Float, py: Float, a: Vec2, b: Vec2): Float {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val wx = px - a.x
        val wy = py - a.y
        val lenSq = vx * vx + vy * vy
        if (lenSq <= 0.0001f) return hypot(px - a.x, py - a.y)
        val t = ((wx * vx + wy * vy) / lenSq).coerceIn(0f, 1f)
        val projX = a.x + t * vx
        val projY = a.y + t * vy
        return hypot(px - projX, py - projY)
    }
}
