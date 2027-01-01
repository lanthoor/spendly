package dev.lanthoor.spendly.ui.screens.dashboard

import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.domain.usecase.dashboard.BuildDashboardSummaryUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class DashboardViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private fun day(year: Int, month: Int) = LocalDate.of(year, month, 15).startMillis()
    private val expenses = FakeExpenses(
        expense(1, 100, date = day(2025, 2)),
        expense(2, 200, date = day(2025, 5)),
        expense(3, 400, date = day(2025, 6))
    )
    private val viewModel by lazy {
        DashboardViewModel(
            expenses,
            FakeIncomes(income(1, 1_000, date = day(2025, 6))),
            FakeCategories(),
            FakeAccounts(),
            FakeBudgets(Budget(1, null, 50_000, 5, 2025)),
            FakePreferences(), BuildDashboardSummaryUseCase()
        )
    }

    private fun success(matches: (DashboardUiState.Success) -> Boolean) =
        viewModel.dashboardState.await { it is DashboardUiState.Success && matches(it) } as DashboardUiState.Success

    @Test
    fun `the cards follow the chosen month`() {
        viewModel.selectMonth(2025, 6)
        val june = success { it.overview.month.income == 100_000L }
        assertEquals(40_000L, june.overview.month.expenses)
        assertEquals(70_000L, june.overview.calendarYear.expenses)
        assertEquals(60_000L, june.overview.financialYear!!.expenses)
        assertEquals(2025, june.overview.financialYearStart)
        // May's budget carries on into June
        assertEquals(listOf(40_000L), june.budgets.map { it.currentSpent })

        viewModel.selectMonth(2025, 4)
        assertTrue(success { it.overview.month.isEmpty }.budgets.isEmpty())
    }

    @Test
    fun `a failure to load can be tried again`() {
        expenses.table.isBroken = true
        viewModel.dashboardState.await { it is DashboardUiState.Error }
        expenses.table.isBroken = false
        viewModel.refresh()
        success { true }
    }
}
