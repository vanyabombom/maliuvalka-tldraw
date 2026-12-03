package com.example.newproj

import com.example.newproj.model.ArrowShape
import com.example.newproj.model.FreehandShape
import com.example.newproj.model.GeoKind
import com.example.newproj.model.GeoShape
import com.example.newproj.model.ResizeCorner
import com.example.newproj.model.ShapeGeometry
import com.example.newproj.model.StrokeSize
import com.example.newproj.model.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeGeometryTest {

    @Test
    fun geoShape_hitTestAndTranslateAndResize_workAccurately() {
        val rect = GeoShape(
            id = "r1",
            colorHex = 0xFF4263EBL,
            strokeSize = StrokeSize.M,
            kind = GeoKind.RECTANGLE,
            left = 0f,
            top = 0f,
            right = 100f,
            bottom = 80f
        )

        assertTrue(ShapeGeometry.hitTest(rect, 50f, 40f, 5f))
        assertFalse(ShapeGeometry.hitTest(rect, 200f, 200f, 5f))

        val moved = ShapeGeometry.translate(rect, 25f, -10f) as GeoShape
        assertEquals(25f, moved.left, 0.01f)
        assertEquals(-10f, moved.top, 0.01f)

        val resized = ShapeGeometry.resizeByCorner(moved, ResizeCorner.BOTTOM_RIGHT, 180f, 150f) as GeoShape
        assertEquals(180f, resized.right, 0.01f)
        assertEquals(150f, resized.bottom, 0.01f)
    }

    @Test
    fun freehandAndArrow_hitTestAndDuplicate_work() {
        val stroke = FreehandShape(
            id = "f1",
            colorHex = 0xFFE03131L,
            strokeSize = StrokeSize.M,
            points = listOf(Vec2(0f, 0f), Vec2(100f, 0f))
        )
        assertTrue(ShapeGeometry.hitTest(stroke, 50f, 4f, 8f))
        assertFalse(ShapeGeometry.hitTest(stroke, 50f, 60f, 4f))

        val arrow = ArrowShape(
            id = "a1",
            colorHex = 0xFF1E1E24L,
            strokeSize = StrokeSize.M,
            start = Vec2(10f, 10f),
            end = Vec2(110f, 10f)
        )
        val copy = ShapeGeometry.duplicate(arrow, 20f) as ArrowShape
        assertNotEquals(arrow.id, copy.id)
        assertEquals(30f, copy.start.x, 0.01f)
        assertEquals(130f, copy.end.x, 0.01f)
    }
}
