package dev.lanthoor.spendly.ui.navigation

import androidx.navigation.NavType
import androidx.navigation.navArgument
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.ui.screens.editor.TransactionEditorViewModel
import java.time.LocalDate
import java.time.YearMonth

/**
 * Defines all navigation routes in the app using a sealed class for type-safety.
 * Each screen has a unique route string used by Jetpack Compose Navigation.
 */
sealed class Screen(val route: String) {
    /**
     * Dashboard/Home screen - shows spending overview, recent transactions, and budget status
     */
    data object Dashboard : Screen("dashboard")

    /**
     * All transactions screen - shows combined list of expenses and income
     */
    data object AllTransactions : Screen("transactions")

    /**
     * Add screen - one form for a new expense or income
     * @param day The day it opens with, as days since 1970; today without one
     */
    data object AddTransaction : Screen("transactions/add?day={day}") {
        const val ARG_DAY = TransactionEditorViewModel.ARG_DAY
        private const val NO_DAY = -1L

        /** The day is left out when adding today. */
        val arguments = listOf(
            navArgument(ARG_DAY) {
                type = NavType.LongType
                defaultValue = NO_DAY
            }
        )

        /**
         * Adding from a month that is over starts on its last day, so that the new entry shows in the
         * month on screen. Otherwise it starts today.
         */
        fun createRoute(viewed: YearMonth? = null, today: LocalDate = AppClock.today()): String =
            if (viewed == null || viewed >= YearMonth.from(today)) {
                "transactions/add"
            } else {
                "transactions/add?$ARG_DAY=${viewed.atEndOfMonth().toEpochDay()}"
            }
    }

    /**
     * Edit expense screen - form for editing an existing expense
     * @param expenseId The ID of the expense to edit
     */
    data object EditExpense : Screen("expenses/edit/{expenseId}") {
        /**
         * Creates the route with the actual expense ID
         */
        fun createRoute(expenseId: Long): String = "expenses/edit/$expenseId"

        /**
         * Argument key for the expense ID
         */
        const val ARG_EXPENSE_ID = "expenseId"
    }

    /**
     * Edit income screen - form for editing an existing income
     * @param incomeId The ID of the income to edit
     */
    data object EditIncome : Screen("income/edit/{incomeId}") {
        /**
         * Creates the route with the actual income ID
         */
        fun createRoute(incomeId: Long): String = "income/edit/$incomeId"

        /**
         * Argument key for the income ID
         */
        const val ARG_INCOME_ID = "incomeId"
    }

    /**
     * Analytics screen - charts and insights about spending patterns
     */
    data object Analytics : Screen("analytics")

    /**
     * Settings screen - app preferences and configuration
     */
    data object Settings : Screen("settings")

    /**
     * Account management screen - list all accounts
     */
    data object AccountList : Screen("accounts")

    /**
     * Budget management screen - list all budgets
     */
    data object BudgetList : Screen("budgets")

    /**
     * Recurring transaction list screen - shows all recurring transactions
     * Add/Edit screens are shown as modal bottom sheets within this screen
     */
    data object RecurringTransactionList : Screen("recurring")

    /**
     * About screen - app version, description, and links
     */
    data object About : Screen("about")

    /**
     * Data Management screen - import/export functionality
     */
    data object DataManagement : Screen("data_management")
}
