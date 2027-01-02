package dev.lanthoor.spendly.domain.usecase.dashboard

import dev.lanthoor.spendly.domain.usecase.spending.netOfRefunds
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.usecase.spending.SpendingComparison
import java.time.LocalDate
import java.time.YearMonth

data class DashboardSummaryInput(
    val expenses: List<Expense>,
    val incomes: List<Income>,
    val categories: List<Category>,
    val allBudgets: List<Budget>,
    val selectedMonth: Int,
    val selectedYear: Int,
    val yearType: YearType = YearType.FINANCIAL,
    val today: LocalDate = AppClock.today()
)

data class DashboardSummaryResult(
    val recentTransactions: List<RecentTransaction>,
    val budgets: List<BudgetWithProgress>,
    val overview: DashboardOverview
)

class BuildDashboardSummaryUseCase {
    fun execute(input: DashboardSummaryInput): DashboardSummaryResult {
        val monthStart = DashboardDateUtils.getMonthStartMillis(input.selectedYear, input.selectedMonth)
        val monthEnd = DashboardDateUtils.getMonthEndMillis(input.selectedYear, input.selectedMonth)

        // Lists show what was saved, and everything worked out from them counts refunds
        val net = netOfRefunds(input.expenses, input.incomes)
        val counted = input.copy(expenses = net.expenses, incomes = net.incomes)

        val monthExpenses = input.expenses.filter { it.date in monthStart..monthEnd }
        val monthIncome = input.incomes.filter { it.date in monthStart..monthEnd }

        val selected = YearMonth.of(input.selectedYear, input.selectedMonth)
        val budgets = DashboardCalculators.toBudgetsWithProgress(
            allBudgets = input.allBudgets,
            selectedMonth = input.selectedMonth,
            selectedYear = input.selectedYear,
            categories = input.categories,
            monthExpenses = net.expenses.filter { it.date in monthStart..monthEnd }
        )

        return DashboardSummaryResult(
            recentTransactions = DashboardCalculators.buildRecentTransactions(
                monthExpenses,
                monthIncome
            ).take(5),
            budgets = budgets,
            overview = buildOverview(counted, selected, budgets)
        )
    }

    private fun buildOverview(
        input: DashboardSummaryInput,
        month: YearMonth,
        budgets: List<BudgetWithProgress>
    ) = DashboardOverview(
        month = DashboardOverviewCalculator.totals(input.expenses, input.incomes, month, month),
        calendarYear = DashboardOverviewCalculator.calendarYearTotals(input.expenses, input.incomes, month),
        financialYear = input.yearType.takeIf { it == YearType.FINANCIAL }?.let {
            DashboardOverviewCalculator.financialYearTotals(input.expenses, input.incomes, month, it)
        },
        financialYearStart = DashboardOverviewCalculator.financialYearStart(month, input.yearType),
        categoryChanges = SpendingComparison.byCategory(
            expenses = input.expenses,
            categories = input.categories,
            current = SpendingComparison.elapsedDays(month, input.today),
            previous = SpendingComparison.sameDaysOfPreviousMonth(month, input.today)
        ),
        overallPace = budgets.firstOrNull { it.budget.isOverallBudget() }
            ?.let { DashboardOverviewCalculator.pace(it, month, input.today) }
    )
}
