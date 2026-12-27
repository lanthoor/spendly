package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.ui.geometry.Offset
import dev.lanthoor.spendly.ui.screens.analytics.components.TrendRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LineChartSelectionTest {
    // Two columns of 100 across, and one unit of money for each pixel up
    private val frame = ChartFrame(
        left = 0f, right = 200f, top = 0f, bottom = 100f, months = 2, lowest = 0, highest = 100
    )
    private val rows = listOf(
        TrendRow("2026-01", income = 0, expenses = 30, balance = 0),
        TrendRow("2026-02", income = 100, expenses = 20, balance = 50)
    )

    private fun tap(x: Float, y: Float) = nearestPoint(Offset(x, y), frame, rows, reach = 40f)

    @Test
    fun `a tap picks the nearest point of the three lines`() {
        assertEquals(SelectedLinePoint(1, Offset(150f, 0f)), tap(140f, 5f))
        assertEquals(SelectedLinePoint(1, Offset(150f, 50f)), tap(150f, 55f))
        assertEquals(SelectedLinePoint(0, Offset(50f, 70f)), tap(52f, 68f))
    }

    @Test
    fun `a tap away from every point picks none`() {
        assertNull(tap(100f, 0f))
        assertNull(nearestPoint(Offset(50f, 50f), frame, emptyList(), reach = 40f))
    }
}
