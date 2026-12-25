package dev.lanthoor.spendly.data.repository

import androidx.room.InvalidationTracker
import dev.lanthoor.spendly.data.exportimport.RecurringTransactionExport
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.data.local.dao.BudgetDao
import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.dao.ExpenseDao
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.dao.RecurringTransactionDao
import dev.lanthoor.spendly.data.local.dao.TransactionAiEnrichmentDao
import dev.lanthoor.spendly.data.local.entities.RecurringTransactionEntity
import dev.lanthoor.spendly.testing.recurring
import dev.lanthoor.spendly.testing.unused
import java.io.IOException
import java.util.concurrent.Executor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** What a transaction saves and undoes is covered against a real database on the emulator. */
class RecurringTransactionRepositoryImplTest {
    private val database = RecordingDatabase()
    private val repository = RecurringTransactionRepositoryImpl(unused(), database)

    @Test
    fun `work done in a transaction is committed`() = runBlocking {
        repository.inTransaction { database.steps += "work" }

        assertEquals(listOf("begin", "work", "commit", "end"), database.steps)
    }

    @Test
    fun `work that fails is not committed`() {
        assertThrows(IOException::class.java) {
            runBlocking { repository.inTransaction { throw IOException("stopped") } }
        }

        assertEquals(listOf("begin", "end"), database.steps)
    }

    @Test
    fun `the day of the month is saved and read back`() = runBlocking {
        var stored: RecurringTransactionEntity? = null
        val saving = RecurringTransactionRepositoryImpl(object : RecurringTransactionDao by unused() {
            override suspend fun insert(recurringTransaction: RecurringTransactionEntity): Long {
                stored = recurringTransaction
                return 1
            }

            override fun getRecurringTransactionById(id: Long) = flowOf(stored)
        }, database)
        val rent = recurring(1).copy(dayOfMonth = 31)

        saving.insertRecurringTransaction(rent)

        assertEquals(rent, saving.getRecurringTransactionById(1).first())
    }

    @Test
    fun `a backup keeps the day of the month, and an older one without it can still be read`() {
        val entity = RecurringTransactionEntity(
            id = 1, transactionType = "EXPENSE", amount = 1, categoryId = 3, accountId = 1, description = "Rent",
            frequency = "MONTHLY", nextDate = 1, lastProcessed = null, createdAt = 1, modifiedAt = 1, dayOfMonth = 31
        )
        val mappings = IdMappings(mutableMapOf(3L to 3L), mutableMapOf(1L to 1L))
        val json = Json.encodeToString(entity.toExport())

        assertEquals(31, Json.decodeFromString<RecurringTransactionExport>(json).toEntity(mappings).dayOfMonth)
        val older = json.replace(",\"dayOfMonth\":31", "")
        assertEquals(0, Json.decodeFromString<RecurringTransactionExport>(older).toEntity(mappings).dayOfMonth)
    }

    /** Notes where a transaction starts and ends. */
    private class RecordingDatabase : SpendlyDatabase() {
        val steps = mutableListOf<String>()
        override val transactionExecutor = Executor { it.run() }

        @Deprecated("Deprecated in Room")
        override fun beginTransaction() { steps += "begin" }

        @Deprecated("Deprecated in Room")
        override fun setTransactionSuccessful() { steps += "commit" }

        @Deprecated("Deprecated in Room")
        override fun endTransaction() { steps += "end" }

        override fun categoryDao() = unused<CategoryDao>()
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
}
