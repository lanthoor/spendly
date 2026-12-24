package dev.lanthoor.spendly.data.repository

import android.content.ContextWrapper
import dev.lanthoor.spendly.data.local.dao.ExpenseDao
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.entities.ExpenseEntity
import dev.lanthoor.spendly.data.local.entities.IncomeEntity
import dev.lanthoor.spendly.data.local.entities.ReceiptEntity
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** What is written has to be read back the same, field by field. */
class TransactionRepositoriesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var storedExpense: ExpenseEntity? = null
    private var storedIncome: IncomeEntity? = null
    private val expenses = ExpenseRepositoryImpl(object : ExpenseDao by unused() {
        override suspend fun insert(expense: ExpenseEntity) = expense.id.also { storedExpense = expense }
        override suspend fun update(expense: ExpenseEntity) { storedExpense = expense }
        override fun getExpenseById(id: Long) = flowOf(storedExpense?.takeIf { it.id == id })
        override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) {
            storedExpense = storedExpense?.takeIf { it.id == id }?.copy(smsReviewed = reviewed)
        }
    }, object : ReceiptDao by unused() {
        override fun getReceiptsByExpense(expenseId: Long) = flowOf(emptyList<ReceiptEntity>())
    }, ContextWrapper(null))
    private val incomes = IncomeRepositoryImpl(object : IncomeDao by unused() {
        override suspend fun insert(income: IncomeEntity) = income.id.also { storedIncome = income }
        override suspend fun update(income: IncomeEntity) { storedIncome = income }
        override fun getIncomeById(id: Long) = flowOf(storedIncome?.takeIf { it.id == id })
        override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) {
            storedIncome = storedIncome?.takeIf { it.id == id }?.copy(smsReviewed = reviewed)
        }
    })

    @Test
    fun `an expense from an SMS waits to be checked until someone does`() = runTest {
        val expense = smsExpense(4).copy(smsConfidence = 0.9f, smsSourceId = 3)
        expenses.insertExpense(expense)
        assertEquals(expense, expenses.getExpenseById(4).first())
        expenses.setSmsReviewed(4, true)
        assertEquals(expense.copy(smsReviewed = true), expenses.getExpenseById(4).first())
        expenses.updateExpense(expense.copy(amount = 5))
        assertEquals(expense.copy(amount = 5), expenses.getExpenseById(4).first())
    }

    @Test
    fun `deleting an expense or a receipt removes the file`() = runTest {
        val context = object : ContextWrapper(null) {
            override fun getFilesDir(): File = folder.root
        }
        val files = folder.newFolder("receipts")
        val first = File(files, "one.pdf").apply { writeText("bill") }
        val second = File(files, "two.pdf").apply { writeText("bill") }
        val receiptDao = object : ReceiptDao by unused() {
            override fun getReceiptsByExpense(expenseId: Long) =
                flowOf(listOf(ReceiptEntity(1, expenseId, "receipts/one.pdf", "PDF", 4, false, 1)))

            override suspend fun delete(receipt: ReceiptEntity) = Unit
        }
        val expenseDao = object : ExpenseDao by unused() {
            override suspend fun delete(expense: ExpenseEntity) = Unit
        }

        ExpenseRepositoryImpl(expenseDao, receiptDao, context).deleteExpense(smsExpense(4))
        ReceiptRepositoryImpl(receiptDao, context)
            .deleteReceipt(Receipt(2, 4, "receipts/two.pdf", "PDF", 4, false))

        assertFalse(first.exists())
        assertFalse(second.exists())
    }

    @Test
    fun `an expense that cannot be deleted keeps its file`() = runTest {
        val context = object : ContextWrapper(null) {
            override fun getFilesDir(): File = folder.root
        }
        val file = File(folder.newFolder("receipts"), "one.pdf").apply { writeText("bill") }
        val repository = ExpenseRepositoryImpl(object : ExpenseDao by unused() {
            override suspend fun delete(expense: ExpenseEntity) = throw IOException("full")
        }, object : ReceiptDao by unused() {
            override fun getReceiptsByExpense(expenseId: Long) =
                flowOf(listOf(ReceiptEntity(1, expenseId, "receipts/one.pdf", "PDF", 4, false, 1)))
        }, context)

        assertTrue(runCatching { repository.deleteExpense(smsExpense(4)) }.isFailure)
        assertTrue(file.exists())
    }

    @Test
    fun `so does an income`() = runTest {
        val income = income(6, 500).copy(smsBody = "Rs.500 credited", smsReviewed = false, linkedExpenseId = 4)
        incomes.insertIncome(income)
        assertEquals(income, incomes.getIncomeById(6).first())
        incomes.setSmsReviewed(6, true)
        assertEquals(income.copy(smsReviewed = true), incomes.getIncomeById(6).first())
        incomes.updateIncome(income.copy(amount = 5))
        assertEquals(income.copy(amount = 5), incomes.getIncomeById(6).first())
    }
}
