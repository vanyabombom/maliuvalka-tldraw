package com.example.newproj.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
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
import com.example.newproj.model.WorldBounds
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object CanvasExporter {

    fun renderBitmap(
        shapes: List<CanvasShape>,
        isDarkCanvas: Boolean,
        includeGrid: Boolean
    ): Bitmap {
        val bounds = ShapeGeometry.combinedBounds(shapes) ?: WorldBounds(-400f, -300f, 400f, 300f)
        val margin = 80f
        val padded = bounds.padded(margin)
        val scale = min(2.0f, 1800f / max(padded.width, padded.height).coerceAtLeast(300f))
        val bmpW = (padded.width * scale).toInt().coerceIn(600, 2400)
        val bmpH = (padded.height * scale).toInt().coerceIn(600, 2400)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (isDarkCanvas) Color.parseColor("#111216") else Color.parseColor("#F9FAFB"))

        canvas.save()
        canvas.scale(scale, scale)
        canvas.translate(-padded.left, -padded.top)

        if (includeGrid) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDarkCanvas) Color.parseColor("#333640") else Color.parseColor("#D0D5DD")
                style = Paint.Style.FILL
            }
            var gx = (padded.left / 28f).toInt() * 28f
            while (gx <= padded.right) {
                var gy = (padded.top / 28f).toInt() * 28f
                while (gy <= padded.bottom) {
                    canvas.drawCircle(gx, gy, 1.5f, dotPaint)
                    gy += 28f
                }
                gx += 28f
            }
        }

        shapes.forEach { shape ->
            drawNativeShape(canvas, shape, isDarkCanvas)
        }

        canvas.restore()
        return bitmap
    }

    fun savePngToGallery(
        context: Context,
        shapes: List<CanvasShape>,
        isDarkCanvas: Boolean,
        includeGrid: Boolean
    ): Boolean {
        val bitmap = renderBitmap(shapes, isDarkCanvas, includeGrid)
        return try {
            val fileName = "maliuvalka_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Maliuvalka")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            bitmap.recycle()
        }
    }

    fun createShareablePngUri(
        context: Context,
        shapes: List<CanvasShape>,
        isDarkCanvas: Boolean,
        includeGrid: Boolean
    ): Uri? {
        val bitmap = renderBitmap(shapes, isDarkCanvas, includeGrid)
        return try {
            val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "maliuvalka_share.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawNativeShape(canvas: Canvas, shape: CanvasShape, isDarkCanvas: Boolean) {
        val baseColorInt = if (isDarkCanvas && shape.colorHex == 0xFF1E1E24L) {
            Color.parseColor("#F3F4F6")
        } else {
            shape.colorHex.toInt()
        }
        val strokePx = shape.strokeSize.widthPx
        val dash = when (shape.dashStyle) {
            DashStyle.SOLID -> null
            DashStyle.DASHED -> DashPathEffect(floatArrayOf(strokePx * 2.6f, strokePx * 1.8f), 0f)
            DashStyle.DOTTED -> DashPathEffect(floatArrayOf(strokePx * 0.4f, strokePx * 1.9f), 0f)
        }

        when (shape) {
            is FreehandShape -> {
                if (shape.points.isEmpty()) return
                val alphaFactor = if (shape.isHighlighter) 0.36f * shape.opacity else shape.opacity
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseColorInt, alphaFactor)
                    style = Paint.Style.STROKE
                    strokeWidth = if (shape.isHighlighter) strokePx * 2.8f else strokePx
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    if (!shape.isHighlighter) pathEffect = dash
                }
                val path = Path()
                path.moveTo(shape.points.first().x, shape.points.first().y)
                if (shape.points.size == 1) {
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(shape.points.first().x, shape.points.first().y, paint.strokeWidth * 0.5f, paint)
                } else {
                    for (i in 1 until shape.points.lastIndex) {
                        val prev = shape.points[i]
                        val next = shape.points[i + 1]
                        path.quadTo(prev.x, prev.y, (prev.x + next.x) * 0.5f, (prev.y + next.y) * 0.5f)
                    }
                    path.lineTo(shape.points.last().x, shape.points.last().y)
                    canvas.drawPath(path, paint)
                }
            }

            is GeoShape -> {
                val b = ShapeGeometry.boundsOf(shape)
                val path = Path()
                when (shape.kind) {
                    GeoKind.RECTANGLE -> {
                        val r = min(14f, min(b.width, b.height) * 0.16f)
                        path.addRoundRect(RectF(b.left, b.top, b.right, b.bottom), r, r, Path.Direction.CW)
                    }
                    GeoKind.ELLIPSE -> path.addOval(RectF(b.left, b.top, b.right, b.bottom), Path.Direction.CW)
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
                        path.moveTo((b.left + b.right) * 0.5f, b.top)
                        path.lineTo(b.right, b.bottom)
                        path.lineTo(b.left, b.bottom)
                        path.close()
                    }
                    GeoKind.STAR -> {
                        val cx = (b.left + b.right) * 0.5f
                        val cy = (b.top + b.bottom) * 0.5f
                        val rxO = b.width * 0.5f
                        val ryO = b.height * 0.5f
                        for (i in 0 until 10) {
                            val angle = -PI / 2.0 + i * (PI / 5.0)
                            val rx = if (i % 2 == 0) rxO else rxO * 0.42f
                            val ry = if (i % 2 == 0) ryO else ryO * 0.42f
                            val px = cx + (rx * cos(angle)).toFloat()
                            val py = cy + (ry * sin(angle)).toFloat()
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                    }
                }

                if (shape.fillStyle != FillStyle.NONE) {
                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        val a = if (shape.fillStyle == FillStyle.SEMI) 0.16f * shape.opacity else shape.opacity
                        color = applyAlpha(baseColorInt, a)
                        style = Paint.Style.FILL
                    }
                    canvas.drawPath(path, fillPaint)
                }

                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseColorInt, shape.opacity)
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    pathEffect = dash
                }
                canvas.drawPath(path, strokePaint)

                if (shape.label.isNotBlank()) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (shape.fillStyle == FillStyle.SOLID) Color.WHITE else applyAlpha(baseColorInt, shape.opacity)
                        textSize = shape.strokeSize.textSizeSp * 0.85f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val layout = StaticLayout.Builder.obtain(
                        shape.label,
                        0,
                        shape.label.length,
                        tp,
                        max(40, (b.width - 20f).toInt())
                    ).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
                    canvas.save()
                    canvas.translate(b.left + 10f, b.top + (b.height - layout.height) * 0.5f)
                    layout.draw(canvas)
                    canvas.restore()
                }
            }

            is ArrowShape -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseColorInt, shape.opacity)
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    pathEffect = dash
                }
                canvas.drawLine(shape.start.x, shape.start.y, shape.end.x, shape.end.y, paint)
                if (shape.isArrow) {
                    paint.pathEffect = null
                    val angle = atan2(shape.end.y - shape.start.y, shape.end.x - shape.start.x)
                    val headLen = max(18f, strokePx * 3.2f)
                    val wing = 0.48f
                    val p = Path().apply {
                        moveTo(shape.end.x - headLen * cos(angle - wing), shape.end.y - headLen * sin(angle - wing))
                        lineTo(shape.end.x, shape.end.y)
                        lineTo(shape.end.x - headLen * cos(angle + wing), shape.end.y - headLen * sin(angle + wing))
                    }
                    canvas.drawPath(p, paint)
                }
            }

            is TextShape -> {
                if (shape.text.isBlank()) return
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(baseColorInt, shape.opacity)
                    textSize = shape.strokeSize.textSizeSp
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val layout = StaticLayout.Builder.obtain(shape.text, 0, shape.text.length, tp, 2000).build()
                canvas.save()
                canvas.translate(shape.x, shape.y)
                layout.draw(canvas)
                canvas.restore()
            }

            is StickyNoteShape -> {
                val bg = when (shape.colorHex) {
                    0xFFF59F00L -> Color.parseColor("#FFF3BF")
                    0xFF4263EBL -> Color.parseColor("#DBE4FF")
                    0xFF2F9E44L -> Color.parseColor("#D3F9D8")
                    0xFFE03131L -> Color.parseColor("#FFE3E3")
                    0xFF9C36B5L -> Color.parseColor("#F3D9FA")
                    0xFF1098ADL -> Color.parseColor("#C5F6FA")
                    0xFFE8590CL -> Color.parseColor("#FFE8CC")
                    0xFFD6336CL -> Color.parseColor("#FFDEEB")
                    else -> Color.parseColor("#FFF4D2")
                }
                val rect = RectF(shape.left, shape.top, shape.left + shape.width, shape.top + shape.height)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(bg, shape.opacity)
                    style = Paint.Style.FILL
                }
                canvas.drawRoundRect(rect, 14f, 14f, bgPaint)

                if (shape.text.isNotBlank()) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = applyAlpha(Color.parseColor("#1E1E24"), shape.opacity)
                        textSize = shape.strokeSize.textSizeSp * 0.78f
                    }
                    val layout = StaticLayout.Builder.obtain(
                        shape.text,
                        0,
                        shape.text.length,
                        tp,
                        max(40, (shape.width - 32f).toInt())
                    ).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
                    canvas.save()
                    canvas.translate(shape.left + 16f, shape.top + (shape.height - layout.height) * 0.5f)
                    layout.draw(canvas)
                    canvas.restore()
                }
            }
        }
    }

    private fun applyAlpha(colorInt: Int, alpha: Float): Int {
        val a = (Color.alpha(colorInt) * alpha).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))
    }
}
