package dev.lanthoor.spendly.ui.screens.analytics.components

import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateInput
import dev.lanthoor.spendly.domain.usecase.analytics.BuildAnalyticsStateUseCase
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import dev.lanthoor.spendly.testing.expense
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RunningTotalMathTest {
    private fun march(budget: Long? = null, vararg spending: Pair<LocalDate, Long>) =
        BuildAnalyticsStateUseCase().execute(
            AnalyticsStateInput(
                period = AnalyticsPeriod.MONTH,
                today = LocalDate.of(2026, 3, 10),
                expenses = spending.mapIndexed { i, (day, rupees) -> expense(i + 1L, rupees, date = day.startMillis()) },
                incomes = emptyList(),
                categories = emptyList(),
                budgets = listOfNotNull(budget?.let { Budget(1, null, it, 3, 2026) })
            )
        )

    @Test
    fun `a month is marked at 1, 10, 20 and its last day`() {
        val february = DayRange(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28))
        assertEquals(
            listOf(DayMark(0, "1"), DayMark(9, "10"), DayMark(19, "20"), DayMark(27, "28")),
            dayMarks(AnalyticsPeriod.MONTH, february)
        )
    }

    @Test
    fun `a year is marked every three months from where it starts`() {
        val year = DayRange(LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31))
        assertEquals(listOf(0, 91, 183, 275), dayMarks(AnalyticsPeriod.FINANCIAL_YEAR, year).map { it.dayIndex })
    }

    @Test
    fun `the chart is as long as the longer of both months`() {
        assertEquals("March has 31 days, February 28", 30, lastChartDay(march()))
        val april = march().copy(days = DayRange(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)))
        assertEquals(30, lastChartDay(april.copy(previousRunningTotals = List(31) { 0L })))
    }

    @Test
    fun `the chart is as high as its highest amount`() {
        val thisMonth = LocalDate.of(2026, 3, 5) to 300L
        val lastMonth = LocalDate.of(2026, 2, 5) to 500L
        assertEquals(1L, highestAmount(march()))
        assertEquals(300_00L, highestAmount(march(null, thisMonth)))
        assertEquals(500_00L, highestAmount(march(null, thisMonth, lastMonth)))
        assertEquals(900_00L, highestAmount(march(900_00L, thisMonth, lastMonth)))
    }
}
