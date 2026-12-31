package dev.lanthoor.spendly.domain.usecase.recurring

import dev.lanthoor.spendly.utils.TestDataBuilders
import dev.lanthoor.spendly.utils.createTestDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.repository.ExpenseRepositoryImpl
import dev.lanthoor.spendly.data.repository.IncomeRepositoryImpl
import dev.lanthoor.spendly.data.repository.RecurringTransactionRepositoryImpl
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The processor against a real database, where overlapping and half-finished runs can happen. */
@RunWith(AndroidJUnit4::class)
class RecurringTransactionProcessorTest {
    private lateinit var database: SpendlyDatabase
    private lateinit var expenses: ExpenseRepository
    private val now = System.currentTimeMillis()
    private val twoDaysAgo = now - TimeUnit.DAYS.toMillis(2)

    @Before
    fun setUp() = runBlocking<Unit> {
        database = createTestDatabase()
        expenses = ExpenseRepositoryImpl(
            database.expenseDao(), database.receiptDao(), ApplicationProvider.getApplicationContext()
        )
        database.categoryDao().insert(TestDataBuilders.createTestCategoryEntity(id = 1))
        database.recurringTransactionDao().insert(
            TestDataBuilders.createTestRecurringTransactionEntity(
                frequency = "DAILY", nextDate = twoDaysAgo, lastProcessed = twoDaysAgo - 1
            )
        )
    }

    @After
    fun tearDown() = database.close()

    private fun processor(expenses: ExpenseRepository) = RecurringTransactionProcessor(
        RecurringTransactionRepositoryImpl(database.recurringTransactionDao(), database),
        expenses,
        IncomeRepositoryImpl(database.incomeDao())
    )

    private suspend fun added() = database.expenseDao().getAllExpenses().first().size

    @Test
    fun runsThatOverlapAddEachOccurrenceOnce() = runBlocking {
        withTimeout(10_000) {
            val processor = processor(expenses)
            val runs = List(4) { launch(Dispatchers.IO) { processor.processRecurringTransactions(now) } }
            runs.forEach { it.join() }
        }

        assertEquals(3, added())
    }

    @Test
    fun aRunThatStopsHalfwaySavesNothing_soTheNextAddsEachOnce() = runBlocking {
        val failsOnTheSecond = object : ExpenseRepository by expenses {
            var calls = 0
            override suspend fun insertExpense(expense: Expense): Long {
                if (++calls == 2) throw IOException("stopped")
                return expenses.insertExpense(expense)
            }
        }

        assertThrows(IOException::class.java) {
            runBlocking { processor(failsOnTheSecond).processRecurringTransactions(now) }
        }
        assertEquals(0, added())

        processor(expenses).processRecurringTransactions(now)
        assertEquals(3, added())
    }
}
