package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import dev.lanthoor.spendly.domain.model.LineChartEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LineChartSelectionTest {
    // Leaves 200 by 110 for the lines, so that one unit of money is one pixel
    private val canvas = Size(width = 264f, height = 158f)

    private fun line(vararg amounts: Long) =
        amounts.mapIndexed { index, amount -> LineChartEntry("", "", amount, index.toLong()) }

    private fun tap(
        x: Float,
        y: Float,
        incomes: List<LineChartEntry> = line(0, 100),
        expenses: List<LineChartEntry> = line(10, 20),
        balances: List<LineChartEntry> = line(0, 50)
    ) = resolveNearestLinePoint(Offset(x, y), canvas, Density(1f), incomes, expenses, balances)

    @Test
    fun `a tap picks the nearest point of the three lines`() {
        assertEquals(SelectedLinePoint(1, "income", Offset(248f, 26f)), tap(240f, 30f))
        assertEquals(SelectedLinePoint(1, "networth", Offset(248f, 76f)), tap(248f, 80f))
        assertEquals(SelectedLinePoint(0, "expense", Offset(48f, 116f)), tap(50f, 112f))
    }

    @Test
    fun `a tap away from every point picks none`() {
        assertNull(tap(148f, 26f))
    }

    @Test
    fun `a chart without a range has nothing to pick`() {
        assertNull(tap(48f, 126f, line(0), line(0), line(0)))
        assertNull(tap(48f, 126f, emptyList(), emptyList(), emptyList()))
    }
}
