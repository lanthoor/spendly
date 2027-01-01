package dev.lanthoor.spendly.ui.navigation

import dev.lanthoor.spendly.core.time.AppClock
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth

/**
 * The places the app can go. Each one is its own route, and the values it carries reach the screen's
 * view model under their property names.
 */
sealed interface Screen {
    /** Spending overview, recent transactions and budget status. */
    @Serializable
    data object Dashboard : Screen

    /** Expenses and income in one list. */
    @Serializable
    data object AllTransactions : Screen

    /**
     * One form for a new expense or income.
     *
     * @param day The day it opens with, as days since 1970; today without one
     */
    @Serializable
    data class AddTransaction(val day: Long = NO_DAY) : Screen {
        companion object {
            const val NO_DAY = -1L

            /**
             * Adding from a month that is over starts on its last day, so that the new entry shows in the
             * month on screen. Otherwise it starts today.
             */
            fun from(viewed: YearMonth? = null, today: LocalDate = AppClock.today()): AddTransaction =
                if (viewed == null || viewed >= YearMonth.from(today)) {
                    AddTransaction()
                } else {
                    AddTransaction(viewed.atEndOfMonth().toEpochDay())
                }
        }
    }

    @Serializable
    data class EditExpense(val expenseId: Long) : Screen

    @Serializable
    data class EditIncome(val incomeId: Long) : Screen

    @Serializable
    data object Analytics : Screen

    @Serializable
    data object Settings : Screen

    @Serializable
    data object AccountList : Screen

    @Serializable
    data object CategoryList : Screen

    @Serializable
    data object BudgetList : Screen

    /** Adding and editing happen in sheets on this screen. */
    @Serializable
    data object RecurringTransactionList : Screen

    @Serializable
    data object About : Screen

    /** Backup and restore. */
    @Serializable
    data object DataManagement : Screen
}
