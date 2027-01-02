package dev.lanthoor.spendly.domain.usecase.widgets

import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.today
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetTotalsTest {

    @Test
    fun widgetTotals_linkedRefund_comesOffSpending() {
        val totals = widgetTotals(
            listOf(expense(1, rupees = 500)),
            listOf(income(2, rupees = 200).copy(linkedExpenseId = 1), income(3, rupees = 1_000)),
            WidgetPeriod.MONTH,
            YearMonth.from(LocalDate.now()),
            YearType.FINANCIAL
        )

        assertEquals(30_000L, totals.expenses)
        assertEquals(100_000L, totals.income)
    }

    @Test
    fun widgetTotals_otherMonth_isLeftOut() {
        val totals = widgetTotals(
            listOf(expense(1, rupees = 500, date = today)),
            emptyList(),
            WidgetPeriod.MONTH,
            YearMonth.from(LocalDate.now()).minusMonths(1),
            YearType.FINANCIAL
        )

        assertEquals(true, totals.isEmpty)
    }

    @Test
    fun widgetTotals_financialYear_followsTheMonthsItCovers() {
        fun on(year: Int, month: Int, day: Int) =
            LocalDate.of(year, month, day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val spent = listOf(
            expense(1, rupees = 100, date = on(2025, 3, 31)),
            expense(2, rupees = 200, date = on(2025, 4, 1)),
            expense(3, rupees = 400, date = on(2026, 3, 31))
        )
        fun spentIn(yearType: YearType) =
            widgetTotals(spent, emptyList(), WidgetPeriod.FINANCIAL_YEAR, YearMonth.of(2026, 3), yearType).expenses

        assertEquals(60_000L, spentIn(YearType.FINANCIAL))
        assertEquals(40_000L, spentIn(YearType.CALENDAR))
    }

    @Test
    fun widgetTotals_calendarYear_runsFromJanuaryWhateverTheSetting() {
        fun on(year: Int, month: Int, day: Int) =
            LocalDate.of(year, month, day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val spent = listOf(
            expense(1, rupees = 100, date = on(2025, 12, 31)),
            expense(2, rupees = 200, date = on(2026, 1, 1)),
            expense(3, rupees = 400, date = on(2026, 12, 31))
        )

        val totals = widgetTotals(
            spent, emptyList(), WidgetPeriod.CALENDAR_YEAR, YearMonth.of(2026, 3), YearType.FINANCIAL
        )

        assertEquals(60_000L, totals.expenses)
    }
}
