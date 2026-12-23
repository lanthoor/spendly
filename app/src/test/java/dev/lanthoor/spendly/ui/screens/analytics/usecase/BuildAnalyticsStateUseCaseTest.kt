package dev.lanthoor.spendly.ui.screens.analytics.usecase

import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.core.ui.format.endMillis
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateInput
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.analytics.BuildAnalyticsStateUseCase
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import dev.lanthoor.spendly.ui.screens.analytics.components.dayMarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BuildAnalyticsStateUseCaseTest {
    private val today = LocalDate.of(2026, 12, 23)

    private fun day(text: String) = LocalDate.parse(text)

    private fun build(
        period: AnalyticsPeriod,
        expenses: List<Expense> = emptyList(),
        incomes: List<Income> = emptyList(),
        budgets: List<Budget> = emptyList(),
        today: LocalDate = this.today
    ): AnalyticsStateResult = BuildAnalyticsStateUseCase().execute(
        AnalyticsStateInput(expenses, incomes, Category.PREDEFINED, budgets, period, today)
    )

    private fun expense(amount: Long, date: String, categoryId: Long? = 1L, millis: Long = day(date).startMillis()) =
        Expense(
            amount = amount, categoryId = categoryId, date = millis, description = "expense",
            accountId = 1L, createdAt = 0, modifiedAt = 0
        )

    private fun income(amount: Long, date: String) = Income(
        amount = amount, categoryId = 101, source = IncomeSource.SALARY, date = day(date).startMillis(),
        description = "income", accountId = 1L, createdAt = 0, modifiedAt = 0
    )

    @Test
    fun `month is compared with the same days of last month`() {
        val result = build(
            AnalyticsPeriod.MONTH,
            listOf(
                expense(500, "2026-12-01"),
                expense(300, "2026-12-23", millis = today.endMillis()),
                expense(9_999, "2026-12-24"),
                expense(700, "2026-11-23"),
                expense(50, "2026-11-24")
            )
        )
        assertEquals(800L, result.spent)
        assertEquals(700L, result.previousSpent)
        assertEquals(DayRange(day("2026-11-01"), day("2026-11-23")), result.comparedDays)
        assertEquals(23, result.runningTotals.size)
        assertEquals(500L, result.runningTotals[21])
        assertEquals(30, result.previousRunningTotals.size)
        assertEquals(750L, result.previousRunningTotals.last())
        assertEquals(100L, result.categoryChanges.single().difference)
    }

    @Test
    fun `last day of a short month is compared with the whole month before`() {
        val result = build(AnalyticsPeriod.MONTH, today = day("2026-02-28"))
        assertEquals(day("2026-01-31"), result.comparedDays.end)
    }

    @Test
    fun `a day the last month did not have is compared with its last day`() {
        val result = build(AnalyticsPeriod.MONTH, today = day("2026-03-30"))
        assertEquals(day("2026-02-28"), result.comparedDays.end)
    }

    @Test
    fun `calendar year is compared with the same days of last year`() {
        val result = build(
            AnalyticsPeriod.CALENDAR_YEAR,
            listOf(expense(100, "2026-01-01"), expense(40, "2025-12-23"), expense(5, "2025-12-24"))
        )
        assertEquals(DayRange(day("2026-01-01"), day("2026-12-31")), result.days)
        assertEquals(100L, result.spent)
        assertEquals(40L, result.previousSpent)
        assertEquals(357, result.runningTotals.size)
    }

    @Test
    fun `financial year starts in April`() {
        assertEquals(
            DayRange(day("2026-04-01"), day("2027-03-31")),
            build(AnalyticsPeriod.FINANCIAL_YEAR).days
        )
        assertEquals(
            DayRange(day("2025-04-01"), day("2026-03-31")),
            build(AnalyticsPeriod.FINANCIAL_YEAR, today = day("2026-03-31")).days
        )
    }

    @Test
    fun `only a month shows the overall budget`() {
        val budgets = listOf(Budget(1, null, 45_000, 10, 2026), Budget(2, 1, 5_000, 12, 2026))
        assertEquals(45_000L, build(AnalyticsPeriod.MONTH, budgets = budgets).budget)
        assertNull(build(AnalyticsPeriod.CALENDAR_YEAR, budgets = budgets).budget)
        assertNull(build(AnalyticsPeriod.MONTH, budgets = budgets.drop(1)).budget)
    }

    @Test
    fun `trend adds up income and expenses month by month`() {
        val result = build(
            AnalyticsPeriod.CALENDAR_YEAR,
            listOf(expense(100, "2026-01-05"), expense(300, "2026-02-05")),
            listOf(income(250, "2026-01-01"))
        )
        assertEquals(listOf(100L, 300L), result.expenseTrend.map { it.amount })
        assertEquals(listOf(150L, -150L), result.balanceTrend.map { it.amount })
    }

    @Test
    fun `empty means nothing in this period or the one before`() {
        assertTrue(build(AnalyticsPeriod.MONTH).isEmpty)
        assertFalse(build(AnalyticsPeriod.MONTH, listOf(expense(1, "2026-11-30"))).isEmpty)
        assertFalse(build(AnalyticsPeriod.MONTH, incomes = listOf(income(1, "2026-12-01"))).isEmpty)
    }

    @Test
    fun `chart marks days of a month and quarters of a year`() {
        val month = dayMarks(AnalyticsPeriod.MONTH, build(AnalyticsPeriod.MONTH).days)
        assertEquals(listOf(0, 9, 19, 30), month.map { it.dayIndex })
        val year = dayMarks(AnalyticsPeriod.FINANCIAL_YEAR, build(AnalyticsPeriod.FINANCIAL_YEAR).days)
        assertEquals(listOf(0, 91, 183, 275), year.map { it.dayIndex })
    }
}
