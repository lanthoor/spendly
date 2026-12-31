package dev.lanthoor.spendly.di

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.work.ForegroundUpdater
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.utils.taskexecutor.TaskExecutor
import com.google.common.util.concurrent.Futures
import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.data.ai.MlKitPromptTransactionAiModelGateway
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.entities.IncomeEntity
import dev.lanthoor.spendly.data.repository.IncomeRepositoryImpl
import dev.lanthoor.spendly.data.repository.InitializationRepositoryImpl
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.usecase.transactions.SmsImportFilter
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.unused
import dev.lanthoor.spendly.utils.ImageCompressor
import dev.lanthoor.spendly.workers.HistoricalSmsScanWorker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/** Each of these has to do its work on the dispatcher it is handed. */
@RunWith(RobolectricTestRunner::class)
class InjectedDispatcherTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private class Recording : CoroutineDispatcher() {
        var used = 0
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            used++
            block.run()
        }
    }

    private val dispatcher = Recording()

    @Test
    fun `the app scope and the settings store`() = runBlocking {
        AppModule.provideCoroutineScope(dispatcher).launch {}.join()
        assertEquals(1, dispatcher.used)

        val key = booleanPreferencesKey("a_setting")
        val store = DataStoreModule.provideDataStore(context, dispatcher)
        store.edit { it[key] = true }

        assertEquals(true, store.data.first()[key])
        assertTrue(dispatcher.used > 1)
    }

    @Test
    fun `starting the app`() = runBlocking {
        val categories = object : CategoryRepository by unused() {
            override suspend fun isPredefinedSeeded() = true
        }
        val accounts = object : AccountRepository by unused() {
            override suspend fun isPredefinedSeeded() = true
        }
        val preferences = object : PreferencesRepository by FakePreferences() {
            override fun getYearType() = flowOf(YearType.CALENDAR)
        }
        val repository = InitializationRepositoryImpl(categories, accounts, preferences, this, dispatcher)

        val states = repository.initialize().toList()

        assertEquals(InitializationState.Success(masterDataSeeded = true, preferencesLoaded = true), states.last())
        assertTrue(dispatcher.used > 0)
    }

    @Test
    fun `deleting an income`() = runBlocking {
        var deleted: IncomeEntity? = null
        val dao = object : IncomeDao by unused() {
            override suspend fun delete(income: IncomeEntity) { deleted = income }
        }
        val income = Income(id = 3, amount = 100, categoryId = null, source = IncomeSource.OTHER, date = 1, description = "",
            accountId = 1, createdAt = 1, modifiedAt = 1)

        IncomeRepositoryImpl(dao, dispatcher).deleteIncome(income)

        assertEquals(3L, deleted?.id)
        assertEquals(1, dispatcher.used)
    }

    @Test
    fun `copying a receipt`() = runBlocking {
        val source = folder.newFile("bill.pdf").apply { writeText("bill") }
        val copy = File(folder.root, "copy.pdf")

        ImageCompressor.compressImage(context, Uri.fromFile(source), copy, "pdf", dispatcher)

        assertEquals("bill", copy.readText())
        assertEquals(1, dispatcher.used)
    }

    @Test
    fun `asking for the model on a phone without one`() = runBlocking {
        val result = MlKitPromptTransactionAiModelGateway(dispatcher).checkAvailability()

        assertNotEquals(AiModelAvailability.AVAILABLE, result.availability)
    }

    @Test
    fun `an SMS scan with reading switched off`() = runBlocking {
        val parameters = WorkerParameters(
            UUID.randomUUID(), androidx.work.Data.EMPTY, emptyList(), WorkerParameters.RuntimeExtras(), 0, 0,
            Executor { it.run() }, EmptyCoroutineContext, unused<TaskExecutor>(),
            object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                    null
            },
            unused(), ForegroundUpdater { _, _, _ -> Futures.immediateFuture(null) }
        )
        val preferences = FakePreferences()
        val enrich = EnrichSmsTransactionsUseCase(
            unused(), unused(), unused(), preferences, unused(), unused(), AiEnrichmentEngine()
        )
        val worker = HistoricalSmsScanWorker(
            context, parameters, unused(), unused(), unused(), unused(), preferences, enrich,
            SmsImportFilter(unused()), dispatcher
        )

        assertEquals(Result.success(), worker.doWork())
        assertEquals(1, dispatcher.used)
    }
}
