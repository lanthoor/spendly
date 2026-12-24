package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.recurring
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurringTransactionProcessorTest {
    private val expenses = FakeExpenses()
    private val incomes = FakeIncomes()

    private fun recurring(frequency: String, next: LocalDate, last: LocalDate? = null) =
        recurring(1).copy(frequency = frequency, nextDate = next.startMillis(), lastProcessed = last?.startMillis())

    private fun process(row: RecurringTransaction, on: LocalDate): FakeRecurring {
        val table = FakeRecurring(row)
        runBlocking {
            RecurringTransactionProcessor(table, expenses, incomes).processRecurringTransactions(on.startMillis())
        }
        return table
    }

    private fun FakeRecurring.next() = table.all.single().nextDate.toLocalDate()

    @Test
    fun `one that is due is added, and comes back after its time`() {
        val day = LocalDate.of(2026, 3, 10)
        assertEquals(LocalDate.of(2026, 3, 11), process(recurring("DAILY", day), day).next())
        assertEquals(LocalDate.of(2026, 3, 17), process(recurring("WEEKLY", day), day).next())
        assertEquals(LocalDate.of(2026, 4, 10), process(recurring("MONTHLY", day), day).next())
        assertEquals(LocalDate.of(2026, 4, 10), process(recurring("SOMETIMES", day), day).next())
        assertEquals(4, expenses.table.all.size)
        val added = expenses.table.all.first()
        assertEquals(listOf(50_000L, 3L, 1L), listOf(added.amount, added.categoryId, added.accountId))
        assertEquals("Rent" to day, added.description to added.date.toLocalDate())
    }

    @Test
    fun `the end of a long month becomes the end of a short one`() {
        val day = LocalDate.of(2026, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 28), process(recurring("MONTHLY", day), day).next())
    }

    @Test
    fun `one that is not due yet is left alone`() {
        val row = recurring("DAILY", LocalDate.of(2026, 3, 11))
        assertEquals(listOf(row), process(row, on = LocalDate.of(2026, 3, 10)).table.all)
        assertTrue(expenses.table.all.isEmpty())
    }

    @Test
    fun `missed days are added too`() {
        val row = recurring("DAILY", next = LocalDate.of(2026, 3, 8), last = LocalDate.of(2026, 3, 7))
        process(row, on = LocalDate.of(2026, 3, 10))
        assertEquals(listOf(8, 9, 10), expenses.table.all.map { it.date.toLocalDate().dayOfMonth })
    }

    @Test
    fun `what was missed more than three months ago is not added`() {
        val row = recurring("MONTHLY", next = LocalDate.of(2025, 9, 10), last = LocalDate.of(2025, 8, 10))
        process(row, on = LocalDate.of(2026, 3, 10))
        assertEquals(listOf(12, 1, 2, 3), expenses.table.all.map { it.date.toLocalDate().monthValue })
    }

    @Test
    fun `one that changed or went after it was listed is left alone`() = runBlocking {
        val day = LocalDate.of(2026, 3, 10)
        val listed = recurring("DAILY", day)
        for (now in listOf(listed.copy(nextDate = day.plusDays(1).startMillis()), null)) {
            val table = FakeRecurring(listed)
            val changing = object : RecurringTransactionRepository by table {
                override suspend fun inTransaction(block: suspend () -> Unit) {
                    if (now == null) table.table.remove(listed.id) else table.table.replace(now)
                    block()
                }
            }

            RecurringTransactionProcessor(changing, expenses, incomes).processRecurringTransactions(day.startMillis())

            assertEquals(listOfNotNull(now), table.table.all)
        }
        assertTrue(expenses.table.all.isEmpty())
    }

    @Test
    fun `income is added as income`() {
        val day = LocalDate.of(2026, 3, 10)
        process(recurring("MONTHLY", day).copy(transactionType = "INCOME", categoryId = 101), day)
        val added = incomes.table.all.single()
        assertEquals(50_000L to 101L, added.amount to added.categoryId)
        assertTrue(expenses.table.all.isEmpty())
    }
}
