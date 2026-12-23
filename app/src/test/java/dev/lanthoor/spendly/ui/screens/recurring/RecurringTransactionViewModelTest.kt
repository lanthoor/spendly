package dev.lanthoor.spendly.ui.screens.recurring

import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.recurring
import dev.lanthoor.spendly.ui.components.FormEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecurringTransactionViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val rent = recurring(1)
    private val repository = FakeRecurring(rent)
    private val viewModel by lazy { RecurringTransactionViewModel(repository, FakeCategories(), FakeAccounts()) }

    @Test
    fun `one without a note is named after its category`() {
        viewModel.state.await { it is RecurringListState.Success }
        viewModel.openNew()
        viewModel.update { it.copy(amount = "250", categoryId = 7) }
        viewModel.save()
        assertEquals(FormEvent.ADDED, viewModel.events.await())
        val added = repository.table.all.last()
        assertEquals("Media", added.description)
        assertEquals(25_000L, added.amount)
        assertNull(viewModel.form.value)
    }

    @Test
    fun `a change is saved over the same one`() {
        viewModel.open(rent)
        viewModel.update { it.copy(amount = "600") }
        viewModel.save()
        assertEquals(FormEvent.SAVED, viewModel.events.await())
        assertEquals(listOf(1L to 60_000L), repository.table.all.map { it.id to it.amount })
    }

    @Test
    fun `a failed delete keeps it, and the next try removes it`() {
        viewModel.open(rent)
        repository.table.isBroken = true
        viewModel.delete()
        assertEquals(FormEvent.DELETE_FAILED, viewModel.events.await())
        assertEquals(listOf(rent), repository.table.all)
        repository.table.isBroken = false
        viewModel.delete()
        assertEquals(FormEvent.DELETED, viewModel.events.await())
        assertTrue(repository.table.all.isEmpty())
    }

    @Test
    fun `a failure to load can be tried again`() {
        repository.table.isBroken = true
        assertEquals(RecurringListState.Error, viewModel.state.await { it !is RecurringListState.Loading })
        repository.table.isBroken = false
        viewModel.retry()
        viewModel.state.await { it is RecurringListState.Success }
    }

    @Test
    fun `it can be saved once there is an amount`() {
        viewModel.openNew()
        assertFalse(viewModel.form.value!!.canSave)
        viewModel.update { it.copy(amount = "250") }
        assertTrue(viewModel.form.value!!.canSave)
        assertFalse(viewModel.form.value!!.copy(isBusy = true).canSave)
    }

    @Test
    fun `without an open sheet nothing is changed`() {
        viewModel.update { it.copy(amount = "5") }
        viewModel.save()
        viewModel.delete()
        assertNull(viewModel.form.value)
        assertEquals(listOf(rent), repository.table.all)
    }

    @Test
    fun `a second tap on delete does nothing while the first is busy`() {
        viewModel.open(rent)
        viewModel.update { it.copy(isBusy = true) }
        viewModel.delete()
        assertEquals(listOf(rent), repository.table.all)
    }
}
