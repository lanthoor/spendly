package dev.lanthoor.spendly.data.repository

import android.content.Context
import android.system.ErrnoException
import android.system.OsConstants
import java.util.Base64
import android.util.Log
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.BuildConfig
import dev.lanthoor.spendly.data.exportimport.AccountExport
import dev.lanthoor.spendly.data.exportimport.BudgetExport
import dev.lanthoor.spendly.data.exportimport.CategoryExport
import dev.lanthoor.spendly.data.exportimport.ExpenseExport
import dev.lanthoor.spendly.data.exportimport.ExportMetadata
import dev.lanthoor.spendly.data.exportimport.IncomeExport
import dev.lanthoor.spendly.data.exportimport.RecurringTransactionExport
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
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.repository.ImportValidation
import dev.lanthoor.spendly.utils.FileUtils
import dev.lanthoor.spendly.utils.LeftoverReceiptCleaner
import dev.lanthoor.spendly.utils.receiptFilesLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ExportImportRepository"

// Shared by export and import, so every backup the app writes can be restored
private const val MAX_BACKUP_SIZE_MB = 500
private const val MAX_BACKUP_SIZE_BYTES = MAX_BACKUP_SIZE_MB * 1024L * 1024L

/**
 * Implementation of export/import repository
 */
@Singleton
class ExportImportRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao,
    private val accountDao: AccountDao,
    private val expenseDao: ExpenseDao,
    private val incomeDao: IncomeDao,
    private val receiptDao: ReceiptDao,
    private val budgetDao: BudgetDao,
    private val recurringTransactionDao: RecurringTransactionDao,
    private val transactionAiEnrichmentDao: TransactionAiEnrichmentDao,
    private val enrichSmsTransactionsUseCase: EnrichSmsTransactionsUseCase,
    private val database: SpendlyDatabase,
    @param:ApplicationContext private val context: Context
) : ExportImportRepository {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }
    private val validator = ExportImportValidator()
    private val leftoverReceipts = LeftoverReceiptCleaner(context, receiptDao)
    private val importOperations = ExportImportImportOperations(
        categoryDao = categoryDao,
        accountDao = accountDao,
        expenseDao = expenseDao,
        incomeDao = incomeDao,
        receiptDao = receiptDao,
        budgetDao = budgetDao,
        recurringTransactionDao = recurringTransactionDao,
        transactionAiEnrichmentDao = transactionAiEnrichmentDao,
        context = context
    )

    override suspend fun exportAllData(
        outputStream: OutputStream?,
        onProgress: (ExportProgress) -> Unit
    ): ExportResult = withContext(Dispatchers.IO) {
        try {
            if (outputStream == null) {
                return@withContext ExportResult.Failure("Output stream is null")
            }

            // Phase 1: Query all entities (10%)
            ensureActive()
            onProgress(ExportProgress.QueryingData())

            val categories = categoryDao.getAllSnapshot()
            val accounts = accountDao.getAllSnapshot()
            val expenses = expenseDao.getAllSnapshot()
            val income = incomeDao.getAllSnapshot()
            val receipts = receiptDao.getAllSnapshot()
            val budgets = budgetDao.getAllSnapshot()
            val recurring = recurringTransactionDao.getAllSnapshot()
            val aiEnrichments = transactionAiEnrichmentDao.getAllSnapshot()

            // Phase 2: Process receipts with Base64 encoding (10-70%)
            val receiptExports = receipts.mapIndexed { index, receipt ->
                ensureActive()
                onProgress(ExportProgress.ProcessingReceipts(index + 1, receipts.size))
                receipt.toExport(readReceipt(receipt.filePath))
            }

            // Phase 3: Build export object (75%)
            ensureActive()
            onProgress(ExportProgress.Building())

            val recordCounts = mapOf(
                "categories" to categories.size,
                "accounts" to accounts.size,
                "expenses" to expenses.size,
                "income" to income.size,
                "aiEnrichments" to aiEnrichments.size,
                "receipts" to receipts.size,
                "budgets" to budgets.size,
                "recurringTransactions" to recurring.size
            )

            val export = SpendlyExport(
                metadata = ExportMetadata(
                    exportVersion = 2,
                    appVersion = BuildConfig.VERSION_NAME,
                    databaseVersion = database.openHelper.readableDatabase.version,
                    exportDate = System.currentTimeMillis(),
                    currency = "INR",
                    recordCounts = recordCounts
                ),
                categories = categories.map { it.toExport() },
                accounts = accounts.map { it.toExport() },
                expenses = expenses.map { it.toExport() },
                income = income.map { it.toExport() },
                aiEnrichments = aiEnrichments.map { it.toExport() },
                receipts = receiptExports,
                budgets = budgets.map { it.toExport() },
                recurringTransactions = recurring.map { it.toExport() }
            )

            // Phase 4: Serialize to JSON (85%)
            ensureActive()
            onProgress(ExportProgress.Serializing())

            val jsonString = json.encodeToString(export)

            // Check size limit
            val jsonBytes = jsonString.toByteArray()
            if (jsonBytes.size > MAX_BACKUP_SIZE_BYTES) {
                return@withContext ExportResult.Failure(
                    "Export too large: ${jsonBytes.size / 1024 / 1024}MB (max ${MAX_BACKUP_SIZE_MB}MB)",
                    BackupProblem.TOO_LARGE
                )
            }

            // Phase 5: Write to output stream (95%)
            ensureActive()
            onProgress(ExportProgress.Writing())

            outputStream.use { stream ->
                stream.write(jsonBytes)
                stream.flush()
            }

            val totalRecords = recordCounts.values.sum()
            val result = ExportResult.Success(totalRecords, jsonBytes.size.toLong())
            onProgress(ExportProgress.Success(totalRecords, jsonBytes.size.toLong()))

            Log.i(TAG, "Export completed: $totalRecords records, ${jsonBytes.size / 1024}KB")
            result

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Export failed", e)
            val problem = if (e.isOutOfSpace()) BackupProblem.NO_SPACE else BackupProblem.OTHER
            ExportResult.Failure(e.message ?: "Unknown error", problem)
        }
    }

    /** The file as Base64, or empty when it is missing or can't be read. */
    private fun readReceipt(filePath: String): String = try {
        val file = FileUtils.getReceiptFile(context, filePath)
        if (file.exists()) {
            Base64.getEncoder().encodeToString(file.readBytes())
        } else {
            Log.w(TAG, "Receipt file not found: $filePath")
            ""
        }
    } catch (e: Exception) {
        Log.e(TAG, "Error reading receipt file: $filePath", e)
        ""
    }

    override suspend fun importAllData(
        inputStream: InputStream,
        onProgress: (ImportProgress) -> Unit,
        onAfterImport: (suspend () -> Unit)?
    ): ImportResult = receiptFilesLock.withLock { restore(inputStream, onProgress, onAfterImport) }

    private suspend fun restore(
        inputStream: InputStream,
        onProgress: (ImportProgress) -> Unit,
        onAfterImport: (suspend () -> Unit)?
    ): ImportResult = withContext(Dispatchers.IO) {
        try {
            // Phase 1: Parse JSON (5%)
            ensureActive()
            onProgress(ImportProgress.Parsing())

            // Nothing is cleared until the whole file has been read
            val export = readBackup(json, inputStream, MAX_BACKUP_SIZE_BYTES)

            // Phase 2: Validate (15%)
            ensureActive()
            onProgress(ImportProgress.Validating())

            val validation = validateExport(export)
            if (validation is ImportValidation.Invalid) {
                return@withContext ImportResult.Failure(validation.errors.joinToString("\n"), BackupProblem.NOT_A_BACKUP)
            }

            val receiptsNotRestored: Int
            try {
                receiptsNotRestored = replaceData(export, onProgress)
            } finally {
                // Saved or not, only the files that the receipts now point to are kept
                removeUnusedReceiptFiles()
            }

            val restoredReceipts = "receipts" to export.receipts.size - receiptsNotRestored
            val recordCounts = export.metadata.recordCounts + restoredReceipts
            finishRestore(export, onAfterImport)

            val result = ImportResult.Success(recordCounts, receiptsNotRestored)
            onProgress(ImportProgress.Success(recordCounts, receiptsNotRestored))

            Log.i(TAG, "Import completed: ${recordCounts.values.sum()} records")
            result

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Import failed", e)
            val problem = (e as? BackupReadException)?.problem ?: BackupProblem.OTHER
            ImportResult.Failure(e.message ?: "Unknown error", problem)
        }
    }

    /** Phases 3 to 10: swaps everything saved for what is in the backup, all of it or nothing. */
    private suspend fun replaceData(export: SpendlyExport, onProgress: (ImportProgress) -> Unit) =
        database.withTransaction {
            // Phase 3: Clear data (22%)
            currentCoroutineContext().ensureActive()
            onProgress(ImportProgress.ClearingData())
            importOperations.clearUserData()

            // Phase 4: Import master data (30%)
            currentCoroutineContext().ensureActive()
            onProgress(ImportProgress.ImportingMasterData())
            val idMappings = importOperations.importMasterData(export)

            // Phase 5: Import expenses (35-50%)
            importOperations.importExpenses(export.expenses, idMappings, onProgress)

            // Phase 6: Import receipts (50-70%)
            val receiptsNotRestored = importOperations.importReceipts(export.receipts, idMappings, onProgress)

            // Phase 7: Import income (70-80%)
            importOperations.importIncome(export.income, idMappings, onProgress)

            // Phase 8: Import budgets (85%)
            currentCoroutineContext().ensureActive()
            onProgress(ImportProgress.ImportingBudgets())
            importOperations.importBudgets(export.budgets, idMappings)

            // Phase 9: Import recurring transactions (92%)
            currentCoroutineContext().ensureActive()
            onProgress(ImportProgress.ImportingRecurring())
            importOperations.importRecurringTransactions(export.recurringTransactions, idMappings)

            importOperations.importAiEnrichments(export.aiEnrichments, idMappings)

            // Phase 10: Finalize (98%)
            currentCoroutineContext().ensureActive()
            onProgress(ImportProgress.Finalizing())

            receiptsNotRestored
        }

    /** Should this not get to run, the same clean-up happens at the next start. */
    private suspend fun removeUnusedReceiptFiles() = withContext(NonCancellable) {
        try {
            leftoverReceipts.removeUnused()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to remove unused receipt files", e)
        }
    }

    /** The data is restored by now, so a failure here does not make the restore a failed one. */
    private suspend fun finishRestore(export: SpendlyExport, onAfterImport: (suspend () -> Unit)?) {
        try {
            if (export.aiEnrichments.isEmpty()) {
                enrichSmsTransactionsUseCase.markImportedPendingIfMissing()
            }
            onAfterImport?.invoke()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Restored, but the step after it failed", e)
        }
    }

    override suspend fun validateImportData(jsonContent: String): ImportValidation {
        return try {
            val export = json.decodeFromString<SpendlyExport>(jsonContent)
            validateExport(export)
        } catch (e: SerializationException) {
            ImportValidation.Invalid(listOf("Invalid JSON format: ${e.message}"))
        } catch (e: Exception) {
            ImportValidation.Invalid(listOf("Validation error: ${e.message}"))
        }
    }

    private fun Throwable.isOutOfSpace(): Boolean =
        generateSequence(this) { it.cause }.any { it is ErrnoException && it.errno == OsConstants.ENOSPC }

    private fun validateExport(export: SpendlyExport): ImportValidation {
        return validator.validateExport(export)
    }
}
