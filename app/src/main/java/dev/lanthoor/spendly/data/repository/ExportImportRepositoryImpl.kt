package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.content.Context
import android.system.ErrnoException
import android.system.OsConstants
import java.util.Base64
import android.util.Log
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.BuildConfig
import dev.lanthoor.spendly.data.exportimport.ExportMetadata
import dev.lanthoor.spendly.data.exportimport.ReceiptExport
import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.data.local.dao.BudgetDao
import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.dao.ExpenseDao
import dev.lanthoor.spendly.data.local.dao.ImportedSmsDao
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
import dev.lanthoor.spendly.utils.keepingReceiptFiles
import dev.lanthoor.spendly.utils.receiptFilesLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.modules.SerializersModule
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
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
    private val importedSmsDao: ImportedSmsDao,
    private val enrichSmsTransactionsUseCase: EnrichSmsTransactionsUseCase,
    private val database: SpendlyDatabase,
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ExportImportRepository {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }
    private val validator = ExportImportValidator()
    private val backupCipher = BackupCipher()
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
        importedSmsDao = importedSmsDao,
        context = context
    )

    override suspend fun exportAllData(
        outputStream: OutputStream?,
        password: CharArray?,
        onProgress: (ExportProgress) -> Unit
    ): ExportResult = try {
        keepingReceiptFiles { writeAllData(outputStream, password, onProgress) }
    } finally {
        // Those deleted while the backup was being made were left for now
        removeReceiptFilesLeftByTheBackup()
    }

    private suspend fun writeAllData(
        outputStream: OutputStream?,
        password: CharArray?,
        onProgress: (ExportProgress) -> Unit
    ): ExportResult = withContext(ioDispatcher) {
        try {
            if (outputStream == null) {
                return@withContext ExportResult.Failure("Output stream is null")
            }

            // Phase 1: Query all entities (10%)
            ensureActive()
            onProgress(ExportProgress.QueryingData())

            val export = readEverything(stillWanted = { ensureActive() }, onProgress)
            val recordCounts = export.metadata.recordCounts

            val bytesWritten = writeBackup(export, outputStream, password, onProgress)
                ?: return@withContext ExportResult.Failure(
                    "Export too large (max ${MAX_BACKUP_SIZE_MB}MB)",
                    BackupProblem.TOO_LARGE
                )

            val totalRecords = recordCounts.values.sum()
            val result = ExportResult.Success(totalRecords, bytesWritten)
            onProgress(ExportProgress.Success(totalRecords, bytesWritten))

            Log.i(TAG, "Export completed: $totalRecords records, ${bytesWritten / 1024}KB")
            result

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Export failed", e.forLog())
            val problem = if (e.isOutOfSpace()) BackupProblem.NO_SPACE else BackupProblem.OTHER
            ExportResult.Failure(e.message ?: "Unknown error", problem)
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "Export failed", e.forLog())
            ExportResult.Failure("Not enough memory to export", BackupProblem.NOT_ENOUGH_MEMORY)
        }
    }

    /**
     * Everything saved, as it was at one moment: the tables are read in one transaction, so a change
     * made meanwhile is either all in the backup or not in it at all.
     */
    private suspend fun readEverything(
        stillWanted: () -> Unit,
        onProgress: (ExportProgress) -> Unit
    ): SpendlyExport = database.withTransaction {
        val categories = categoryDao.getAllSnapshot()
        val accounts = accountDao.getAllSnapshot()
        val expenses = expenseDao.getAllSnapshot()
        val income = incomeDao.getAllSnapshot()
        val receipts = receiptDao.getAllSnapshot()
        val budgets = budgetDao.getAllSnapshot()
        val recurring = recurringTransactionDao.getAllSnapshot()
        val aiEnrichments = transactionAiEnrichmentDao.getAllSnapshot()
        val importedSms = importedSmsDao.getAllSnapshot()

        // Each file is read only when the backup gets to it, so one is in memory at a time (10-95%)
        val receiptExports = object : AbstractList<ReceiptExport>() {
            override val size = receipts.size

            override fun get(index: Int): ReceiptExport {
                stillWanted()
                onProgress(ExportProgress.ProcessingReceipts(index + 1, size))
                val receipt = receipts[index]
                return receipt.toExport(readReceipt(receipt.id, receipt.filePath))
            }
        }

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

        SpendlyExport(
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
            recurringTransactions = recurring.map { it.toExport() },
            importedSms = importedSms.map { it.toExport() }
        )
    }

    private suspend fun removeReceiptFilesLeftByTheBackup() = withContext(NonCancellable + ioDispatcher) {
        try {
            leftoverReceipts.clean()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to remove unused receipt files", e.forLog())
        }
    }

    /**
     * Writes [export] to a file of the app's own first, so that [outputStream] only ever receives a
     * whole backup. Returns its size, or null when it is over the size limit and nothing was written.
     */
    @OptIn(ExperimentalSerializationApi::class)
    private fun writeBackup(
        export: SpendlyExport,
        outputStream: OutputStream,
        password: CharArray?,
        onProgress: (ExportProgress) -> Unit
    ): Long? {
        val draft = File(context.cacheDir, FileUtils.BACKUP_DRAFT)
        try {
            // A protected backup is encrypted as it is written, so no readable copy is left behind
            val file = draft.outputStream().buffered()
            val target = if (password == null) file else backupCipher.protect(file, password)
            target.use { json.encodeToStream(export, it) }
            val size = draft.length()
            val added = if (password == null) 0 else PROTECTION_BYTES
            if (size > MAX_BACKUP_SIZE_BYTES + added) return null
            onProgress(ExportProgress.Writing())
            outputStream.use { stream ->
                draft.inputStream().use { it.copyTo(stream) }
                stream.flush()
            }
            return size
        } finally {
            draft.delete()
        }
    }

    /** The file as Base64, or empty when it is missing or can't be read. */
    private fun readReceipt(id: Long, filePath: String): String = try {
        val file = FileUtils.getReceiptFile(context, filePath)
        if (file.exists()) {
            Base64.getEncoder().encodeToString(file.readBytes())
        } else {
            Log.w(TAG, "No file for receipt $id")
            ""
        }
    } catch (e: Exception) {
        Log.e(TAG, "Couldn't read the file of receipt $id", e.forLog())
        ""
    }

    override suspend fun importAllData(
        inputStream: InputStream,
        onProgress: (ImportProgress) -> Unit,
        password: CharArray?,
        onAfterImport: (suspend () -> Unit)?
    ): ImportResult = receiptFilesLock.withLock { restore(inputStream, onProgress, password, onAfterImport) }

    override suspend fun isProtected(inputStream: InputStream): Boolean = withContext(ioDispatcher) {
        inputStream.use { isProtectedBackup(it.readUpTo(PROTECTED_START_BYTES)) }
    }

    override suspend fun opensWith(inputStream: InputStream, password: CharArray): Boolean =
        withContext(ioDispatcher) { inputStream.use { backupCipher.opensWith(it, password) } }

    private suspend fun restore(
        inputStream: InputStream,
        onProgress: (ImportProgress) -> Unit,
        password: CharArray?,
        onAfterImport: (suspend () -> Unit)?
    ): ImportResult = withContext(ioDispatcher) {
        val unpacked = File(context.filesDir, FileUtils.RESTORING_DIRECTORY)
        val protectedCopy = File(context.cacheDir, FileUtils.RESTORE_DRAFT)
        try {
            // Left behind if the app was closed during an earlier restore
            unpacked.deleteRecursively()

            // Phase 1: Parse JSON (5%)
            ensureActive()
            onProgress(ImportProgress.Parsing())

            // Nothing is cleared until the whole file has been read
            val export = readBackup(
                unpackingInto(unpacked) { ensureActive() },
                readable(inputStream, password, protectedCopy) { ensureActive() },
                MAX_BACKUP_SIZE_BYTES
            )

            // Phase 2: Validate (15%)
            ensureActive()
            onProgress(ImportProgress.Validating())

            val validation = validateExport(export)
            if (validation is ImportValidation.Invalid) {
                return@withContext ImportResult.Failure(validation.errors.joinToString("\n"), BackupProblem.NOT_A_BACKUP)
            }

            val receiptsNotRestored: Int
            try {
                receiptsNotRestored = replaceData(export, unpacked, onProgress)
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
            Log.e(TAG, "Import failed", e.forLog())
            val problem = (e as? BackupReadException)?.problem ?: BackupProblem.OTHER
            ImportResult.Failure(e.message ?: "Unknown error", problem)
        } finally {
            unpacked.deleteRecursively()
            protectedCopy.delete()
        }
    }

    /**
     * [inputStream] itself for a backup without a password. A protected one is first copied to
     * [copy], so that all of it can be checked before any of it is read.
     */
    private fun readable(
        inputStream: InputStream,
        password: CharArray?,
        copy: File,
        checkCancelled: () -> Unit
    ): InputStream {
        val input = PushbackInputStream(inputStream, PROTECTED_START_BYTES)
        try {
            val start = input.readUpTo(PROTECTED_START_BYTES)
            input.unread(start)
            if (!isProtectedBackup(start)) return input

            if (password == null) throw unreadable(BackupProblem.WRONG_PASSWORD, WrongPasswordException())
            input.use {
                SizeLimitedInputStream(it, MAX_BACKUP_SIZE_BYTES + PROTECTION_BYTES).use { limited ->
                    copy.outputStream().use { out -> limited.copyTo(out) }
                }
            }
            return backupCipher.open(copy, password, checkCancelled)
        } catch (e: SizeLimitExceededException) {
            input.close()
            throw unreadable(BackupProblem.TOO_LARGE, e)
        } catch (e: WrongPasswordException) {
            input.close()
            throw unreadable(BackupProblem.WRONG_PASSWORD, e)
        } catch (e: DamagedBackupException) {
            input.close()
            throw unreadable(BackupProblem.NOT_A_BACKUP, e)
        }
    }

    private fun unreadable(problem: BackupProblem, cause: Exception) =
        BackupReadException(cause.message.orEmpty(), problem, cause)

    private fun unpackingInto(directory: File, checkCancelled: () -> Unit) = Json(json) {
        serializersModule = SerializersModule {
            contextual(ReceiptExport::class, ReceiptUnpacker(directory, checkCancelled))
        }
    }

    /** Phases 3 to 10: swaps everything saved for what is in the backup, all of it or nothing. */
    private suspend fun replaceData(
        export: SpendlyExport,
        unpacked: File,
        onProgress: (ImportProgress) -> Unit
    ) = database.withTransaction {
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
            val receiptsNotRestored = importOperations.importReceipts(export.receipts, unpacked, idMappings, onProgress)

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
            importOperations.importReadSms(export)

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
            Log.e(TAG, "Failed to remove unused receipt files", e.forLog())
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
            Log.w(TAG, "Restored, but the step after it failed", e.forLog())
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
