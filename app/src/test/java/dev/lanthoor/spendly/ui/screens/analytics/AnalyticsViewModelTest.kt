package dev.lanthoor.spendly.ui.screens.analytics

import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.BuildAnalyticsStateUseCase
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class AnalyticsViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val lastYear = LocalDate.now().minusYears(1).startMillis()
    private val expenses = FakeExpenses(expense(1, 100), expense(2, 900, date = lastYear))
    private val viewModel by lazy {
        AnalyticsViewModel(
            expenses, FakeIncomes(), FakeCategories(), FakeBudgets(), FakePreferences(), BuildAnalyticsStateUseCase()
        )
    }

    private fun result(period: AnalyticsPeriod) = (
        viewModel.state.await { it is AnalyticsUiState.Success && it.result.period == period }
            as AnalyticsUiState.Success
        ).result

    @Test
    fun `it starts with this month and follows the chosen period`() {
        assertEquals(10_000L, result(AnalyticsPeriod.MONTH).spent)
        viewModel.selectPeriod(AnalyticsPeriod.CALENDAR_YEAR)
        val year = result(AnalyticsPeriod.CALENDAR_YEAR)
        assertEquals(10_000L, year.spent)
        assertEquals(90_000L, year.previousSpent)
    }

    @Test
    fun `past months can be chosen, and months still to come can't`() {
        val now = YearMonth.now()
        fun shown(month: YearMonth) = (
            viewModel.state.await {
                it is AnalyticsUiState.Success && YearMonth.from(it.result.days.start) == month
            } as AnalyticsUiState.Success
            ).result

        viewModel.selectMonth(now.minusYears(1))
        assertEquals(90_000L, shown(now.minusYears(1)).total)

        viewModel.selectMonth(now.plusMonths(1))
        assertEquals(10_000L, shown(now).total)
    }

    @Test
    fun `a failure to load can be tried again`() {
        expenses.table.isBroken = true
        viewModel.state.await { it is AnalyticsUiState.Error }
        expenses.table.isBroken = false
        viewModel.retry()
        result(AnalyticsPeriod.MONTH)
    }
}
