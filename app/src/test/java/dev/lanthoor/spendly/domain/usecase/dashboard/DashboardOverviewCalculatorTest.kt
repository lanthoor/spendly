package dev.lanthoor.spendly.domain.usecase.dashboard

import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.core.model.preferences.YearType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class DashboardOverviewCalculatorTest {
    private val december = YearMonth.of(2026, 12)

    private fun millis(date: String) =
        LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun expense(date: String, amount: Long) = Expense(
        id = 0, amount = amount, categoryId = 1, date = millis(date),
        description = "x", accountId = 1, createdAt = 0, modifiedAt = 0
    )

    private fun income(date: String, amount: Long) = Income(
        id = 0, amount = amount, categoryId = 101, source = IncomeSource.SALARY, date = millis(date),
        description = "x", accountId = 1, isRecurring = false, createdAt = 0, modifiedAt = 0
    )

    private fun pace(limit: Long, spent: Long, today: String) = DashboardOverviewCalculator.pace(
        BudgetWithProgress(
            budget = Budget(amount = limit, month = 12, year = 2026, categoryId = null),
            currentSpent = spent, category = null, progress = 0f,
            shouldNotify75 = false, shouldNotify100 = false
        ),
        december,
        LocalDate.parse(today)
    )

    @Test
    fun `balance and kept share`() {
        assertEquals(25, PeriodTotals(income = 400, expenses = 300).keptPercent)
        assertEquals(-100L, PeriodTotals(income = 300, expenses = 400).balance)
        assertNull(PeriodTotals(income = 300, expenses = 400).keptPercent)
        assertNull(PeriodTotals(income = 0, expenses = 0).keptPercent)
    }

    @Test
    fun `a period is empty only when both are zero`() {
        assertTrue(PeriodTotals(0, 0).isEmpty)
        assertFalse(PeriodTotals(1, 0).isEmpty)
        assertFalse(PeriodTotals(0, 1).isEmpty)
    }

    @Test
    fun `the financial year runs from April to March`() {
        assertEquals(2026, DashboardOverviewCalculator.financialYearStart(YearMonth.of(2027, 3)))
        assertEquals(2026, DashboardOverviewCalculator.financialYearStart(YearMonth.of(2026, 4)))
        val expenses = listOf(
            expense("2026-03-31", 1), expense("2026-04-01", 10),
            expense("2027-03-31", 100), expense("2027-04-01", 1000)
        )
        val totals = DashboardOverviewCalculator.financialYearTotals(expenses, emptyList(), december)
        assertEquals(110L, totals.expenses)
    }

    @Test
    fun `the calendar year keeps to its own year`() {
        val incomes = listOf(income("2025-12-31", 1), income("2026-01-01", 10), income("2026-12-31", 100))
        assertEquals(
            110L,
            DashboardOverviewCalculator.calendarYearTotals(emptyList(), incomes, december).income
        )
    }

    @Test
    fun `what is left is spread over today and the days after it`() {
        val pace = pace(limit = 45_000_00, spent = 36_000_00, today = "2026-12-23")
        assertEquals(9, pace.daysLeft)
        assertEquals(1_000_00L, pace.perDay)
    }

    @Test
    fun `there is no daily amount when it is spent or the month is over`() {
        assertNull(pace(limit = 100, spent = 150, today = "2026-12-23").perDay)
        assertEquals(-50L, pace(limit = 100, spent = 150, today = "2026-12-23").left)
        assertNull(pace(limit = 100, spent = 50, today = "2027-01-02").perDay)
    }

    @Test
    fun `a January to December financial year starts with the calendar year`() {
        assertEquals(2027, DashboardOverviewCalculator.financialYearStart(YearMonth.of(2027, 3), YearType.CALENDAR))
    }
}
