package dev.lanthoor.spendly.domain.usecase.dashboard

import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income

private const val MONTHS_PER_YEAR = 12

object DashboardCalculators {
    fun buildRecentTransactions(
        expenses: List<Expense>,
        incomes: List<Income>
    ): List<RecentTransaction> {
        val expenseTransactions = expenses.map { expense ->
            RecentTransaction.ExpenseTransaction(expense)
        }
        val incomeTransactions = incomes.map { income ->
            RecentTransaction.IncomeTransaction(income)
        }
        return (expenseTransactions + incomeTransactions)
            .sortedByDescending {
                when (it) {
                    is RecentTransaction.ExpenseTransaction -> it.expense.date
                    is RecentTransaction.IncomeTransaction -> it.income.date
                }
            }
    }

    fun toBudgetsWithProgress(
        allBudgets: List<Budget>,
        selectedMonth: Int,
        selectedYear: Int,
        categories: List<Category>,
        monthExpenses: List<Expense>
    ): List<BudgetWithProgress> {
        // A budget carries on until a newer one replaces it, the same as on the Budgets screen.
        val monthIndex = selectedYear * MONTHS_PER_YEAR + selectedMonth
        val monthBudgets = allBudgets
            .filter { it.year * MONTHS_PER_YEAR + it.month <= monthIndex }
            .groupBy { it.categoryId }
            .mapNotNull { (_, budgets) -> budgets.maxByOrNull { it.year * MONTHS_PER_YEAR + it.month } }

        return monthBudgets.map { budget ->
            val spent = calculateSpentForBudget(budget, monthExpenses)
            val category = budget.categoryId?.let { id -> categories.find { it.id == id } }
            val progress = budget.calculateProgress(spent)

            BudgetWithProgress(
                budget = budget,
                category = category,
                currentSpent = spent,
                progress = progress,
                shouldNotify75 = budget.shouldNotify75(spent),
                shouldNotify100 = budget.shouldNotify100(spent)
            )
        }.sortedByDescending { it.progress }
    }

    private fun calculateSpentForBudget(budget: Budget, monthExpenses: List<Expense>): Long {
        return if (budget.categoryId != null) {
            monthExpenses
                .filter { it.categoryId == budget.categoryId }
                .sumOf { it.amount }
        } else {
            monthExpenses.sumOf { it.amount }
        }
    }
}
