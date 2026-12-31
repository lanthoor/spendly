package dev.lanthoor.spendly.domain.usecase.recurring

import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import kotlinx.coroutines.flow.first
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

import dev.lanthoor.spendly.core.model.finance.IncomeSource

/**
 * Processor for recurring transactions.
 * Handles automatic creation of expenses/income based on recurring schedules.
 *
 * Design decision: Transactions are auto-created without prompts and are fully editable/deletable.
 */
@Singleton
class RecurringTransactionProcessor @Inject constructor(
    private val recurringTransactionRepository: RecurringTransactionRepository,
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository
) {

    /**
     * Processes all recurring transactions that are due.
     * Creates new expense/income records and updates next occurrence dates.
     *
     * @param currentDate Current timestamp in milliseconds
     */
    suspend fun processRecurringTransactions(currentDate: Long = System.currentTimeMillis()) {
        // Get all recurring transactions
        val recurringTransactions =
            recurringTransactionRepository.getAllRecurringTransactions().first()

        for (listed in recurringTransactions) {
            if (listed.nextDate <= endOfDay(currentDate)) {
                // One step, so a run that overlaps another, or stops halfway, cannot add anything twice
                recurringTransactionRepository.inTransaction { addDue(listed.id, currentDate) }
            }
        }
    }

    private suspend fun addDue(id: Long, currentDate: Long) {
        // Read again: another run or an edit may have changed it since it was listed
        val transaction = recurringTransactionRepository.getRecurringTransactionById(id).first()
        // A recurring date is a day, so it is due from the start of that day
        val dueBy = endOfDay(currentDate)
        if (transaction == null || transaction.nextDate > dueBy) return

        // Months shorter than this day use their last day; the months after go back to it
        val dayOfMonth = transaction.dayOfMonth.takeIf { it > 0 } ?: dayOfMonth(transaction.nextDate)

        // Counted from the scheduled date, never from the day this runs
        val following = { date: Long -> calculateNextDate(date, transaction.frequency, dayOfMonth) }
        val due = generateSequence(transaction.nextDate, following).takeWhile { it <= dueBy }.toList()

        // One never processed gets only its first occurrence. The others get the last 3 months.
        val threeMonthsAgo = Calendar.getInstance().apply {
            timeInMillis = currentDate
            add(Calendar.MONTH, -3)
        }.timeInMillis
        val missedOccurrences =
            if (transaction.lastProcessed == null) due.take(1) else due.filter { it >= threeMonthsAgo }

        // Create transactions for each missed occurrence
        for (occurrenceDate in missedOccurrences) {
            createTransaction(
                transaction = transaction,
                occurrenceDate = occurrenceDate
            )
        }

        recurringTransactionRepository.updateRecurringTransaction(
            transaction.copy(
                nextDate = following(due.last()),
                lastProcessed = currentDate,
                dayOfMonth = dayOfMonth
            )
        )
    }

    /**
     * Creates an expense or income based on the recurring transaction.
     */
    private suspend fun createTransaction(
        transaction: dev.lanthoor.spendly.domain.model.RecurringTransaction,
        occurrenceDate: Long
    ) {
        when (transaction.transactionType) {
            "EXPENSE" -> {
                val expense = Expense(
                    id = 0L, // Auto-generate
                    amount = transaction.amount,
                    categoryId = transaction.categoryId,
                    date = occurrenceDate,
                    description = transaction.description,
                    accountId = transaction.accountId,
                    createdAt = System.currentTimeMillis(),
                    modifiedAt = System.currentTimeMillis()
                )
                expenseRepository.insertExpense(expense)
            }

            "INCOME" -> {
                val income = Income(
                    id = 0L, // Auto-generate
                    amount = transaction.amount,
                    categoryId = transaction.categoryId, // Use recurring transaction's category
                    source = IncomeSource.OTHER, // Default source for recurring income
                    date = occurrenceDate,
                    description = transaction.description,
                    accountId = transaction.accountId,
                    isRecurring = false, // The created transaction is not recurring itself
                    linkedExpenseId = null,
                    createdAt = System.currentTimeMillis(),
                    modifiedAt = System.currentTimeMillis()
                )
                incomeRepository.insertIncome(income)
            }
        }
    }

    /**
     * Calculates the occurrence after [date]. A monthly one falls on [dayOfMonth], or on the last day of
     * a month too short for it.
     */
    private fun calculateNextDate(date: Long, frequency: String, dayOfMonth: Int): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = date
        }

        when (frequency.uppercase()) {
            "DAILY" -> calendar.add(Calendar.DAY_OF_MONTH, 1)

            "WEEKLY" -> calendar.add(Calendar.WEEK_OF_YEAR, 1)

            // "MONTHLY", and anything unknown
            else -> {
                calendar.add(Calendar.MONTH, 1)
                val lastDay = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                calendar.set(Calendar.DAY_OF_MONTH, minOf(dayOfMonth, lastDay))
            }
        }

        return calendar.timeInMillis
    }

    private fun dayOfMonth(date: Long): Int =
        Calendar.getInstance().apply { timeInMillis = date }.get(Calendar.DAY_OF_MONTH)

    private fun endOfDay(date: Long): Long = Calendar.getInstance().apply {
        timeInMillis = date
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}
