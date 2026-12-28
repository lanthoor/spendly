package dev.lanthoor.spendly.feature.dashboard.api

import androidx.compose.runtime.Composable
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.ui.screens.dashboard.DashboardScreen
import java.time.YearMonth

@Composable
fun DashboardFeatureEntry(
    onNavigateToBudgets: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onAddTransaction: (YearMonth) -> Unit,
    onOpenTransaction: (RecentTransaction) -> Unit
) {
    DashboardScreen(
        onNavigateToBudgets = onNavigateToBudgets,
        onNavigateToTransactions = onNavigateToTransactions,
        onAddTransaction = onAddTransaction,
        onOpenTransaction = onOpenTransaction
    )
}
