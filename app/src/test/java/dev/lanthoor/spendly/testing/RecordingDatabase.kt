package dev.lanthoor.spendly.testing

import androidx.room.InvalidationTracker
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.data.local.dao.BudgetDao
import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.dao.ExpenseDao
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.dao.RecurringTransactionDao
import dev.lanthoor.spendly.data.local.dao.TransactionAiEnrichmentDao
import java.util.concurrent.Executor

/** A database that only notes what its transactions do. */
class RecordingDatabase(private val categories: CategoryDao = unused()) : SpendlyDatabase() {
    val steps = mutableListOf<String>()
    override val transactionExecutor = Executor { it.run() }

    @Deprecated("Deprecated in Room")
    override fun beginTransaction() { steps += "begin" }

    @Deprecated("Deprecated in Room")
    override fun setTransactionSuccessful() { steps += "commit" }

    @Deprecated("Deprecated in Room")
    override fun endTransaction() { steps += "end" }

    override fun categoryDao() = categories
    override fun expenseDao() = unused<ExpenseDao>()
    override fun receiptDao() = unused<ReceiptDao>()
    override fun incomeDao() = unused<IncomeDao>()
    override fun budgetDao() = unused<BudgetDao>()
    override fun recurringTransactionDao() = unused<RecurringTransactionDao>()
    override fun accountDao() = unused<AccountDao>()
    override fun importedSmsDao() = unused<dev.lanthoor.spendly.data.local.dao.ImportedSmsDao>()
    override fun transactionAiEnrichmentDao() = unused<TransactionAiEnrichmentDao>()
    override fun createInvalidationTracker(): InvalidationTracker = InvalidationTracker(this, "unused")
    override fun clearAllTables() = Unit
}
