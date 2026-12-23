package dev.lanthoor.spendly.feature.transactions.api

import androidx.compose.runtime.Composable
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.ui.screens.transactions.TransactionListScreen

@Composable
fun TransactionsFeatureEntry(
    onAddTransaction: () -> Unit,
    onOpenTransaction: (RecentTransaction) -> Unit
) {
    TransactionListScreen(
        onAddTransaction = onAddTransaction,
        onOpenTransaction = onOpenTransaction
    )
}
