package dev.lanthoor.spendly.domain.usecase.analytics

import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildAnalyticsStateUseCaseTest {
    private val today = LocalDate.of(2026, 12, 10)

    private fun on(month: Int, day: Int, rupees: Long, id: Long) =
        expense(id, rupees, date = LocalDate.of(2026, month, day).startMillis())

    @Test
    fun `the total counts the whole period, and the comparison only the days so far`() {
        val result = BuildAnalyticsStateUseCase().execute(
            AnalyticsStateInput(
                expenses = listOf(on(12, 5, 400, 1), on(12, 25, 100, 2), on(11, 5, 300, 3), on(11, 25, 200, 4)),
                incomes = emptyList(),
                categories = emptyList(),
                budgets = emptyList(),
                period = AnalyticsPeriod.MONTH,
                today = today
            )
        )

        assertEquals(50_000L, result.total)
        assertEquals(40_000L, result.spent)
        assertEquals(30_000L, result.previousSpent)
        assertFalse(result.isFinished)
    }

    @Test
    fun `a linked refund lowers spending and is not income`() {
        val result = BuildAnalyticsStateUseCase().execute(
            AnalyticsStateInput(
                expenses = listOf(on(12, 5, 400, 1)),
                incomes = listOf(income(2, 150, date = today.startMillis()).copy(linkedExpenseId = 1)),
                categories = Category.PREDEFINED,
                budgets = emptyList(),
                period = AnalyticsPeriod.MONTH,
                today = today
            )
        )

        assertEquals(25_000L, result.spent)
        assertEquals(25_000L, result.categoryChanges.single().amount)
        assertTrue(result.incomeTrend.isEmpty())
    }

    private fun show(month: YearMonth, expenses: List<Expense>, budgets: List<Budget> = emptyList()) =
        BuildAnalyticsStateUseCase().execute(
            AnalyticsStateInput(
                expenses, emptyList(), Category.PREDEFINED, budgets, AnalyticsPeriod.MONTH, today, month
            )
        )

    @Test
    fun `a month that is over is compared with the whole month before, over a new year too`() {
        val expenses = listOf(
            expense(1, 400, date = LocalDate.of(2026, 1, 31).startMillis()),
            expense(2, 300, date = LocalDate.of(2025, 12, 31).startMillis()),
            expense(3, 900, date = LocalDate.of(2026, 2, 1).startMillis())
        )

        val result = show(YearMonth.of(2026, 1), expenses, listOf(Budget(1, null, 100_000, 1, 2026)))

        assertTrue(result.isFinished)
        assertEquals(40_000L, result.total)
        assertEquals(40_000L, result.spent)
        assertEquals(30_000L, result.previousSpent)
        assertEquals(31, result.runningTotals.size)
        assertEquals(LocalDate.of(2025, 12, 31), result.comparedDays.end)
        assertEquals(100_000L, result.budget)
    }

    @Test
    fun `a short month is compared with all of a longer one`() {
        val result = show(YearMonth.of(2026, 2), listOf(on(1, 31, 300, 1)))

        assertEquals(28, result.runningTotals.size)
        assertEquals(30_000L, result.previousSpent)
    }
}
