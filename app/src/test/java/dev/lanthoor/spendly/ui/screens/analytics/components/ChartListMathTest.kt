package dev.lanthoor.spendly.ui.screens.analytics.components

import dev.lanthoor.spendly.domain.model.LineChartEntry
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ChartListMathTest {
    private fun result(
        period: AnalyticsPeriod,
        start: LocalDate,
        previousStart: LocalDate,
        totals: List<Long>,
        previousTotals: List<Long>
    ) = AnalyticsStateResult(
        period = period,
        days = DayRange(start, start.plusDays(364)),
        previousDays = DayRange(previousStart, start.minusDays(1)),
        comparedDays = DayRange(previousStart, previousStart),
        spent = totals.last(),
        previousSpent = previousTotals.last(),
        total = 0,
        isFinished = false,
        runningTotals = totals,
        previousRunningTotals = previousTotals,
        budget = null,
        categoryChanges = emptyList(),
        expenses = emptyList(),
        incomeTrend = emptyList(),
        expenseTrend = emptyList(),
        balanceTrend = emptyList()
    )

    private fun month(totals: List<Long>, previousTotals: List<Long>) = runningRows(
        result(AnalyticsPeriod.MONTH, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1), totals, previousTotals)
    )

    @Test
    fun aMonthHasTheDaysOnWhichATotalMovedAndTheLatestDay() {
        val rows = month(listOf(0, 100, 100, 100), listOf(50, 50, 50, 50, 50, 80))

        assertEquals(
            listOf(
                RunningRow(1, 0, 50),
                RunningRow(2, 100, 50),
                RunningRow(4, 100, 50),
                RunningRow(6, null, 80)
            ),
            rows
        )
    }

    @Test
    fun withNothingToCompareWith_thereIsOneLine() {
        assertEquals(listOf(RunningRow(2, 100, null)), month(listOf(0, 100), listOf(0, 0, 0)))
    }

    @Test
    fun aYearHasTheTotalAtTheEndOfEachMonth() {
        // January has 31 days, and this year has got as far as 2 February
        val totals = List(31) { 100L } + listOf(100L, 250L)
        val previous = List(365) { it + 1L }

        val rows = runningRows(
            result(
                AnalyticsPeriod.CALENDAR_YEAR,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2025, 1, 1),
                totals,
                previous
            )
        )

        assertEquals(12, rows.size)
        assertEquals(RunningRow(1, 100, 31), rows[0])
        assertEquals(RunningRow(2, 250, 59), rows[1])
        assertEquals(RunningRow(3, null, 90), rows[2])
        assertEquals(RunningRow(12, null, 365), rows[11])
    }

    @Test
    fun aYearWithNothingToCompareWithStopsAtThisMonth() {
        val rows = runningRows(
            result(
                AnalyticsPeriod.FINANCIAL_YEAR,
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2025, 4, 1),
                List(35) { 100L },
                List(365) { 0L }
            )
        )

        assertEquals(listOf(RunningRow(1, 100, null), RunningRow(2, 100, null)), rows)
    }

    private fun entry(month: String, amount: Long) = LineChartEntry(month, month, amount, 0)

    @Test
    fun theLinesOfAMonthAreSideBySide() {
        val rows = trendRows(
            income = listOf(entry("2026-01", 900)),
            expenses = listOf(entry("2026-02", 400)),
            balance = listOf(entry("2026-01", 900), entry("2026-02", 500)),
            last = YearMonth.of(2026, 2)
        )

        assertEquals(listOf(TrendRow("2026-01", 900, 0, 900), TrendRow("2026-02", 0, 400, 500)), rows)
    }

    @Test
    fun emptyMonthsKeepTheirPlace_andTheBalanceStaysAsItWas() {
        val rows = trendRows(
            income = listOf(entry("2025-11", 900)),
            expenses = listOf(entry("2026-01", 400)),
            balance = listOf(entry("2025-11", 900), entry("2026-01", 500)),
            last = YearMonth.of(2026, 3)
        )

        assertEquals(
            listOf(
                TrendRow("2025-11", 900, 0, 900),
                TrendRow("2025-12", 0, 0, 900),
                TrendRow("2026-01", 0, 400, 500),
                TrendRow("2026-02", 0, 0, 500),
                TrendRow("2026-03", 0, 0, 500)
            ),
            rows
        )
    }

    @Test
    fun withoutAnyAmount_thereAreNoMonths() {
        assertEquals(emptyList<TrendRow>(), trendRows(emptyList(), emptyList(), emptyList(), YearMonth.of(2026, 3)))
    }
}
