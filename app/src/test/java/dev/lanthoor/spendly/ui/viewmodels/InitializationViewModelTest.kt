package dev.lanthoor.spendly.ui.viewmodels

import android.content.ContextWrapper
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.entities.ReceiptEntity
import dev.lanthoor.spendly.domain.repository.InitializationRepository
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.recurring
import dev.lanthoor.spendly.testing.unused
import dev.lanthoor.spendly.utils.LeftoverReceiptCleaner
import dev.lanthoor.spendly.utils.RecurringTransactionProcessor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class InitializationViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val ready = InitializationState.Success(masterDataSeeded = true, preferencesLoaded = true)
    private val failed = InitializationState.Error("The disk is full")
    private val expenses = FakeExpenses()

    /** Ends each start with the next of [results], once that is known. */
    private class Starts(private vararg val results: CompletableDeferred<InitializationState>) : InitializationRepository {
        var count = 0
        override fun initialize(): Flow<InitializationState> = flow {
            val result = results[count++]
            emit(InitializationState.Loading)
            emit(result.await())
        }

        override suspend fun isInitialized() = false
    }

    private fun viewModel(starts: Starts) = InitializationViewModel(
        starts, RecurringTransactionProcessor(FakeRecurring(recurring(1)), expenses, FakeIncomes()), cleaner()
    )

    private fun cleaner(records: () -> List<ReceiptEntity> = { emptyList() }) = LeftoverReceiptCleaner(
        object : ContextWrapper(null) {
            override fun getFilesDir(): File = folder.root
        },
        object : ReceiptDao by unused() {
            override suspend fun getAllSnapshot() = records()
        }
    )

    @Test
    fun `leftover receipt files are removed once the app has started`() {
        val leftover = File(folder.newFolder("receipts"), "old.pdf").apply { writeText("bill") }
        viewModel(Starts(CompletableDeferred(ready)))
        val deadline = System.currentTimeMillis() + 5_000
        while (leftover.exists() && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertFalse(leftover.exists())
    }

    @Test
    fun `the app still opens when leftover files cannot be checked`() {
        val checked = CountDownLatch(1)
        val viewModel = InitializationViewModel(
            Starts(CompletableDeferred(ready)),
            RecurringTransactionProcessor(FakeRecurring(), expenses, FakeIncomes()),
            cleaner { checked.countDown(); throw IOException("Disk error") }
        )
        assertTrue(checked.await(5, TimeUnit.SECONDS))
        assertEquals(ready, viewModel.initializationState.value)
    }

    @Test
    fun `trying again after a failed start opens the app once it works`() {
        val second = CompletableDeferred<InitializationState>()
        val viewModel = viewModel(Starts(CompletableDeferred(failed), second))
        assertEquals(failed, viewModel.initializationState.value)

        viewModel.retry()
        assertEquals(InitializationState.Loading, viewModel.initializationState.value)
        second.complete(ready)
        assertEquals(ready, viewModel.initializationState.value)
        expenses.table.flow.await { it.isNotEmpty() }
    }

    @Test
    fun `a second failure shows the error again, and it can be tried once more`() {
        val viewModel = viewModel(
            Starts(CompletableDeferred(failed), CompletableDeferred(failed), CompletableDeferred(ready))
        )
        viewModel.retry()
        assertEquals(failed, viewModel.initializationState.value)
        viewModel.retry()
        assertEquals(ready, viewModel.initializationState.value)
    }

    @Test
    fun `the app starts once, however often the button is tapped`() {
        val second = CompletableDeferred<InitializationState>()
        val starts = Starts(CompletableDeferred(failed), second)
        val viewModel = viewModel(starts)
        viewModel.retry()
        viewModel.retry()
        second.complete(ready)
        viewModel.retry()
        assertEquals(2, starts.count)
        assertEquals(ready, viewModel.initializationState.value)
    }
}
