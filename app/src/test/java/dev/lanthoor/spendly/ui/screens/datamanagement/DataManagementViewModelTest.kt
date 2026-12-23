package dev.lanthoor.spendly.ui.screens.datamanagement

import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.repository.ImportValidation
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.lang.reflect.Proxy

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

    /** A stand-in for a dependency that these tests never call. */
    private inline fun <reified T : Any> unused(): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java)
    ) { _, method, _ -> error("Unexpected call to ${method.name}") } as T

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
