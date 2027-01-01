package dev.lanthoor.spendly.data.repository

import kotlinx.coroutines.Dispatchers
import android.content.Context
import android.content.ContextWrapper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.utils.LeftoverReceiptCleaner
import dev.lanthoor.spendly.utils.TestDataBuilders
import dev.lanthoor.spendly.data.ai.MlKitPromptTransactionAiModelGateway
import dev.lanthoor.spendly.utils.createTestDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

private const val PICTURE = "%PDF picture"

/** Saves and restores a backup. Uses its own database and folder, because importing replaces everything. */
@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    @get:Rule
    val folder = TemporaryFolder(ApplicationProvider.getApplicationContext<Context>().cacheDir)

    private lateinit var database: SpendlyDatabase
    private lateinit var context: Context
    private lateinit var repository: ExportImportRepositoryImpl

    @Before
    fun setUp() {
        database = createTestDatabase()
        val files = folder.newFolder("files")
        context = object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getFilesDir(): File = files
            override fun getApplicationContext(): Context = this
        }
        val enrich = EnrichSmsTransactionsUseCase(
            CategoryRepositoryImpl(database.categoryDao(), database),
            ExpenseRepositoryImpl(database.expenseDao(), database.receiptDao(), context),
            IncomeRepositoryImpl(database.incomeDao()),
            PreferencesRepositoryImpl(
                PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") }
            ),
            TransactionAiEnrichmentRepositoryImpl(database.transactionAiEnrichmentDao()),
            MlKitPromptTransactionAiModelGateway(Dispatchers.IO),
            AiEnrichmentEngine()
        )
        repository = ExportImportRepositoryImpl(
            database.categoryDao(), database.accountDao(), database.expenseDao(), database.incomeDao(),
            database.receiptDao(), database.budgetDao(), database.recurringTransactionDao(),
            database.transactionAiEnrichmentDao(), database.importedSmsDao(), enrich, database, context
        )
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun restoringABackup_bringsBackTransactionsAndReceipts() = runBlocking {
        addSmsExpense()
        val backup = export()
        database.expenseDao().insert(TestDataBuilders.createTestExpenseEntity(description = "Added later"))

        assertTrue(import(backup) is ImportResult.Success)

        val expense = database.expenseDao().getAllSnapshot().single()
        assertEquals("Fresh Mart", expense.description)
        assertEquals(37_200L, expense.amount)
        assertFalse("Still waits to be checked", expense.smsReviewed)
        val receipt = database.receiptDao().getAllSnapshot().single()
        assertEquals(expense.id, receipt.expenseId)
        assertEquals(PICTURE, File(context.filesDir, receipt.filePath).readText())
    }

    /** A scan after a restore must know the messages, also those whose transaction was deleted. */
    @Test
    fun restoredBackup_stillKnowsTheSmsRead() = runBlocking {
        val read = ImportedSmsRepositoryImpl(database.importedSmsDao())
        read.remember("VM-HDFCBK", "Rs 10 spent", 5_000L)
        val backup = export()
        database.importedSmsDao().deleteAll()

        assertTrue(import(backup) is ImportResult.Success)

        assertTrue(read.isImported("AD-HDFCBK", "Rs 10 spent", 5_000L, 9_000L))
    }

    @Test
    fun olderBackup_countsItsSmsTransactionsAsChecked() = runBlocking {
        addSmsExpense()
        val older = export().replace(Regex(""",\s*"smsReviewed":\s*(true|false)"""), "")
        assertFalse(older.contains("smsReviewed"))

        assertTrue(import(older) is ImportResult.Success)

        assertTrue(database.expenseDao().getAllSnapshot().single().smsReviewed)
    }

    @Test
    fun receiptRestoredByAnOlderVersion_isStillBackedUp() = runBlocking {
        addSmsExpense()
        val receipt = database.receiptDao().getAllSnapshot().single()
        database.receiptDao().delete(receipt)
        database.receiptDao().insert(receipt.copy(filePath = "one.jpg"))

        assertTrue(import(export()) is ImportResult.Success)

        val restored = database.receiptDao().getAllSnapshot().single()
        assertEquals(PICTURE, File(context.filesDir, restored.filePath).readText())
    }

    @Test
    fun fileThatIsNotABackup_changesNothing() = runBlocking {
        addSmsExpense()

        val result = import("""{"hello":1}""")

        assertEquals(BackupProblem.NOT_A_BACKUP, (result as ImportResult.Failure).problem)
        assertEquals("Fresh Mart", database.expenseDao().getAllSnapshot().single().description)
        assertEquals(1, database.receiptDao().getAllSnapshot().size)
    }

    @Test
    fun restoreThatFailsAtAnyStep_keepsTheDataAndTheReceiptFiles() = runBlocking {
        addSmsExpense()
        val backup = export()
        val expense = database.expenseDao().getAllSnapshot().single()
        val receipt = database.receiptDao().getAllSnapshot().single()

        for (failAt in listOf(
            ImportProgress.ClearingData::class, ImportProgress.ImportingMasterData::class,
            ImportProgress.ImportingReceipts::class, ImportProgress.ImportingRecurring::class,
            ImportProgress.Finalizing::class
        )) {
            for (error in listOf(IOException("stopped"), CancellationException("closed"))) {
                val result = runCatching {
                    repository.importAllData(backup.byteInputStream(), { if (failAt.isInstance(it)) throw error })
                }

                assertFalse("$failAt", result.getOrNull() is ImportResult.Success)
                assertEquals(expense, database.expenseDao().getAllSnapshot().single())
                assertEquals(receipt, database.receiptDao().getAllSnapshot().single())
                assertEquals(listOf("one.jpg"), receiptFiles())
                assertEquals(PICTURE, File(context.filesDir, receipt.filePath).readText())
            }
        }
    }

    @Test
    fun restoreThatSucceeds_leavesOnlyTheRestoredReceiptFiles() = runBlocking {
        addSmsExpense()
        val backup = export()

        assertTrue(import(backup) is ImportResult.Success)

        val restored = database.receiptDao().getAllSnapshot().single()
        assertEquals(listOf(File(restored.filePath).name), receiptFiles())
    }

    /** The app closed in the middle: the database undoes itself, and the next start removes the new files. */
    @Test
    fun filesLeftByARestoreThatNeverFinished_areRemovedAtTheNextStart() = runBlocking {
        addSmsExpense()
        File(context.filesDir, "receipts/receipt_9_1_0.jpg").writeText("half restored")

        LeftoverReceiptCleaner(context, database.receiptDao()).clean()

        assertEquals(listOf("one.jpg"), receiptFiles())
    }

    @Test
    fun aStepAfterTheRestoreThatFails_doesNotFailTheRestore() = runBlocking {
        addSmsExpense()
        val backup = export()

        val result = repository.importAllData(backup.byteInputStream(), {}) { throw IOException("no model") }

        assertTrue(result is ImportResult.Success)
    }

    /** A receipt deleted while the backup is being made was there when it was read, so it stays in. */
    @Test
    fun receiptDeletedDuringABackup_isStillInIt_andItsFileGoesAfterwards() = runBlocking {
        addSmsExpense()
        val receipts = ReceiptRepositoryImpl(database.receiptDao(), context)
        val receipt = receipts.getReceiptsByExpense(database.expenseDao().getAllSnapshot().single().id).first().single()
        val out = ByteArrayOutputStream()

        val result = repository.exportAllData(out) {
            if (it is ExportProgress.ProcessingReceipts) runBlocking { receipts.deleteReceipt(receipt) }
        }

        assertTrue("$result", result is ExportResult.Success)
        assertEquals(emptyList<String>(), receiptFiles())
        assertTrue(import(out.toString("UTF-8")) is ImportResult.Success)
        val restored = database.receiptDao().getAllSnapshot().single()
        assertEquals(PICTURE, File(context.filesDir, restored.filePath).readText())
    }

    @Test
    fun ownCategory_comesBackWithWhatUsesIt() = runBlocking {
        val own = TestDataBuilders.createTestCategoryEntity(name = "Pets", isCustom = true)
        val id = database.categoryDao().insert(own)
        database.accountDao().insert(TestDataBuilders.createTestAccountEntity(id = 1))
        database.expenseDao().insert(TestDataBuilders.createTestExpenseEntity(categoryId = id))
        database.incomeDao().insert(TestDataBuilders.createTestIncomeEntity(categoryId = id))
        database.budgetDao().insert(TestDataBuilders.createTestBudgetEntity(categoryId = id))
        database.recurringTransactionDao().insert(TestDataBuilders.createTestRecurringTransactionEntity(categoryId = id))
        val backup = export()
        database.categoryDao().update(own.copy(id = id, name = "Renamed later"))

        assertTrue(import(backup) is ImportResult.Success)

        val restored = database.categoryDao().getAllSnapshot().single { it.isCustom }
        assertEquals(own.copy(id = restored.id), restored)
        assertEquals(restored.id, database.expenseDao().getAllSnapshot().single().categoryId)
        assertEquals(restored.id, database.incomeDao().getAllSnapshot().single().categoryId)
        assertEquals(restored.id, database.budgetDao().getAllSnapshot().single().categoryId)
        assertEquals(restored.id, database.recurringTransactionDao().getAllSnapshot().single().categoryId)
    }

    @Test
    fun linkedRefund_stillPointsAtItsExpense() = runBlocking {
        addSmsExpense()
        val expense = database.expenseDao().getAllSnapshot().single()
        database.incomeDao().insert(
            TestDataBuilders.createTestIncomeEntity(categoryId = null).copy(linkedExpenseId = expense.id)
        )

        assertTrue(import(export()) is ImportResult.Success)

        val restored = database.expenseDao().getAllSnapshot().single()
        assertEquals(restored.id, database.incomeDao().getAllSnapshot().single().linkedExpenseId)
    }

    private fun receiptFiles() = File(context.filesDir, "receipts").list().orEmpty().sorted()

    private suspend fun addSmsExpense() {
        val id = database.expenseDao().insert(
            TestDataBuilders.createTestExpenseEntity(amount = 37_200, description = "Fresh Mart", smsBody = "Rs 372 spent")
                .copy(smsReviewed = false)
        )
        File(context.filesDir, "receipts").mkdirs()
        File(context.filesDir, "receipts/one.jpg").writeText(PICTURE)
        database.receiptDao().insert(
            TestDataBuilders.createTestReceiptEntity(expenseId = id, filePath = "receipts/one.jpg", fileSizeBytes = 12)
                .copy(fileType = "PDF")
        )
    }

    private suspend fun export(): String {
        val out = ByteArrayOutputStream()
        val result = repository.exportAllData(out) {}
        assertTrue("$result", result is ExportResult.Success)
        return out.toString("UTF-8")
    }

    private suspend fun import(json: String): ImportResult = repository.importAllData(json.byteInputStream(), {})
}
