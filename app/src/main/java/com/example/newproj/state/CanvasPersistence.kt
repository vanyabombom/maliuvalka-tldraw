package com.example.newproj.state

import android.content.Context
import com.example.newproj.model.ArrowShape
import com.example.newproj.model.CanvasShape
import com.example.newproj.model.DashStyle
import com.example.newproj.model.FillStyle
import com.example.newproj.model.FreehandShape
import com.example.newproj.model.GeoKind
import com.example.newproj.model.GeoShape
import com.example.newproj.model.StickyNoteShape
import com.example.newproj.model.StrokeSize
import com.example.newproj.model.TextShape
import com.example.newproj.model.TldrawPalette
import com.example.newproj.model.Vec2
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class PersistedCanvas(
    val shapes: List<CanvasShape>,
    val cameraX: Float = 0f,
    val cameraY: Float = 0f,
    val zoom: Float = 1f,
    val showGrid: Boolean = true,
    val isDarkCanvas: Boolean = false
)

object CanvasPersistence {

    private const val FILE_NAME = "maliuvalka_canvas.json"

    fun load(context: Context): PersistedCanvas {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) {
            return PersistedCanvas(shapes = createStarterCanvas())
        }
        return runCatching {
            val root = JSONObject(file.readText())
            decodeDocument(root)
        }.getOrElse {
            PersistedCanvas(shapes = createStarterCanvas())
        }
    }

    fun save(context: Context, state: PersistedCanvas) {
        runCatching {
            val file = File(context.filesDir, FILE_NAME)
            file.writeText(encodeDocument(state).toString())
        }
    }

    fun encodeDocument(state: PersistedCanvas): JSONObject {
        val shapesArr = JSONArray()
        state.shapes.forEach { shape ->
            shapesArr.put(encodeShape(shape))
        }
        return JSONObject().apply {
            put("cameraX", state.cameraX.toDouble())
            put("cameraY", state.cameraY.toDouble())
            put("zoom", state.zoom.toDouble())
            put("showGrid", state.showGrid)
            put("isDarkCanvas", state.isDarkCanvas)
            put("shapes", shapesArr)
        }
    }

    fun decodeDocument(root: JSONObject): PersistedCanvas {
        val arr = root.optJSONArray("shapes") ?: JSONArray()
        val shapes = mutableListOf<CanvasShape>()
        for (i in 0 until arr.length()) {
            decodeShape(arr.getJSONObject(i))?.let { shapes.add(it) }
        }
        return PersistedCanvas(
            shapes = shapes,
            cameraX = root.optDouble("cameraX", 0.0).toFloat(),
            cameraY = root.optDouble("cameraY", 0.0).toFloat(),
            zoom = root.optDouble("zoom", 1.0).toFloat().coerceIn(0.25f, 4f),
            showGrid = root.optBoolean("showGrid", true),
            isDarkCanvas = root.optBoolean("isDarkCanvas", false)
        )
    }

    private fun encodeShape(shape: CanvasShape): JSONObject = JSONObject().apply {
        put("id", shape.id)
        put("colorHex", shape.colorHex)
        put("strokeSize", shape.strokeSize.name)
        put("dashStyle", shape.dashStyle.name)
        put("opacity", shape.opacity.toDouble())
        when (shape) {
            is FreehandShape -> {
                put("type", "freehand")
                put("isHighlighter", shape.isHighlighter)
                val pts = JSONArray()
                shape.points.forEach { p ->
                    pts.put(JSONObject().apply {
                        put("x", p.x.toDouble())
                        put("y", p.y.toDouble())
                    })
                }
                put("points", pts)
            }
            is GeoShape -> {
                put("type", "geo")
                put("kind", shape.kind.name)
                put("left", shape.left.toDouble())
                put("top", shape.top.toDouble())
                put("right", shape.right.toDouble())
                put("bottom", shape.bottom.toDouble())
                put("fillStyle", shape.fillStyle.name)
                put("label", shape.label)
            }
            is ArrowShape -> {
                put("type", "arrow")
                put("startX", shape.start.x.toDouble())
                put("startY", shape.start.y.toDouble())
                put("endX", shape.end.x.toDouble())
                put("endY", shape.end.y.toDouble())
                put("isArrow", shape.isArrow)
            }
            is TextShape -> {
                put("type", "text")
                put("x", shape.x.toDouble())
                put("y", shape.y.toDouble())
                put("text", shape.text)
            }
            is StickyNoteShape -> {
                put("type", "note")
                put("left", shape.left.toDouble())
                put("top", shape.top.toDouble())
                put("width", shape.width.toDouble())
                put("height", shape.height.toDouble())
                put("text", shape.text)
            }
        }
    }

    private fun decodeShape(obj: JSONObject): CanvasShape? {
        val id = obj.optString("id")
        val colorHex = obj.optLong("colorHex", TldrawPalette.swatches[0])
        val strokeSize = StrokeSize.entries.firstOrNull { it.name == obj.optString("strokeSize") } ?: StrokeSize.M
        val dashStyle = DashStyle.entries.firstOrNull { it.name == obj.optString("dashStyle") } ?: DashStyle.SOLID
        val opacity = obj.optDouble("opacity", 1.0).toFloat().coerceIn(0.1f, 1f)

        return when (obj.optString("type")) {
            "freehand" -> {
                val arr = obj.optJSONArray("points") ?: JSONArray()
                val pts = mutableListOf<Vec2>()
                for (i in 0 until arr.length()) {
                    val p = arr.getJSONObject(i)
                    pts.add(Vec2(p.getDouble("x").toFloat(), p.getDouble("y").toFloat()))
                }
                FreehandShape(
                    id = id,
                    colorHex = colorHex,
                    strokeSize = strokeSize,
                    dashStyle = dashStyle,
                    opacity = opacity,
                    points = pts,
                    isHighlighter = obj.optBoolean("isHighlighter", false)
                )
            }
            "geo" -> GeoShape(
                id = id,
                colorHex = colorHex,
                strokeSize = strokeSize,
                dashStyle = dashStyle,
                opacity = opacity,
                kind = GeoKind.entries.firstOrNull { it.name == obj.optString("kind") } ?: GeoKind.RECTANGLE,
                left = obj.optDouble("left").toFloat(),
                top = obj.optDouble("top").toFloat(),
                right = obj.optDouble("right").toFloat(),
                bottom = obj.optDouble("bottom").toFloat(),
                fillStyle = FillStyle.entries.firstOrNull { it.name == obj.optString("fillStyle") } ?: FillStyle.SEMI,
                label = obj.optString("label", "")
            )
            "arrow" -> ArrowShape(
                id = id,
                colorHex = colorHex,
                strokeSize = strokeSize,
                dashStyle = dashStyle,
                opacity = opacity,
                start = Vec2(obj.optDouble("startX").toFloat(), obj.optDouble("startY").toFloat()),
                end = Vec2(obj.optDouble("endX").toFloat(), obj.optDouble("endY").toFloat()),
                isArrow = obj.optBoolean("isArrow", true)
            )
            "text" -> TextShape(
                id = id,
                colorHex = colorHex,
                strokeSize = strokeSize,
                dashStyle = dashStyle,
                opacity = opacity,
                x = obj.optDouble("x").toFloat(),
                y = obj.optDouble("y").toFloat(),
                text = obj.optString("text", "")
            )
            "note" -> StickyNoteShape(
                id = id,
                colorHex = colorHex,
                strokeSize = strokeSize,
                dashStyle = dashStyle,
                opacity = opacity,
                left = obj.optDouble("left").toFloat(),
                top = obj.optDouble("top").toFloat(),
                width = obj.optDouble("width", 220.0).toFloat(),
                height = obj.optDouble("height", 210.0).toFloat(),
                text = obj.optString("text", "")
            )
            else -> null
        }
    }

    /**
     * Starter tldraw-style diagram showcasing freehand drawing, geo shapes,
     * arrows, text, and sticky notes right on first launch.
     */
    fun createStarterCanvas(): List<CanvasShape> {
        val wavePoints = (0..26).map { idx ->
            val t = idx / 26f
            Vec2(
                x = -240f + t * 480f,
                y = 265f + sin(t * PI * 3.0).toFloat() * 24f
            )
        }
        val spiralHighlight = (0..18).map { idx ->
            val a = idx * 0.25f
            Vec2(
                x = 185f + cos(a) * (18f + idx * 1.4f),
                y = -215f + sin(a) * (14f + idx * 1.1f)
            )
        }

        return listOf(
            GeoShape(
                id = "starter_rect",
                colorHex = 0xFF4263EBL,
                strokeSize = StrokeSize.M,
                fillStyle = FillStyle.SEMI,
                kind = GeoKind.RECTANGLE,
                left = -260f,
                top = -170f,
                right = 0f,
                bottom = -20f,
                label = "Ідея"
            ),
            GeoShape(
                id = "starter_ellipse",
                colorHex = 0xFF2F9E44L,
                strokeSize = StrokeSize.M,
                fillStyle = FillStyle.SEMI,
                kind = GeoKind.ELLIPSE,
                left = 75f,
                top = -170f,
                right = 275f,
                bottom = -20f,
                label = "Дизайн"
            ),
            ArrowShape(
                id = "starter_arrow_1",
                colorHex = 0xFF1E1E24L,
                strokeSize = StrokeSize.M,
                start = Vec2(10f, -95f),
                end = Vec2(65f, -95f),
                isArrow = true
            ),
            StickyNoteShape(
                id = "starter_note",
                colorHex = 0xFFF59F00L,
                left = -255f,
                top = 35f,
                width = 230f,
                height = 190f,
                text = "Малювалка\nяк у tldraw!\nМалюй, рухай, експортуй"
            ),
            GeoShape(
                id = "starter_diamond",
                colorHex = 0xFF9C36B5L,
                strokeSize = StrokeSize.M,
                fillStyle = FillStyle.SEMI,
                kind = GeoKind.DIAMOND,
                left = 85f,
                top = 45f,
                right = 265f,
                bottom = 205f,
                label = "Готово!"
            ),
            ArrowShape(
                id = "starter_arrow_2",
                colorHex = 0xFFE8590CL,
                strokeSize = StrokeSize.M,
                dashStyle = DashStyle.DASHED,
                start = Vec2(-15f, 130f),
                end = Vec2(75f, 130f),
                isArrow = true
            ),
            FreehandShape(
                id = "starter_highlight",
                colorHex = 0xFFF59F00L,
                strokeSize = StrokeSize.L,
                points = spiralHighlight,
                isHighlighter = true
            ),
            FreehandShape(
                id = "starter_wave",
                colorHex = 0xFFE03131L,
                strokeSize = StrokeSize.M,
                points = wavePoints,
                isHighlighter = false
            ),
            TextShape(
                id = "starter_title",
                colorHex = 0xFF1E1E24L,
                strokeSize = StrokeSize.L,
                x = -255f,
                y = -255f,
                text = "Малювалка Canvas"
            )
        )
    }
}
