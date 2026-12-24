package dev.lanthoor.spendly.ui.screens.dashboard

import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardOverview

sealed interface DashboardUiState {
    data object Loading : DashboardUiState
    data class Success(
        val overview: DashboardOverview,
        val recentTransactions: List<RecentTransaction>,
        val budgets: List<BudgetWithProgress>,
        val allCategories: List<Category>,
        val allAccounts: List<Account>
    ) : DashboardUiState

    data object Error : DashboardUiState
}
