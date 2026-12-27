package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendChartMathTest {
    private fun rupees(vararg amounts: Long) = amounts.map { it * 100 }

    @Test
    fun `the grid lines stand at round amounts that hold every value`() {
        assertEquals(rupees(0, 25_000, 50_000, 75_000, 100_000), axisTicks(0, 9_800_000))
        assertEquals(rupees(0, 50_000, 100_000, 150_000), axisTicks(0, 12_345_600))
        assertEquals(rupees(-2_000, 0, 2_000, 4_000, 6_000), axisTicks(-150_000, 600_000))
        assertEquals(rupees(-600, -400, -200, 0), axisTicks(-42_000, 0))
    }

    @Test
    fun `zero is always a grid line, even with nothing or very little to show`() {
        assertEquals(rupees(0, 1), axisTicks(0, 0))
        assertEquals(rupees(0, 1), axisTicks(0, 50))
        assertEquals(rupees(0, 1, 2), axisTicks(0, 150))
    }

    @Test
    fun `very large and very small amounts together still get a few round lines`() {
        val ticks = axisTicks(-100, 25_000_000_000)
        assertTrue(ticks.size <= 7)
        assertTrue(0L in ticks && ticks.first() <= -100 && ticks.last() >= 25_000_000_000)
    }

    @Test
    fun `an axis amount is short and says which side of zero it is`() {
        assertEquals("₹0", axisLabel(0))
        assertEquals("₹500", axisLabel(50_000))
        assertEquals("₹2.5K", axisLabel(250_000))
        assertEquals("₹25K", axisLabel(2_500_000))
        assertEquals("₹1.25L", axisLabel(12_500_000))
        assertEquals("₹2.5Cr", axisLabel(2_500_000_000))
        assertEquals("−₹2K", axisLabel(-200_000))
    }

    @Test
    fun `each month has a column with its point in the middle`() {
        val frame = ChartFrame(
            left = 10f, right = 210f, top = 0f, bottom = 100f, months = 4, lowest = -100, highest = 100
        )
        assertEquals(35f, frame.x(0), 0.001f)
        assertEquals(185f, frame.x(3), 0.001f)
        assertEquals(50f, frame.y(0), 0.001f)
        assertEquals(0f, frame.y(100), 0.001f)
        assertEquals(100f, frame.y(-100), 0.001f)
    }

    @Test
    fun `one month stands in the middle of the chart`() {
        val frame = ChartFrame(left = 0f, right = 200f, top = 0f, bottom = 1f, months = 1, lowest = 0, highest = 1)
        assertEquals(100f, frame.x(0), 0.001f)
    }

    @Test
    fun `month names are thinned until they fit, keeping the latest`() {
        assertEquals((0..11).toList(), labelledMonths(12, columnWidth = 40f, labelWidth = 30f))
        assertEquals(listOf(1, 3, 5, 7, 9, 11), labelledMonths(12, columnWidth = 20f, labelWidth = 30f))
        assertEquals(listOf(3, 7, 11), labelledMonths(12, columnWidth = 10f, labelWidth = 40f))
        assertEquals(listOf(11), labelledMonths(12, columnWidth = 0f, labelWidth = 40f))
        assertEquals(emptyList<Int>(), labelledMonths(0, columnWidth = 10f, labelWidth = 40f))
    }

    @Test
    fun `the tooltip stays inside the chart at both edges`() {
        fun at(x: Float, y: Float) = tooltipPosition(Offset(x, y), 100, 60, chartWidth = 300, gap = 10)
        assertEquals(IntOffset(100, 130), at(150f, 200f))
        assertEquals(IntOffset(0, 130), at(10f, 200f))
        assertEquals(IntOffset(200, 130), at(295f, 200f))
        assertEquals(IntOffset(100, 30), at(150f, 20f))
        assertEquals(IntOffset(0, 130), tooltipPosition(Offset(50f, 200f), 100, 60, chartWidth = 80, gap = 10))
    }
}
