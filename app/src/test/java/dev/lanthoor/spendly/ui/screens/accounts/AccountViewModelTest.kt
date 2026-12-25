package dev.lanthoor.spendly.ui.screens.accounts

import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.afterRestart
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.recurring
import dev.lanthoor.spendly.ui.components.FormEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AccountViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val main = Account.PREDEFINED.first()
    private val travel = main.copy(id = 7, name = "Travel card", isCustom = true)
    private val accounts = FakeAccounts(main, travel)
    private val saved = SavedStateHandle()
    private val viewModel by lazy { viewModel(saved) }

    private fun viewModel(state: SavedStateHandle) =
        AccountViewModel(
            state,
            accounts,
            FakeExpenses(expense(1, 10, accountId = 7), expense(2, 10, accountId = 7), expense(3, 10)),
            FakeIncomes(income(1, 10, accountId = 7)),
            FakeRecurring(recurring(1, accountId = 7))
        )

    private fun success() = viewModel.state.await { it is AccountListState.Success } as AccountListState.Success

    @Test
    fun `each account counts what is recorded in it`() {
        val (first, second) = success().accounts
        assertEquals(1, first.transactionCount)
        assertEquals(AccountSummary(travel, expenseCount = 2, incomeCount = 1, recurringCount = 1), second)
    }

    @Test
    fun `a failure to load can be tried again`() {
        accounts.table.isBroken = true
        assertEquals(AccountListState.Error, viewModel.state.await { it !is AccountListState.Loading })
        accounts.table.isBroken = false
        viewModel.retry()
        assertEquals(2, success().accounts.size)
    }

    @Test
    fun `a taken name is refused and nothing is saved`() {
        viewModel.open()
        viewModel.update { it.copy(name = " Travel card ") }
        viewModel.save()
        assertTrue(viewModel.form.value!!.isNameTaken)
        assertFalse(viewModel.form.value!!.isBusy)
        assertEquals(2, accounts.table.all.size)
    }

    @Test
    fun `an account keeps its own name when it is changed`() {
        viewModel.open(travel)
        viewModel.update { it.copy(color = 5) }
        viewModel.save()
        assertEquals(FormEvent.SAVED, viewModel.events.await())
        assertEquals(5, accounts.table.all.last().color)
        assertNull(viewModel.form.value)
    }

    @Test
    fun `a new account is added`() {
        viewModel.open()
        viewModel.update { it.copy(name = "Cash box") }
        viewModel.save()
        assertEquals(FormEvent.ADDED, viewModel.events.await())
        assertEquals("Cash box", accounts.table.all.last().name)
    }

    @Test
    fun `deleting passes on the account that takes over`() {
        viewModel.open(travel)
        viewModel.delete(replacementId = 1)
        assertEquals(FormEvent.DELETED, viewModel.events.await())
        assertEquals(7L to 1L, accounts.deletedInto)
    }

    @Test
    fun `the sheet stays open when saving or deleting fails`() {
        viewModel.open(travel)
        accounts.table.isBroken = true
        viewModel.save()
        assertEquals(FormEvent.SAVE_FAILED, viewModel.events.await())
        viewModel.delete(replacementId = 1)
        assertEquals(FormEvent.DELETE_FAILED, viewModel.events.await())
        assertFalse(viewModel.form.value!!.isBusy)
    }

    @Test
    fun `without an open sheet nothing is changed`() {
        viewModel.update { it.copy(color = 5) }
        viewModel.save()
        viewModel.delete(replacementId = 1)
        assertNull(viewModel.form.value)
        assertEquals(listOf(main, travel), accounts.table.all)
    }

    @Test
    fun `an account without a name is not saved`() {
        viewModel.open()
        viewModel.save()
        assertFalse(viewModel.form.value!!.isBusy)
        assertEquals(listOf(main, travel), accounts.table.all)
    }

    @Test
    fun `a half-filled account comes back after Android closed the app`() {
        viewModel.open()
        viewModel.update { it.copy(name = "Joint", type = AccountType.WALLET, color = ACCOUNT_COLORS.last()) }
        val restored = viewModel(saved.afterRestart()).form.value!!
        assertEquals(viewModel.form.value, restored)
        assertTrue(restored.isChanged)
    }

    @Test
    fun `an edit comes back over the account as it is saved now`() {
        viewModel.open(travel)
        viewModel.update { it.copy(name = "Trips") }
        val renamedElsewhere = travel.copy(color = ACCOUNT_COLORS.last())
        accounts.table.replace(renamedElsewhere)
        val restored = viewModel(saved.afterRestart()).form.await { it != null }!!
        assertEquals(AccountForm(renamedElsewhere, name = "Trips"), restored)
    }

    @Test
    fun `a closed or saved account does not come back`() {
        viewModel.open(travel)
        viewModel.close()
        assertNull(viewModel(saved.afterRestart()).form.value)
        viewModel.open()
        viewModel.update { it.copy(name = "Joint") }
        viewModel.save()
        assertEquals(FormEvent.ADDED, viewModel.events.await())
        assertNull(viewModel(saved.afterRestart()).form.value)
    }

    @Test
    fun `an account deleted meanwhile stays closed`() {
        viewModel.open(travel)
        accounts.table.remove(travel.id)
        val state = saved.afterRestart()
        assertNull(viewModel(state).form.value)
        assertFalse(ACCOUNT_SHEET.isOpen(state))
    }

    @Test
    fun `failing to read the account leaves the sheet closed`() {
        viewModel.open(travel)
        accounts.table.isBroken = true
        assertNull(viewModel(saved.afterRestart()).form.value)
    }
}
