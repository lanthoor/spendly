package dev.lanthoor.spendly.data.repository

import android.content.Context
import android.content.ContextWrapper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.utils.TestDataBuilders
import dev.lanthoor.spendly.utils.ai.MlKitPromptTransactionAiModelGateway
import dev.lanthoor.spendly.utils.createTestDatabase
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
            CategoryRepositoryImpl(database.categoryDao()),
            ExpenseRepositoryImpl(database.expenseDao(), database.receiptDao(), context),
            IncomeRepositoryImpl(database.incomeDao()),
            PreferencesRepositoryImpl(
                PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") }
            ),
            TransactionAiEnrichmentRepositoryImpl(database.transactionAiEnrichmentDao()),
            MlKitPromptTransactionAiModelGateway(),
            AiEnrichmentEngine()
        )
        repository = ExportImportRepositoryImpl(
            database.categoryDao(), database.accountDao(), database.expenseDao(), database.incomeDao(),
            database.receiptDao(), database.budgetDao(), database.recurringTransactionDao(),
            database.transactionAiEnrichmentDao(), enrich, database, context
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
        assertEquals("picture", File(context.filesDir, receipt.filePath).readText())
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
        assertEquals("picture", File(context.filesDir, restored.filePath).readText())
    }

    @Test
    fun fileThatIsNotABackup_changesNothing() = runBlocking {
        addSmsExpense()

        val result = import("""{"hello":1}""")

        assertEquals(BackupProblem.NOT_A_BACKUP, (result as ImportResult.Failure).problem)
        assertEquals("Fresh Mart", database.expenseDao().getAllSnapshot().single().description)
        assertEquals(1, database.receiptDao().getAllSnapshot().size)
    }

    private suspend fun addSmsExpense() {
        val id = database.expenseDao().insert(
            TestDataBuilders.createTestExpenseEntity(amount = 37_200, description = "Fresh Mart", smsBody = "Rs 372 spent")
                .copy(smsReviewed = false)
        )
        File(context.filesDir, "receipts").mkdirs()
        File(context.filesDir, "receipts/one.jpg").writeText("picture")
        database.receiptDao().insert(
            TestDataBuilders.createTestReceiptEntity(expenseId = id, filePath = "receipts/one.jpg", fileSizeBytes = 7)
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
