package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import dev.lanthoor.spendly.domain.model.LineChartEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class LineChartDescriptionTest {
    private val words = LineChartWords("Trends.", "Income", "Expense", "Net", "Tap a point.", "Selected:")
    private val incomes = listOf(LineChartEntry("", "Jan", 50_000, 1), LineChartEntry("", "Feb", 60_000, 2))
    private val expenses = listOf(LineChartEntry("", "Jan", 30_000, 1))
    private val balances = listOf(LineChartEntry("", "Jan", 20_000, 1))
    private val lines = "Trends. Income data: 2 points.  Expense data: 1 points.  Net data: 1 points. "

    private fun describe(index: Int?, type: String?) =
        lineChartDescription(words, incomes, expenses, balances, index, type)

    @Test
    fun `it names every line and says how to see a point`() {
        assertEquals("$lines Tap a point.", describe(null, null))
        assertEquals("$lines Tap a point.", describe(0, null))
    }

    @Test
    fun `a line without points is left out`() {
        val none = emptyList<LineChartEntry>()
        assertEquals(
            "Trends. Expense data: 1 points.  Tap a point.",
            lineChartDescription(words, none, expenses, none, null, null)
        )
    }

    @Test
    fun `the chosen point is read from its own line`() {
        assertEquals("$lines Selected: Feb, ₹600.00.", describe(1, "income"))
        assertEquals("$lines Selected: Jan, ₹300.00.", describe(0, "expense"))
        assertEquals("$lines Selected: Jan, ₹200.00.", describe(0, "networth"))
    }

    @Test
    fun `a point that is no longer there is not read`() {
        assertEquals(lines, describe(5, "expense"))
        assertEquals(lines, describe(0, "other"))
    }
}
