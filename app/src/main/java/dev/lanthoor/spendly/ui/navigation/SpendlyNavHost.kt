package dev.lanthoor.spendly.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.feature.dashboard.api.DashboardFeatureEntry
import dev.lanthoor.spendly.feature.editor.api.AddTransactionFeatureEntry
import dev.lanthoor.spendly.feature.editor.api.EditTransactionFeatureEntry
import dev.lanthoor.spendly.feature.transactions.api.TransactionsFeatureEntry
import dev.lanthoor.spendly.ui.screens.accounts.AccountListScreen
import dev.lanthoor.spendly.ui.screens.analytics.AnalyticsScreen
import dev.lanthoor.spendly.ui.screens.budgets.BudgetListScreen
import dev.lanthoor.spendly.ui.screens.datamanagement.DataManagementScreen
import dev.lanthoor.spendly.ui.screens.recurring.RecurringTransactionListScreen
import dev.lanthoor.spendly.ui.screens.settings.AboutScreen
import dev.lanthoor.spendly.ui.screens.settings.SettingsLinks
import dev.lanthoor.spendly.ui.screens.settings.SettingsScreen
import java.time.YearMonth

/**
 * Main navigation host for the Spendly app.
 * Sets up all navigation routes and handles screen transitions.
 *
 * @param navController The navigation controller managing the back stack
 * @param onAddTransaction Opens the screen for a new expense or income, from the month being viewed if any
 * @param modifier Optional modifier for the NavHost
 */
@Composable
fun SpendlyNavHost(
    navController: NavHostController,
    onAddTransaction: (YearMonth?) -> Unit,
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Dashboard.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        spendlyDestinations(navController, onAddTransaction)
    }
}

internal fun NavGraphBuilder.spendlyDestinations(
    navController: NavHostController,
    onAddTransaction: (YearMonth?) -> Unit
) {
    // Dashboard (Home) Screen
    page(Screen.Dashboard.route, width = R.dimen.page_width_two_columns) {
        DashboardFeatureEntry(
            onNavigateToBudgets = {
                navController.navigate(Screen.BudgetList.route)
            },
            onNavigateToTransactions = { navController.openMain(Screen.AllTransactions) },
            onAddTransaction = onAddTransaction,
            onOpenTransaction = navController::openTransaction
        )
    }

    // All Transactions Screen (combined expenses and income)
    page(Screen.AllTransactions.route) {
        TransactionsFeatureEntry(
            onAddTransaction = { onAddTransaction(null) },
            onOpenTransaction = navController::openTransaction
        )
    }

    // New expense or income
    page(Screen.AddTransaction.route, Screen.AddTransaction.arguments, R.dimen.page_width_two_columns) { entry ->
        AddTransactionFeatureEntry(onClose = { navController.close(entry) })
    }

    page(
        route = Screen.EditExpense.route,
        arguments = listOf(navArgument(Screen.EditExpense.ARG_EXPENSE_ID) { type = NavType.LongType })
    ) { entry -> EditTransactionFeatureEntry(TransactionType.EXPENSE, onClose = { navController.close(entry) }) }

    page(
        route = Screen.EditIncome.route,
        arguments = listOf(navArgument(Screen.EditIncome.ARG_INCOME_ID) { type = NavType.LongType })
    ) { entry -> EditTransactionFeatureEntry(TransactionType.INCOME, onClose = { navController.close(entry) }) }

    // Analytics Screen
    page(Screen.Analytics.route, width = R.dimen.page_width_two_columns) {
        AnalyticsScreen(onAddTransaction = onAddTransaction)
    }

    // Settings Screen
    page(Screen.Settings.route) {
        SettingsScreen(
            SettingsLinks(
                onAccounts = { navController.navigate(Screen.AccountList.route) },
                onBudgets = { navController.navigate(Screen.BudgetList.route) },
                onRecurring = { navController.navigate(Screen.RecurringTransactionList.route) },
                onImportExport = { navController.navigate(Screen.DataManagement.route) },
                onAbout = { navController.navigate(Screen.About.route) }
            )
        )
    }

    page(Screen.About.route) { entry -> AboutScreen(onBack = { navController.close(entry) }) }

    page(Screen.AccountList.route) { entry -> AccountListScreen(onBack = { navController.close(entry) }) }

    page(Screen.BudgetList.route) { entry -> BudgetListScreen(onBack = { navController.close(entry) }) }

    page(Screen.RecurringTransactionList.route) { entry ->
        RecurringTransactionListScreen(onBack = { navController.close(entry) })
    }

    page(Screen.DataManagement.route) { entry -> DataManagementScreen(onBack = { navController.close(entry) }) }
}

/** Switches between main screens. Each keeps its place, and back always leads to the Dashboard. */
internal fun NavHostController.openMain(screen: Screen) {
    navigate(screen.route) {
        popUpTo(Screen.Dashboard.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Leaves [entry], and does nothing when asked again while it is already closing. */
private fun NavHostController.close(entry: NavBackStackEntry) {
    if (currentBackStackEntry == entry) popBackStack()
}

private fun NavHostController.openTransaction(transaction: RecentTransaction) {
    navigate(
        when (transaction) {
            is RecentTransaction.ExpenseTransaction -> Screen.EditExpense.createRoute(transaction.expense.id)
            is RecentTransaction.IncomeTransaction -> Screen.EditIncome.createRoute(transaction.income.id)
        }
    )
}
