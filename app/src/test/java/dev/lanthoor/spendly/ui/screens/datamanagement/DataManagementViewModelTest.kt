package dev.lanthoor.spendly.ui.screens.datamanagement

import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.repository.ImportValidation
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class DataManagementViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `rejected import shows its reason`() {
        val viewModel = viewModel(RejectingRepository("Backup too large"))

        viewModel.importData { "{}".byteInputStream() }

        assertEquals("Backup too large", viewModel.awaitImportError())
    }

    @Test
    fun `import of a file that cannot be read shows an error`() {
        val viewModel = viewModel(RejectingRepository("unused"))

        viewModel.importData { throw IOException("File is gone") }

        assertEquals("File is gone", viewModel.awaitImportError())
    }

    @Test
    fun `import of a file that cannot be opened shows an error`() {
        val viewModel = viewModel(RejectingRepository("unused"))

        viewModel.importData { null }

        assertEquals("Could not open the backup file", viewModel.awaitImportError())
    }

    @Test
    fun `rejected export shows its reason`() {
        val viewModel = viewModel(RejectingRepository("Export too large"))

        viewModel.exportData { ByteArrayOutputStream() }

        val error = runBlocking {
            withTimeout(5_000) { viewModel.exportProgress.first { it is ExportProgress.Error } }
        }
        assertEquals("Export too large", (error as ExportProgress.Error).message)
    }

    @Test
    fun `export without a file to write to shows an error`() {
        val viewModel = viewModel(RejectingRepository("unused"))

        viewModel.exportData { null }

        val error = viewModel.exportProgress.await { it is ExportProgress.Error } as ExportProgress.Error
        assertEquals(BackupProblem.CANNOT_OPEN, error.problem)
    }

    @Test
    fun `export to a file that cannot be opened shows an error`() {
        val viewModel = viewModel(RejectingRepository("unused"))

        viewModel.exportData { throw IOException("No access") }

        val error = viewModel.exportProgress.await { it is ExportProgress.Error } as ExportProgress.Error
        assertEquals("No access", error.message)
    }

    @Test
    fun `closing the popup forgets the result`() {
        val viewModel = viewModel(RejectingRepository("Backup too large"))
        viewModel.importData { "{}".byteInputStream() }
        viewModel.awaitImportError()

        viewModel.close()

        assertEquals(ImportProgress.Idle, viewModel.importProgress.value)
        assertEquals(ExportProgress.Idle, viewModel.exportProgress.value)
    }

    @Test
    fun `a cancelled export stops and shows nothing`() {
        val isStopped = CompletableDeferred<Unit>()
        val viewModel = viewModel(object : ExportImportRepository by unused() {
            override suspend fun exportAllData(
                outputStream: OutputStream?,
                onProgress: (ExportProgress) -> Unit
            ): ExportResult = try {
                onProgress(ExportProgress.Serializing())
                awaitCancellation()
            } finally {
                isStopped.complete(Unit)
            }
        })
        viewModel.exportData { ByteArrayOutputStream() }
        viewModel.exportProgress.await { it is ExportProgress.Serializing }

        viewModel.cancel()

        runBlocking { withTimeout(5_000) { isStopped.await() } }
        assertEquals(ExportProgress.Idle, viewModel.exportProgress.value)
    }

    private fun DataManagementViewModel.awaitImportError(): String = runBlocking {
        val error = withTimeout(5_000) { importProgress.first { it is ImportProgress.Error } }
        (error as ImportProgress.Error).message
    }

    private fun viewModel(repository: ExportImportRepository) = DataManagementViewModel(
        repository = repository,
        enrichSmsTransactionsUseCase = EnrichSmsTransactionsUseCase(
            categoryRepository = unused(),
            expenseRepository = unused(),
            incomeRepository = unused(),
            preferencesRepository = unused(),
            enrichmentRepository = unused(),
            aiGateway = unused(),
            aiEnrichmentEngine = AiEnrichmentEngine()
        )
    )

    /** Reports progress and then fails, without sending an error through the progress callback. */
    private class RejectingRepository(private val reason: String) : ExportImportRepository {
        override suspend fun exportAllData(
            outputStream: OutputStream?,
            onProgress: (ExportProgress) -> Unit
        ): ExportResult {
            onProgress(ExportProgress.Serializing())
            return ExportResult.Failure(reason)
        }

        override suspend fun importAllData(
            inputStream: InputStream,
            onProgress: (ImportProgress) -> Unit,
            onAfterImport: (suspend () -> Unit)?
        ): ImportResult {
            onProgress(ImportProgress.Parsing())
            return ImportResult.Failure(reason)
        }

        override suspend fun validateImportData(jsonContent: String): ImportValidation =
            ImportValidation.Valid
    }
}
