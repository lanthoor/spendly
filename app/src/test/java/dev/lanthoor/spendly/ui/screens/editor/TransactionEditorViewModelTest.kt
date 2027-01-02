package dev.lanthoor.spendly.ui.screens.editor

import android.content.ContextWrapper
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.ReceiptRepository
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeReceipts
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.NEW_ID
import dev.lanthoor.spendly.testing.afterRestart
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import dev.lanthoor.spendly.testing.unused
import dev.lanthoor.spendly.utils.BudgetNotificationService
import dev.lanthoor.spendly.utils.ReceiptStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TransactionEditorViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val appScope = CoroutineScope(Job())
    private val expenses = FakeExpenses(expense(1, 400), smsExpense(2))
    private val incomes = FakeIncomes(income(5, 9_000))
    private val today = LocalDate.now()
    private val budgets = FakeBudgets(Budget(1, 1, 100_000, today.monthValue, today.year))
    private val receipts = object : ReceiptRepository by unused() {
        override fun getReceiptsByExpense(expenseId: Long) = flowOf(emptyList<Receipt>())
    }

    private fun editor(
        vararg route: Pair<String, Any>,
        repository: ExpenseRepository = expenses,
        receipts: ReceiptRepository = this.receipts,
        saved: SavedStateHandle = SavedStateHandle(route.toMap())
    ): TransactionEditorViewModel {
        val context = ContextWrapper(null)
        return TransactionEditorViewModel(
            savedState = saved,
            expenseRepository = repository,
            incomeRepository = incomes,
            receiptRepository = receipts,
            receiptStore = ReceiptStore(context, receipts),
            budgetNotificationService = BudgetNotificationService(context, budgets, expenses, incomes, FakeCategories()),
            appScope = appScope,
            categoryRepository = FakeCategories(),
            accountRepository = FakeAccounts(),
            budgetRepository = budgets
        )
    }

    @After
    fun stop() = appScope.coroutineContext[Job]!!.cancel()

    @Test
    fun `a new expense is saved with what was entered`() {
        val editor = editor()
        editor.update { it.copy(amount = "12.5", categoryId = 2, note = "Metro") }
        editor.save()
        assertEquals(EditorEvent.SAVED, editor.events.await())
        val saved = expenses.table.all.last()
        assertEquals(NEW_ID, saved.id)
        assertEquals(1_250L, saved.amount)
        assertEquals("Metro", saved.description)
        assertFalse(editor.isSaving.await { !it })
    }

    @Test
    fun `money received is saved as income, not as an expense`() {
        val editor = editor()
        editor.update { it.withType(TransactionType.INCOME).copy(amount = "300") }
        editor.save()
        assertEquals(EditorEvent.SAVED, editor.events.await())
        assertEquals(30_000L, incomes.table.all.last().amount)
        assertEquals(2, expenses.table.all.size)
    }

    @Test
    fun `nothing is saved without an amount or when the disk is full`() {
        val editor = editor()
        editor.save()
        assertEquals(EditorEvent.SAVE_FAILED, editor.events.await())
        editor.update { it.copy(amount = "10") }
        editor.choices.await { it.categories.isNotEmpty() }
        expenses.table.isBroken = true
        editor.isSaving.await { !it }
        editor.save()
        assertEquals(EditorEvent.SAVE_FAILED, editor.events.await())
        assertEquals(2, expenses.table.all.size)
    }

    @Test
    fun `changing an SMS expense also marks it as checked`() {
        val editor = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 2L)
        editor.status.await { it == EditorStatus.READY }
        assertEquals("10", editor.form.value.amount)
        editor.update { it.copy(amount = "11") }
        editor.save()
        assertEquals(EditorEvent.SAVED, editor.events.await())
        val saved = expenses.table.all.first { it.id == 2L }
        assertEquals(1_100L, saved.amount)
        assertTrue(saved.smsReviewed)
        assertEquals("Rs.10 spent", saved.smsBody)
    }

    @Test
    fun `the budget left does not count the expense being changed`() {
        val editor = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 1L)
        editor.status.await { it == EditorStatus.READY }
        // 1,000 less the other 10; its own 400 is left out
        assertEquals(99_000L, editor.budgetLeft.await { it != null })
        editor.update { it.withType(TransactionType.INCOME) }
        assertNull(editor.budgetLeft.await { it == null })
    }

    @Test
    fun `deleting removes the open income only`() {
        val editor = editor(TransactionEditorViewModel.ARG_INCOME_ID to 5L)
        editor.status.await { it == EditorStatus.READY }
        editor.delete()
        assertEquals(EditorEvent.DELETED, editor.events.await())
        assertTrue(incomes.table.all.isEmpty())
        assertEquals(2, expenses.table.all.size)
    }

    @Test
    fun `one that is gone is reported as not found`() {
        val editor = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 77L)
        assertEquals(EditorStatus.NOT_FOUND, editor.status.await { it != EditorStatus.LOADING })
    }

    @Test
    fun `a failed delete says so and keeps the income`() {
        val editor = editor(TransactionEditorViewModel.ARG_INCOME_ID to 5L)
        editor.status.await { it == EditorStatus.READY }
        incomes.table.isBroken = true
        editor.delete()
        assertEquals(EditorEvent.DELETE_FAILED, editor.events.await())
        assertEquals(1, incomes.table.all.size)
    }

    @Test
    fun `a receipt that cannot be removed says so`() {
        val editor = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 1L)
        editor.deleteReceipt(Receipt(1, 1, "receipts/one.jpg", "JPG", 10, false))
        assertEquals(EditorEvent.RECEIPT_DELETE_FAILED, editor.events.await())
    }

    @Test
    fun `the screen closes only when there is nothing left to do`() {
        val done = setOf(EditorEvent.SAVED, EditorEvent.SAVED_WITHOUT_RECEIPT, EditorEvent.DELETED)
        assertEquals(done, EditorEvent.entries.filter { it.isDone }.toSet())
    }

    @Test
    fun `a changed income replaces the old one`() {
        val editor = editor(TransactionEditorViewModel.ARG_INCOME_ID to 5L)
        editor.status.await { it == EditorStatus.READY }
        editor.update { it.copy(amount = "8000") }
        editor.save()
        assertEquals(EditorEvent.SAVED, editor.events.await())
        assertEquals(listOf(5L to 800_000L), incomes.table.all.map { it.id to it.amount })
    }

    @Test
    fun `income without an amount is not saved`() {
        val editor = editor()
        editor.update { it.withType(TransactionType.INCOME) }
        editor.save()
        assertEquals(EditorEvent.SAVE_FAILED, editor.events.await())
        assertEquals(1, incomes.table.all.size)
    }

    @Test
    fun `deleting removes the open expense only`() {
        val editor = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 1L)
        editor.status.await { it == EditorStatus.READY }
        editor.delete()
        assertEquals(EditorEvent.DELETED, editor.events.await())
        assertEquals(listOf(2L), expenses.table.all.map { it.id })
    }

    @Test
    fun `income that is gone is reported as not found`() {
        val editor = editor(TransactionEditorViewModel.ARG_INCOME_ID to 77L)
        assertEquals(EditorStatus.NOT_FOUND, editor.status.await { it != EditorStatus.LOADING })
    }

    @Test
    fun `saving twice adds one expense`() {
        val isFree = CompletableDeferred<Unit>()
        val slow = object : ExpenseRepository by expenses {
            override suspend fun insertExpense(expense: Expense): Long {
                isFree.await()
                return expenses.insertExpense(expense)
            }
        }
        val editor = editor(repository = slow)
        editor.update { it.copy(amount = "10") }
        editor.save()
        editor.save()
        isFree.complete(Unit)
        assertEquals(EditorEvent.SAVED, editor.events.await())
        editor.isSaving.await { !it }
        assertEquals(3, expenses.table.all.size)
    }

    @Test
    fun `a removed receipt leaves the expense's list`() {
        val receipt = Receipt(1, 1, "receipts/one.jpg", "JPG", 10, false)
        val saved = FakeReceipts(receipt)
        val editor = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 1L, receipts = saved)
        assertEquals(listOf(receipt), editor.receipts.await { it.isNotEmpty() })
        editor.deleteReceipt(receipt)
        editor.receipts.await { it.isEmpty() }
    }

    @Test
    fun `an untouched or restored form has nothing to lose`() {
        val blank = editor()
        assertFalse(blank.hasChanges(blank.form.value))
        blank.update { it.copy(amount = "12") }
        assertTrue(blank.hasChanges(blank.form.value))
        blank.update { it.copy(amount = "") }
        assertFalse(blank.hasChanges(blank.form.value))
        assertTrue(blank.hasChanges(blank.form.value, pendingReceipts = 1))
    }

    @Test
    fun `a saved transaction is compared with how it was loaded`() {
        val editor = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 1L)
        val loaded = editor.form.await { it.amount.isNotEmpty() }
        assertFalse(editor.hasChanges(loaded))

        editor.update { it.copy(note = "Tea") }
        assertTrue(editor.hasChanges(editor.form.value))
        editor.update { it.copy(note = loaded.note) }
        assertFalse(editor.hasChanges(editor.form.value))
    }

    @Test
    fun `once saved there is nothing left to lose`() {
        val editor = editor()
        editor.update { it.copy(amount = "12") }
        editor.save()
        editor.events.await { it == EditorEvent.SAVED }
        assertFalse(editor.hasChanges(editor.form.value))
    }

    @Test
    fun `a half-filled new transaction comes back after Android closed the app`() {
        val saved = SavedStateHandle()
        val editor = editor(saved = saved)
        editor.update {
            it.withType(TransactionType.INCOME).copy(amount = "12", note = "Cash", accountId = 2, date = 1_000L)
        }
        val restored = editor(saved = saved.afterRestart())
        assertEquals(editor.form.value, restored.form.value)
        assertTrue(restored.hasChanges(restored.form.value))
    }

    @Test
    fun `an untouched form comes back untouched, with the date it opened with`() {
        val saved = SavedStateHandle()
        val editor = editor(saved = saved)
        val restored = editor(saved = saved.afterRestart())
        assertEquals(editor.form.value, restored.form.value)
        assertFalse(restored.hasChanges(restored.form.value))
    }

    @Test
    fun `a new transaction opened for a day takes that day`() {
        val day = LocalDate.of(2026, 5, 31)
        val saved = SavedStateHandle(mapOf(TransactionEditorViewModel.ARG_DAY to day.toEpochDay()))
        val editor = editor(saved = saved)
        assertEquals(day, editor.form.value.date.toLocalDate())
        assertFalse(editor.hasChanges(editor.form.value))
        assertEquals(editor.form.value, editor(saved = saved.afterRestart()).form.value)
    }

    @Test
    fun `a new transaction opened without a day is dated today`() {
        val saved = SavedStateHandle(mapOf(TransactionEditorViewModel.ARG_DAY to -1L))
        assertEquals(LocalDate.now(), editor(saved = saved).form.value.date.toLocalDate())
    }

    @Test
    fun `an edit comes back over the saved transaction`() {
        val route = TransactionEditorViewModel.ARG_EXPENSE_ID to 1L
        val saved = SavedStateHandle(mapOf(route))
        val editor = editor(route, saved = saved)
        editor.status.await { it == EditorStatus.READY }
        editor.update { it.copy(amount = "99", categoryId = null) }
        val restored = editor(route, saved = saved.afterRestart())
        restored.status.await { it == EditorStatus.READY }
        assertEquals(editor.form.value, restored.form.value)
        assertTrue(restored.hasChanges(restored.form.value))
    }

    @Test
    fun `a saved transaction does not come back as a half-filled one`() {
        val saved = SavedStateHandle()
        val editor = editor(saved = saved)
        editor.update { it.copy(amount = "10") }
        editor.save()
        assertEquals(EditorEvent.SAVED, editor.events.await())
        assertEquals("", editor(saved = saved.afterRestart()).form.value.amount)
    }

    @Test
    fun `a failed save keeps what was typed`() {
        val saved = SavedStateHandle()
        val editor = editor(saved = saved)
        editor.update { it.copy(amount = "10") }
        editor.choices.await { it.categories.isNotEmpty() }
        expenses.table.isBroken = true
        editor.save()
        assertEquals(EditorEvent.SAVE_FAILED, editor.events.await())
        editor.isSaving.await { !it }
        assertEquals("10", editor(saved = saved.afterRestart()).form.value.amount)
    }

    @Test
    fun `removing the chosen receipts leaves what was typed`() {
        val editor = editor()
        editor.update { it.copy(amount = "10") }
        editor.clearPendingReceipts()
        assertTrue(editor.pendingReceipts.value.isEmpty())
        assertEquals("10", editor.form.value.amount)
    }

    @Test
    fun `a deleted transaction keeps nothing`() {
        val route = TransactionEditorViewModel.ARG_EXPENSE_ID to 1L
        val saved = SavedStateHandle(mapOf(route))
        val editor = editor(route, saved = saved)
        editor.status.await { it == EditorStatus.READY }
        editor.update { it.copy(amount = "99") }
        editor.delete()
        assertEquals(EditorEvent.DELETED, editor.events.await())
        assertFalse(saved.contains("form.amount"))
    }
}
