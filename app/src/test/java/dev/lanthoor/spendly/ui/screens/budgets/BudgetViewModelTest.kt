package dev.lanthoor.spendly.ui.screens.budgets

import dev.lanthoor.spendly.testing.FakeIncomes
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.afterRestart
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.ui.components.FormEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth

class BudgetViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val lastMonth = YearMonth.now().minusMonths(1)
    private val overall = Budget(1, null, 1_000_000, lastMonth.monthValue, lastMonth.year)
    private val food = Budget(2, 1, 200_000, lastMonth.monthValue, lastMonth.year)
    private val budgets = FakeBudgets(overall, food)
    private val saved = SavedStateHandle()
    private val viewModel by lazy { viewModel(saved) }

    private fun viewModel(state: SavedStateHandle) =
        BudgetViewModel(
            state,
            budgets,
            FakeCategories(),
            FakeExpenses(expense(1, 500), expense(2, 300, categoryId = 2)), FakeIncomes(),
            BuildBudgetListStateUseCase()
        )

    private fun success() = viewModel.state.await { it is BudgetListState.Success } as BudgetListState.Success

    @Test
    fun `last month's budgets carry on and count this month's spending`() {
        val state = success()
        assertEquals(80_000L, state.overall?.currentSpent)
        assertEquals(920_000L, state.pace?.left)
        assertEquals(listOf(50_000L), state.byCategory.map { it.currentSpent })
        assertEquals(setOf(overall, food), state.budgets.toSet())
    }

    @Test
    fun `a new budget starts with the first thing that has none`() {
        success()
        viewModel.openNew()
        assertEquals(2L, viewModel.form.value?.categoryId)
    }

    @Test
    fun `a changed budget is saved for this month`() {
        viewModel.open(food)
        viewModel.update { it.copy(amount = "2500") }
        viewModel.save()
        assertEquals(FormEvent.SAVED, viewModel.events.await())
        val saved = budgets.table.all.last()
        assertEquals(250_000L, saved.amount)
        assertEquals(YearMonth.now(), YearMonth.of(saved.year, saved.month))
        assertNull(viewModel.form.value)
    }

    @Test
    fun `nothing is saved without an amount`() {
        viewModel.open(food)
        viewModel.update { it.copy(amount = "") }
        viewModel.save()
        assertEquals(listOf(overall, food), budgets.table.all)
        assertFalse(viewModel.form.value!!.isBusy)
    }

    @Test
    fun `deleting removes only the open budget, and a failure keeps the sheet open`() {
        viewModel.open(food)
        budgets.table.isBroken = true
        viewModel.delete()
        assertEquals(FormEvent.DELETE_FAILED, viewModel.events.await())
        budgets.table.isBroken = false
        viewModel.delete()
        assertEquals(FormEvent.DELETED, viewModel.events.await())
        assertEquals(listOf(overall), budgets.table.all)
    }

    @Test
    fun `a failure to load can be tried again`() {
        budgets.table.isBroken = true
        viewModel.state.await { it is BudgetListState.Error }
        budgets.table.isBroken = false
        viewModel.retry()
        success()
    }

    @Test
    fun `a sheet that was closed saves and deletes nothing`() {
        viewModel.update { it.copy(amount = "1") }
        viewModel.save()
        viewModel.delete()
        assertNull(viewModel.form.value)
        assertEquals(listOf(overall, food), budgets.table.all)
    }

    @Test
    fun `without an open sheet nothing is changed`() {
        viewModel.update { it.copy(amount = "5") }
        viewModel.save()
        viewModel.delete()
        assertNull(viewModel.form.value)
        assertEquals(listOf(overall, food), budgets.table.all)
    }

    @Test
    fun `a second tap on delete does nothing while the first is busy`() {
        viewModel.open(food)
        viewModel.update { it.copy(isBusy = true) }
        viewModel.delete()
        assertEquals(listOf(overall, food), budgets.table.all)
    }

    @Test
    fun `a new budget is added for this month`() {
        success()
        viewModel.openNew()
        viewModel.update { it.copy(amount = "900") }
        viewModel.save()
        assertEquals(FormEvent.ADDED, viewModel.events.await())
        val added = budgets.table.all.last()
        assertEquals(2L to 90_000L, added.categoryId to added.amount)
        assertEquals(YearMonth.now(), YearMonth.of(added.year, added.month))
    }

    @Test
    fun `no new budget opens before the list has loaded`() {
        budgets.table.isBroken = true
        viewModel.state.await { it is BudgetListState.Error }
        viewModel.openNew()
        assertNull(viewModel.form.value)
    }

    @Test
    fun `a half-filled budget comes back after Android closed the app`() {
        success()
        viewModel.openNew()
        viewModel.update { it.copy(amount = "300") }
        val restored = viewModel(saved.afterRestart()).form.value!!
        assertEquals(viewModel.form.value, restored)
        assertTrue(restored.isChanged)
    }

    @Test
    fun `an edit comes back, and a closed one does not`() {
        viewModel.open(food)
        viewModel.update { it.copy(categoryId = 3) }
        val restored = viewModel(saved.afterRestart()).form.await { it != null }!!
        assertEquals(viewModel.form.value, restored)
        viewModel.close()
        assertNull(viewModel(saved.afterRestart()).form.value)
    }
}
