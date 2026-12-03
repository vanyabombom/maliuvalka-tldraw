package com.example.newproj

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.newproj.export.CanvasExporter
import com.example.newproj.state.CanvasPersistence
import com.example.newproj.state.PersistedCanvas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CanvasPersistenceAndExportTest {

    @Test
    fun jsonSerializationRoundTrip_preservesAllStarterShapes() {
        val starter = CanvasPersistence.createStarterCanvas()
        val doc = PersistedCanvas(
            shapes = starter,
            cameraX = 120f,
            cameraY = -45f,
            zoom = 1.25f,
            showGrid = true,
            isDarkCanvas = true
        )
        val encoded = CanvasPersistence.encodeDocument(doc)
        val decoded = CanvasPersistence.decodeDocument(encoded)

        assertEquals(starter.size, decoded.shapes.size)
        assertEquals(120f, decoded.cameraX, 0.01f)
        assertEquals(1.25f, decoded.zoom, 0.01f)
        assertTrue(decoded.isDarkCanvas)
    }

    @Test
    fun pngExporter_rendersNonEmptyBitmap() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val starter = CanvasPersistence.createStarterCanvas()
        val bitmap = CanvasExporter.renderBitmap(
            shapes = starter,
            isDarkCanvas = false,
            includeGrid = true
        )
        assertTrue(bitmap.width >= 600)
        assertTrue(bitmap.height >= 600)
        bitmap.recycle()
        assertEquals("com.example.newproj", context.packageName)
    }
}
