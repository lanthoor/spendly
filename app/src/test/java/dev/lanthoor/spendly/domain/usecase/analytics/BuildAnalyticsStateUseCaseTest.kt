package dev.lanthoor.spendly.domain.usecase.analytics

import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.testing.expense
import java.time.LocalDate
import org.junit.Assert.assertEquals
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
    }
}
