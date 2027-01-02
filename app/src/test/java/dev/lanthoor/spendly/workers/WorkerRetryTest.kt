package dev.lanthoor.spendly.workers

import android.content.Context
import android.content.ContextWrapper
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.utils.taskexecutor.TaskExecutor
import androidx.work.workDataOf
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.domain.usecase.transactions.SmsImportFilter
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.unused
import dev.lanthoor.spendly.utils.BudgetNotificationService
import dev.lanthoor.spendly.domain.usecase.recurring.RecurringTransactionProcessor
import dev.lanthoor.spendly.utils.SmsNotificationService
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException

class WorkerRetryTest {
    private val context = object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
    }

    /** Parameters for a job that has already run [attempt] times. */
    private fun parameters(attempt: Int, input: Data = Data.EMPTY) = WorkerParameters(
        UUID.randomUUID(),
        input,
        emptyList(),
        WorkerParameters.RuntimeExtras(),
        attempt,
        0,
        Executor { it.run() },
        EmptyCoroutineContext,
        unused<TaskExecutor>(),
        object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                null
        },
        unused(),
        unused()
    )

    /** How many reads fail with [failure] before they work. */
    private var failuresLeft = 0
    private var failure: Exception = IOException("The disk is full")

    private val rows = object : RecurringTransactionRepository by unused() {
        override fun getAllRecurringTransactions() = flow<List<RecurringTransaction>> {
            if (failuresLeft-- > 0) throw failure
            emitAll(flowOf(emptyList()))
        }
    }

    private fun recurringWorker(attempt: Int) = RecurringTransactionWorker(
        context, parameters(attempt), RecurringTransactionProcessor(rows, unused(), unused())
    )

    private fun run(worker: CoroutineWorker) = runBlocking { worker.doWork() }

    @Test
    fun `a job that keeps failing is given up after a few tries`() {
        failuresLeft = Int.MAX_VALUE
        val results = (0 until MAX_ATTEMPTS).map { run(recurringWorker(it)) }

        assertEquals(List(MAX_ATTEMPTS - 1) { Result.retry() } + Result.failure(), results)
    }

    @Test
    fun `a brief failure is put right by the next try`() {
        failuresLeft = 1

        assertEquals(Result.retry(), run(recurringWorker(0)))
        assertEquals(Result.success(), run(recurringWorker(1)))
    }

    @Test
    fun `being stopped is passed on rather than taken for a failure`() {
        failuresLeft = 1
        failure = CancellationException("Stopped")

        assertThrows(CancellationException::class.java) { run(recurringWorker(0)) }
    }

    @Test
    fun `budget alerts are given up too`() {
        val service = BudgetNotificationService(context, unused(), unused(), unused(), unused())
        fun attempt(number: Int) = run(BudgetNotificationWorker(context, parameters(number), service))

        assertEquals(Result.retry(), attempt(0))
        assertEquals(Result.failure(), attempt(MAX_ATTEMPTS - 1))
    }

    @Test
    fun `a message that cannot be saved is given up too`() {
        val preferences = object : PreferencesRepository by FakePreferences() {
            override fun getSmsAutoDetectionEnabled() = flow<Boolean> { throw failure }
        }
        fun attempt(number: Int) = run(
            SmsTransactionCreationWorker(
                context, parameters(number), unused(), unused(), unused(), unused(),
                SmsNotificationService(context), preferences,
                EnrichSmsTransactionsUseCase(
                    unused(), unused(), unused(), preferences, unused(), unused(), AiEnrichmentEngine()
                ),
                SmsImportFilter(unused())
            )
        )

        assertEquals(Result.retry(), attempt(0))
        assertEquals(Result.failure(), attempt(MAX_ATTEMPTS - 1))
        failure = CancellationException("Stopped")
        assertThrows(CancellationException::class.java) { attempt(0) }
    }

    @Test
    fun `a message with nothing to add ends the job at once`() {
        val preferences = FakePreferences()
        val expenses = object : ExpenseRepository by unused() {
            override suspend fun getSmsLinkedExpensesSince(minSmsTimestamp: Long) = emptyList<Expense>()
        }
        val incomes = object : IncomeRepository by unused() {
            override suspend fun getSmsLinkedIncomeSince(minSmsTimestamp: Long) = emptyList<Income>()
        }
        fun result(body: String?) = run(
            SmsTransactionCreationWorker(
                context,
                parameters(
                    0,
                    workDataOf(
                        SmsTransactionCreationWorker.KEY_SENDER to "VM-HDFCBK",
                        SmsTransactionCreationWorker.KEY_BODY to body
                    )
                ),
                expenses, incomes, unused(), FakeAccounts(*emptyArray()),
                SmsNotificationService(context), preferences,
                EnrichSmsTransactionsUseCase(
                    unused(), unused(), unused(), preferences, unused(), unused(), AiEnrichmentEngine()
                ),
                SmsImportFilter(unused())
            )
        )

        assertEquals("reading is off", Result.success(), result(TRANSACTION))
        preferences.readsSms.value = true
        assertEquals("no message", Result.failure(), result(null))
        assertEquals("not a transaction", Result.success(), result("See you at dinner"))
        assertEquals("no account to add it to", Result.failure(), result(TRANSACTION))
    }

    private companion object {
        const val TRANSACTION = "Rs 500.00 debited from a/c XX1234 to Coffee House"
    }
}
