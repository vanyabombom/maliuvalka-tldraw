package com.example.newproj.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.example.newproj.model.ArrowShape
import com.example.newproj.model.CanvasShape
import com.example.newproj.model.DashStyle
import com.example.newproj.model.FillStyle
import com.example.newproj.model.FreehandShape
import com.example.newproj.model.GeoKind
import com.example.newproj.model.GeoShape
import com.example.newproj.model.ShapeGeometry
import com.example.newproj.model.StickyNoteShape
import com.example.newproj.model.TextShape
import com.example.newproj.model.TldrawPalette
import com.example.newproj.model.WorldBounds
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object CanvasRenderer {

    fun drawDotGrid(
        drawScope: DrawScope,
        cameraOffset: Offset,
        zoom: Float,
        isDarkCanvas: Boolean
    ) {
        val stepWorld = when {
            zoom < 0.45f -> 96f
            zoom < 0.9f -> 48f
            else -> 28f
        }
        val minWorldX = -cameraOffset.x / zoom
        val minWorldY = -cameraOffset.y / zoom
        val maxWorldX = (drawScope.size.width - cameraOffset.x) / zoom
        val maxWorldY = (drawScope.size.height - cameraOffset.y) / zoom

        val startX = floor(minWorldX / stepWorld) * stepWorld
        val startY = floor(minWorldY / stepWorld) * stepWorld

        val dotColor = if (isDarkCanvas) Color(0xFF333640) else Color(0xFFD0D5DD)
        val dotRadius = (1.5f * zoom).coerceIn(1.0f, 3.0f)

        var wx = startX
        while (wx <= maxWorldX) {
            val sx = wx * zoom + cameraOffset.x
            var wy = startY
            while (wy <= maxWorldY) {
                val sy = wy * zoom + cameraOffset.y
                drawScope.drawCircle(
                    color = dotColor,
                    radius = dotRadius,
                    center = Offset(sx, sy)
                )
                wy += stepWorld
            }
            wx += stepWorld
        }
    }

    fun drawWorldContent(
        drawScope: DrawScope,
        shapes: List<CanvasShape>,
        inProgressShape: CanvasShape?,
        selectedShapeId: String?,
        eraserHighlightedIds: Set<String>,
        cameraOffset: Offset,
        zoom: Float,
        isDarkCanvas: Boolean,
        textMeasurer: TextMeasurer
    ) {
        drawScope.withTransform({
            translate(left = cameraOffset.x, top = cameraOffset.y)
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
        }) {
            shapes.forEach { shape ->
                val isErasing = shape.id in eraserHighlightedIds
                drawSingleShape(
                    drawScope = this,
                    shape = shape,
                    isDarkCanvas = isDarkCanvas,
                    textMeasurer = textMeasurer,
                    alphaMultiplier = if (isErasing) 0.28f else 1f
                )
            }

            if (inProgressShape != null) {
                drawSingleShape(
                    drawScope = this,
                    shape = inProgressShape,
                    isDarkCanvas = isDarkCanvas,
                    textMeasurer = textMeasurer,
                    alphaMultiplier = 0.88f
                )
            }

            val selected = shapes.firstOrNull { it.id == selectedShapeId }
            if (selected != null) {
                drawSelectionBox(
                    drawScope = this,
                    bounds = ShapeGeometry.boundsOf(selected),
                    zoom = zoom,
                    isDarkCanvas = isDarkCanvas
                )
            }
        }
    }

    private fun drawSingleShape(
        drawScope: DrawScope,
        shape: CanvasShape,
        isDarkCanvas: Boolean,
        textMeasurer: TextMeasurer,
        alphaMultiplier: Float
    ) {
        val baseColor = adaptInkColor(shape.colorHex, isDarkCanvas)
        val effectiveAlpha = (shape.opacity * alphaMultiplier).coerceIn(0f, 1f)
        val strokePx = shape.strokeSize.widthPx
        val pathEffect = buildDashEffect(shape.dashStyle, strokePx)

        when (shape) {
            is FreehandShape -> {
                if (shape.points.isEmpty()) return
                val color = if (shape.isHighlighter) {
                    baseColor.copy(alpha = 0.36f * effectiveAlpha)
                } else {
                    baseColor.copy(alpha = effectiveAlpha)
                }
                val width = if (shape.isHighlighter) strokePx * 2.8f else strokePx

                if (shape.points.size == 1) {
                    drawScope.drawCircle(
                        color = color,
                        radius = width * 0.5f,
                        center = shape.points.first().toOffset()
                    )
                } else {
                    val path = buildSmoothPath(shape.points.map { it.toOffset() })
                    drawScope.drawPath(
                        path = path,
                        color = color,
                        style = Stroke(
                            width = width,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = if (shape.isHighlighter) null else pathEffect
                        )
                    )
                }
            }

            is GeoShape -> {
                val b = ShapeGeometry.boundsOf(shape)
                val geoPath = buildGeoPath(shape.kind, b)

                when (shape.fillStyle) {
                    FillStyle.NONE -> Unit
                    FillStyle.SEMI -> {
                        drawScope.drawPath(
                            path = geoPath,
                            color = baseColor.copy(alpha = 0.16f * effectiveAlpha),
                            style = Fill
                        )
                    }
                    FillStyle.SOLID -> {
                        drawScope.drawPath(
                            path = geoPath,
                            color = baseColor.copy(alpha = effectiveAlpha),
                            style = Fill
                        )
                    }
                }

                drawScope.drawPath(
                    path = geoPath,
                    color = baseColor.copy(alpha = effectiveAlpha),
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = pathEffect
                    )
                )

                if (shape.label.isNotBlank()) {
                    val labelColor = if (shape.fillStyle == FillStyle.SOLID) {
                        Color.White
                    } else {
                        baseColor.copy(alpha = effectiveAlpha)
                    }
                    val labelWorldPx = shape.strokeSize.textSizeSp * 0.92f
                    val layout = textMeasurer.measure(
                        text = shape.label,
                        style = TextStyle(
                            color = labelColor,
                            fontSize = with(drawScope) { labelWorldPx.toSp() },
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        ),
                        constraints = Constraints(
                            maxWidth = max(40, (b.width - 24f).toInt())
                        )
                    )
                    drawScope.drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            x = b.left + (b.width - layout.size.width) * 0.5f,
                            y = b.top + (b.height - layout.size.height) * 0.5f
                        )
                    )
                }
            }

            is ArrowShape -> {
                val color = baseColor.copy(alpha = effectiveAlpha)
                val start = shape.start.toOffset()
                val end = shape.end.toOffset()
                drawScope.drawLine(
                    color = color,
                    start = start,
                    end = end,
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                    pathEffect = pathEffect
                )

                if (shape.isArrow) {
                    val angle = atan2(end.y - start.y, end.x - start.x)
                    val headLength = max(18f, strokePx * 3.2f)
                    val wingAngle = 0.48f // ~27.5 deg

                    val p1 = Offset(
                        x = end.x - headLength * cos(angle - wingAngle),
                        y = end.y - headLength * sin(angle - wingAngle)
                    )
                    val p2 = Offset(
                        x = end.x - headLength * cos(angle + wingAngle),
                        y = end.y - headLength * sin(angle + wingAngle)
                    )
                    val headPath = Path().apply {
                        moveTo(p1.x, p1.y)
                        lineTo(end.x, end.y)
                        lineTo(p2.x, p2.y)
                    }
                    drawScope.drawPath(
                        path = headPath,
                        color = color,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            is TextShape -> {
                if (shape.text.isBlank()) return
                val worldFontPx = shape.strokeSize.textSizeSp * 1.15f
                val layout = textMeasurer.measure(
                    text = shape.text,
                    style = TextStyle(
                        color = baseColor.copy(alpha = effectiveAlpha),
                        fontSize = with(drawScope) { worldFontPx.toSp() },
                        fontWeight = FontWeight.Bold
                    )
                )
                drawScope.drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(shape.x, shape.y)
                )
            }

            is StickyNoteShape -> {
                val noteBg = noteBackgroundColor(shape.colorHex)
                val corner = CornerRadius(14f, 14f)
                val topLeft = Offset(shape.left, shape.top)
                val size = Size(shape.width, shape.height)

                // Soft tldraw-style sticky shadow
                drawScope.drawRoundRect(
                    color = Color.Black.copy(alpha = 0.12f * effectiveAlpha),
                    topLeft = Offset(shape.left + 3f, shape.top + 8f),
                    size = size,
                    cornerRadius = corner
                )

                drawScope.drawRoundRect(
                    color = noteBg.copy(alpha = effectiveAlpha),
                    topLeft = topLeft,
                    size = size,
                    cornerRadius = corner
                )

                drawScope.drawRoundRect(
                    color = Color(shape.colorHex).copy(alpha = 0.35f * effectiveAlpha),
                    topLeft = topLeft,
                    size = size,
                    cornerRadius = corner,
                    style = Stroke(width = 2f)
                )

                if (shape.text.isNotBlank()) {
                    val textColor = Color(0xFF1E1E24).copy(alpha = effectiveAlpha)
                    val noteWorldPx = shape.strokeSize.textSizeSp * 0.84f
                    val layout = textMeasurer.measure(
                        text = shape.text,
                        style = TextStyle(
                            color = textColor,
                            fontSize = with(drawScope) { noteWorldPx.toSp() },
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        ),
                        constraints = Constraints(
                            maxWidth = max(40, (shape.width - 28f).toInt()),
                            maxHeight = max(40, (shape.height - 24f).toInt())
                        )
                    )
                    drawScope.drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            x = shape.left + (shape.width - layout.size.width) * 0.5f,
                            y = shape.top + (shape.height - layout.size.height) * 0.5f
                        )
                    )
                }
            }
        }
    }

    private fun drawSelectionBox(
        drawScope: DrawScope,
        bounds: WorldBounds,
        zoom: Float,
        isDarkCanvas: Boolean
    ) {
        val blue = Color(TldrawPalette.selectionBlue)
        val strokeWidth = 2f / zoom
        val handleRadius = 7.5f / zoom
        val padded = bounds.padded(6f / zoom)

        drawScope.drawRect(
            color = blue,
            topLeft = Offset(padded.left, padded.top),
            size = Size(padded.width, padded.height),
            style = Stroke(width = strokeWidth)
        )

        val corners = listOf(
            Offset(padded.left, padded.top),
            Offset(padded.right, padded.top),
            Offset(padded.left, padded.bottom),
            Offset(padded.right, padded.bottom)
        )
        val fill = if (isDarkCanvas) Color(0xFF18191D) else Color.White
        corners.forEach { corner ->
            drawScope.drawCircle(
                color = fill,
                radius = handleRadius,
                center = corner
            )
            drawScope.drawCircle(
                color = blue,
                radius = handleRadius,
                center = corner,
                style = Stroke(width = strokeWidth)
            )
        }
    }

    fun buildSmoothPath(points: List<Offset>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points.first().x, points.first().y)
        if (points.size == 2) {
            path.lineTo(points[1].x, points[1].y)
            return path
        }
        for (i in 1 until points.lastIndex) {
            val prev = points[i]
            val next = points[i + 1]
            val mid = Offset((prev.x + next.x) * 0.5f, (prev.y + next.y) * 0.5f)
            path.quadraticTo(prev.x, prev.y, mid.x, mid.y)
        }
        val last = points.last()
        path.lineTo(last.x, last.y)
        return path
    }

    fun buildGeoPath(kind: GeoKind, b: WorldBounds): Path {
        val path = Path()
        when (kind) {
            GeoKind.RECTANGLE -> {
                val r = min(14f, min(b.width, b.height) * 0.16f)
                path.addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = b.left,
                        top = b.top,
                        right = b.right,
                        bottom = b.bottom,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }
            GeoKind.ELLIPSE -> {
                path.addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = b.left,
                        top = b.top,
                        right = b.right,
                        bottom = b.bottom
                    )
                )
            }
            GeoKind.DIAMOND -> {
                val cx = (b.left + b.right) * 0.5f
                val cy = (b.top + b.bottom) * 0.5f
                path.moveTo(cx, b.top)
                path.lineTo(b.right, cy)
                path.lineTo(cx, b.bottom)
                path.lineTo(b.left, cy)
                path.close()
            }
            GeoKind.TRIANGLE -> {
                val cx = (b.left + b.right) * 0.5f
                path.moveTo(cx, b.top)
                path.lineTo(b.right, b.bottom)
                path.lineTo(b.left, b.bottom)
                path.close()
            }
            GeoKind.STAR -> {
                val cx = (b.left + b.right) * 0.5f
                val cy = (b.top + b.bottom) * 0.5f
                val rxOuter = b.width * 0.5f
                val ryOuter = b.height * 0.5f
                val rxInner = rxOuter * 0.42f
                val ryInner = ryOuter * 0.42f
                for (i in 0 until 10) {
                    val angle = -PI / 2.0 + i * (PI / 5.0)
                    val rx = if (i % 2 == 0) rxOuter else rxInner
                    val ry = if (i % 2 == 0) ryOuter else ryInner
                    val x = cx + (rx * cos(angle)).toFloat()
                    val y = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
        return path
    }

    private fun buildDashEffect(dashStyle: DashStyle, strokePx: Float): PathEffect? =
        when (dashStyle) {
            DashStyle.SOLID -> null
            DashStyle.DASHED -> PathEffect.dashPathEffect(
                floatArrayOf(strokePx * 2.6f, strokePx * 1.8f),
                0f
            )
            DashStyle.DOTTED -> PathEffect.dashPathEffect(
                floatArrayOf(strokePx * 0.4f, strokePx * 1.9f),
                0f
            )
        }

    fun adaptInkColor(colorHex: Long, isDarkCanvas: Boolean): Color {
        return if (isDarkCanvas && colorHex == 0xFF1E1E24L) {
            Color(0xFFF3F4F6)
        } else {
            Color(colorHex)
        }
    }

    fun noteBackgroundColor(accentHex: Long): Color = when (accentHex) {
        0xFFF59F00L -> Color(0xFFFFF3BF)
        0xFF4263EBL -> Color(0xFFDBE4FF)
        0xFF2F9E44L -> Color(0xFFD3F9D8)
        0xFFE03131L -> Color(0xFFFFE3E3)
        0xFF9C36B5L -> Color(0xFFF3D9FA)
        0xFF1098ADL -> Color(0xFFC5F6FA)
        0xFFE8590CL -> Color(0xFFFFE8CC)
        0xFFD6336CL -> Color(0xFFFFDEEB)
        else -> Color(0xFFFFF4D2)
    }
}
