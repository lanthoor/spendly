package dev.lanthoor.spendly.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.ui.components.ClearOfFloatingBar
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.MonthBar
import dev.lanthoor.spendly.ui.components.SpokenRecovery
import dev.lanthoor.spendly.ui.components.floatingBarPadding
import dev.lanthoor.spendly.ui.screens.dashboard.components.BudgetsCard
import dev.lanthoor.spendly.ui.screens.dashboard.components.HeroCarousel
import dev.lanthoor.spendly.ui.screens.dashboard.components.RecentCard
import dev.lanthoor.spendly.ui.screens.dashboard.components.TopSpendingCard
import java.time.YearMonth

private const val RECENT_SHOWN = 5

/** Balance, budgets and the latest transactions of one month. */
@Composable
fun DashboardScreen(
    onNavigateToBudgets: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onAddTransaction: (YearMonth) -> Unit,
    onOpenTransaction: (RecentTransaction) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val month = YearMonth.of(selectedYear, selectedMonth)

    Column(modifier.fillMaxSize()) {
        MonthBar(
            month,
            onChange = { viewModel.selectMonth(it.year, it.monthValue) },
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 8.dp)
        )
        val current = state
        SpokenRecovery(hasFailed = current is DashboardUiState.Error, hasLoaded = current is DashboardUiState.Success)
        when (current) {
            is DashboardUiState.Loading -> LoadingIndicator(message = stringResource(R.string.msg_loading_dashboard))

            is DashboardUiState.Error -> LoadFailedState(
                title = stringResource(R.string.error_load_dashboard),
                onRetry = viewModel::refresh
            )

            is DashboardUiState.Success -> ClearOfFloatingBar {
                DashboardContent(
                    state = current,
                    month = month,
                    onNavigateToBudgets = onNavigateToBudgets,
                    onNavigateToTransactions = onNavigateToTransactions,
                    onAddTransaction = onAddTransaction,
                    onOpenTransaction = onOpenTransaction
                )
            }
        }
    }
}

@Composable
private fun DashboardContent(
    state: DashboardUiState.Success,
    month: YearMonth,
    onNavigateToBudgets: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onAddTransaction: (YearMonth) -> Unit,
    onOpenTransaction: (RecentTransaction) -> Unit
) {
    val sidePadding = Modifier.padding(horizontal = 16.dp)
    fun LazyStaggeredGridScope.recent() {
        item(key = "recent") {
            RecentCard(
                transactions = state.recentTransactions.take(RECENT_SHOWN),
                categories = state.allCategories,
                accounts = state.allAccounts,
                month = month,
                onSeeAll = onNavigateToTransactions,
                onAdd = { onAddTransaction(month) },
                onOpen = onOpenTransaction,
                modifier = sidePadding
            )
        }
    }
    // Two columns on a large screen, where the cards sit beside each other
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(integerResource(R.integer.card_columns)),
        modifier = Modifier.fillMaxSize(),
        contentPadding = floatingBarPadding(),
        verticalItemSpacing = 12.dp
    ) {
        item(key = "hero") { HeroCarousel(state.overview, month) }
        // With nothing to list, the way to add comes first, beside the picture of an empty month
        if (state.recentTransactions.isEmpty()) recent()
        item(key = "budgets") {
            if (state.budgets.isEmpty()) {
                TopSpendingCard(state.overview.categoryChanges, month, onNavigateToBudgets, sidePadding)
            } else {
                BudgetsCard(state.budgets, state.overview.overallPace, onNavigateToBudgets, sidePadding)
            }
        }
        if (state.recentTransactions.isNotEmpty()) recent()
    }
}
