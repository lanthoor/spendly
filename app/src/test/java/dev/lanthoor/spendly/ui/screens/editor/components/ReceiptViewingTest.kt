package dev.lanthoor.spendly.ui.screens.editor.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptViewingTest {
    private val zoom = ZoomState()

    private fun transform(factor: Float, panX: Float = 0f, panY: Float = 0f, atX: Float = 0f, atY: Float = 0f) =
        zoom.transform(factor, panX, panY, atX, atY, width = 100, height = 200)

    private fun assertZoom(scale: Float, x: Float, y: Float) {
        assertEquals(scale, zoom.scale, 0.001f)
        assertEquals(x, zoom.x, 0.001f)
        assertEquals(y, zoom.y, 0.001f)
    }

    @Test
    fun atFullSize_nothingMoves() {
        transform(1f, panX = 30f, panY = -30f)

        assertZoom(1f, 0f, 0f)
        assertFalse(zoom.isZoomed)
    }

    @Test
    fun aPinch_zoomsAroundTheFingers() {
        transform(2f, atX = 20f, atY = -40f)

        assertZoom(2f, -20f, 40f)
        assertTrue(zoom.isZoomed)
    }

    @Test
    fun zoomAndMovement_stayWithinLimits() {
        transform(20f, panX = 1_000f, panY = -1_000f)
        assertZoom(5f, 200f, -400f)

        transform(0.01f)
        assertZoom(1f, 0f, 0f)
    }

    @Test
    fun theButton_zoomsInAndBackOut() {
        zoom.toggle()
        assertZoom(2.5f, 0f, 0f)

        transform(1f, panX = 10f)
        zoom.toggle()
        assertZoom(1f, 0f, 0f)
    }

    @Test
    fun aPdfPage_keepsItsShapeAtTheAskedWidth() {
        assertEquals(1_000 to 1_500, pdfPageSize(200, 300, 1_000))
    }

    @Test
    fun aVeryLongPage_isDrawnNarrower() {
        assertEquals(410 to 4_096, pdfPageSize(100, 1_000, 2_000))
        assertEquals(1 to 4_096, pdfPageSize(1, 100_000, 2_000))
    }
}
