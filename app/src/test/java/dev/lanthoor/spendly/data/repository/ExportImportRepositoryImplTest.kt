package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.local.entities.ImportedSmsEntity
import dev.lanthoor.spendly.data.local.dao.ImportedSmsDao
import android.content.ContextWrapper
import android.system.ErrnoException
import androidx.room.InvalidationTracker
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.data.local.dao.BudgetDao
import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.dao.ExpenseDao
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.dao.RecurringTransactionDao
import dev.lanthoor.spendly.data.local.dao.TransactionAiEnrichmentDao
import dev.lanthoor.spendly.data.local.entities.AccountEntity
import dev.lanthoor.spendly.data.local.entities.BudgetEntity
import dev.lanthoor.spendly.data.local.entities.CategoryEntity
import dev.lanthoor.spendly.data.local.entities.ExpenseEntity
import dev.lanthoor.spendly.data.local.entities.IncomeEntity
import dev.lanthoor.spendly.data.local.entities.ReceiptEntity
import dev.lanthoor.spendly.data.local.entities.RecurringTransactionEntity
import dev.lanthoor.spendly.data.local.entities.TransactionAiEnrichmentEntity
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.repository.ImportValidation
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.Executor

/** Restoring into a real database is covered by BackupRoundTripTest on the emulator. */
class ExportImportRepositoryImplTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val food = CategoryEntity(id = 1, name = "Food", icon = "restaurant", color = 1, isCustom = false, sortOrder = 1)
    private val receipt = ReceiptEntity(
        id = 4, expenseId = 3, filePath = "receipts/gone.pdf", fileType = "PDF", fileSizeBytes = 9, compressed = false,
        createdAt = 1
    )
    private var problem: Throwable? = null
    private var receipts = listOf(receipt)

    private val repository by lazy {
        ExportImportRepositoryImpl(
            categoryDao = object : CategoryDao by unused() {
                override suspend fun getAllSnapshot() = problem?.let { throw it } ?: listOf(food)
            },
            accountDao = object : AccountDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<AccountEntity>()
            },
            expenseDao = object : ExpenseDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<ExpenseEntity>()
            },
            incomeDao = object : IncomeDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<IncomeEntity>()
            },
            receiptDao = object : ReceiptDao by unused() {
                override suspend fun getAllSnapshot() = receipts
            },
            budgetDao = object : BudgetDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<BudgetEntity>()
            },
            recurringTransactionDao = object : RecurringTransactionDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<RecurringTransactionEntity>()
            },
            transactionAiEnrichmentDao = object : TransactionAiEnrichmentDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<TransactionAiEnrichmentEntity>()
            },
            importedSmsDao = object : ImportedSmsDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<ImportedSmsEntity>()
            },
            enrichSmsTransactionsUseCase = EnrichSmsTransactionsUseCase(
                unused(), unused(), unused(), unused(), unused(), unused(), AiEnrichmentEngine()
            ),
            database = VersionOnlyDatabase(),
            context = object : ContextWrapper(null) {
                override fun getFilesDir(): File = folder.root
                override fun getCacheDir(): File = folder.root
            }
        )
    }

    /** An export asks the database for nothing but its version, and a transaction to read in. */
    private class VersionOnlyDatabase : SpendlyDatabase() {
        override val transactionExecutor = Executor { it.run() }

        override val openHelper: SupportSQLiteOpenHelper = object : SupportSQLiteOpenHelper by unused() {
            override val readableDatabase = object : SupportSQLiteDatabase by unused() {
                override var version = 6
            }
        }

        @Deprecated("Deprecated in Room")
        override fun beginTransaction() = Unit

        @Deprecated("Deprecated in Room")
        override fun setTransactionSuccessful() = Unit

        @Deprecated("Deprecated in Room")
        override fun endTransaction() = Unit

        override fun categoryDao() = unused<CategoryDao>()
        override fun expenseDao() = unused<ExpenseDao>()
        override fun receiptDao() = unused<ReceiptDao>()
        override fun incomeDao() = unused<IncomeDao>()
        override fun budgetDao() = unused<BudgetDao>()
        override fun recurringTransactionDao() = unused<RecurringTransactionDao>()
        override fun accountDao() = unused<AccountDao>()
        override fun transactionAiEnrichmentDao() = unused<TransactionAiEnrichmentDao>()
        override fun importedSmsDao() = unused<ImportedSmsDao>()
        override fun createInvalidationTracker(): InvalidationTracker = error("Not used")
        override fun clearAllTables() = error("Not used")
    }

    private fun export(to: OutputStream? = ByteArrayOutputStream(), onProgress: (ExportProgress) -> Unit = {}) =
        runBlocking { repository.exportAllData(to, onProgress = onProgress) }

    private fun import(text: String) = runBlocking { repository.importAllData(text.byteInputStream(), {}) }

    @Test
    fun `a backup holds every record, also a receipt whose file is gone`() {
        val file = ByteArrayOutputStream()
        val steps = mutableListOf<ExportProgress>()
        val result = export(file, steps::add)

        assertEquals(ExportResult.Success(2, file.size().toLong()), result)
        assertEquals(ExportProgress.Success(2, file.size().toLong()), steps.last())
        assertTrue(ExportProgress.ProcessingReceipts(1, 1) in steps)
        val backup = Json.decodeFromString<SpendlyExport>(file.toString("UTF-8"))
        assertEquals(listOf("Food"), backup.categories.map { it.name })
        assertEquals(listOf("receipts/gone.pdf" to ""), backup.receipts.map { it.filePath to it.base64Data })
        assertEquals(6, backup.metadata.databaseVersion)
    }

    @Test
    fun `a failed export says what went wrong`() {
        problem = IOException("Disk error")
        assertEquals(ExportResult.Failure("Disk error", BackupProblem.OTHER), export())
        problem = IOException("Write failed", ErrnoException("write", 0))
        assertEquals(ExportResult.Failure("Write failed", BackupProblem.NO_SPACE), export())
        assertTrue(export(to = null) is ExportResult.Failure)
    }

    @Test
    fun `running out of memory during an export is reported, not thrown`() {
        problem = OutOfMemoryError()

        assertEquals(BackupProblem.NOT_ENOUGH_MEMORY, (export() as ExportResult.Failure).problem)
    }

    @Test
    fun `an export stopped part way writes nothing and leaves no draft`() {
        val file = ByteArrayOutputStream()

        assertThrows(CancellationException::class.java) {
            export(file) { if (it is ExportProgress.ProcessingReceipts) throw CancellationException("closed") }
        }

        assertEquals(0, file.size())
        assertEquals(emptyList<String>(), folder.root.list().orEmpty().filter { it.endsWith(".json") })
    }

    @Test
    fun `a cancelled export is not reported as a failure`() {
        problem = CancellationException("closed")
        assertThrows(CancellationException::class.java) { export() }
    }

    @Test
    fun `a file that is no backup is refused before anything is cleared`() {
        // The fixture has no expense for its receipt, which a backup cannot do without
        receipts = emptyList()
        assertEquals(ImportResult.Failure("Invalid JSON format", BackupProblem.NOT_A_BACKUP), import("holiday photos"))
        val file = ByteArrayOutputStream()
        export(file)
        val foreign = file.toString("UTF-8").replace("\"currency\": \"INR\"", "\"currency\": \"USD\"")
            .replace("\"databaseVersion\"", "\"exportVersion\": 9, \"databaseVersion\"")
        val result = import(foreign) as ImportResult.Failure
        assertEquals(BackupProblem.NOT_A_BACKUP, result.problem)
        assertTrue(runBlocking { repository.validateImportData(foreign) } is ImportValidation.Invalid)
        assertEquals(ImportValidation.Valid, runBlocking { repository.validateImportData(file.toString("UTF-8")) })
        assertTrue(runBlocking { repository.validateImportData("{") } is ImportValidation.Invalid)
    }
}
