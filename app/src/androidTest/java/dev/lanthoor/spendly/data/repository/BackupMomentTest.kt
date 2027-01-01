package dev.lanthoor.spendly.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.utils.TestDataBuilders
import dev.lanthoor.spendly.data.ai.MlKitPromptTransactionAiModelGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

/** A backup is of one moment, whatever is saved while it is being read. */
@RunWith(AndroidJUnit4::class)
class BackupMomentTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: SpendlyDatabase

    /** A database file, as the app has, so that readers and writers share it the same way. */
    @Before
    fun setUp() {
        context.deleteDatabase(NAME)
        database = Room.databaseBuilder(context, SpendlyDatabase::class.java, NAME).build()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(NAME)
    }

    @Test
    fun aChangeMadeWhileTheTablesAreRead_isNotHalfInTheBackup() = runBlocking {
        var change: Job? = null
        // After the accounts are read and before the expenses, someone adds an account and spends from it
        val accounts = object : AccountDao by database.accountDao() {
            override suspend fun getAllSnapshot() = database.accountDao().getAllSnapshot().also {
                // Apart from the backup's coroutine, as a change from elsewhere in the app would be
                change = CoroutineScope(Dispatchers.IO).launch {
                    val card = database.accountDao().insert(TestDataBuilders.createTestAccountEntity(name = "New card"))
                    database.expenseDao().insert(TestDataBuilders.createTestExpenseEntity(accountId = card))
                }
                // Long enough for the change to be saved, if nothing held it back
                withTimeoutOrNull(1_000) { change?.join() }
            }
        }
        val out = ByteArrayOutputStream()

        val result = repository(accounts).exportAllData(out) {}

        assertTrue("$result", result is ExportResult.Success)
        val backup = Json { ignoreUnknownKeys = true }.decodeFromString<SpendlyExport>(out.toString("UTF-8"))
        assertEquals(emptyList<String>(), backup.accounts.map { it.name })
        assertEquals(emptyList<Long>(), backup.expenses.map { it.accountId })
        // The change itself is not lost
        withTimeout(10_000) { change?.join() }
        assertEquals(1, database.expenseDao().getAllSnapshot().size)
    }

    private fun repository(accounts: AccountDao) = ExportImportRepositoryImpl(
        database.categoryDao(), accounts, database.expenseDao(), database.incomeDao(),
        database.receiptDao(), database.budgetDao(), database.recurringTransactionDao(),
        database.transactionAiEnrichmentDao(), database.importedSmsDao(),
        EnrichSmsTransactionsUseCase(
            CategoryRepositoryImpl(database.categoryDao(), database),
            ExpenseRepositoryImpl(database.expenseDao(), database.receiptDao(), context),
            IncomeRepositoryImpl(database.incomeDao()),
            PreferencesRepositoryImpl(
                PreferenceDataStoreFactory.create { File(folder.root, "moment.preferences_pb") }
            ),
            TransactionAiEnrichmentRepositoryImpl(database.transactionAiEnrichmentDao()),
            MlKitPromptTransactionAiModelGateway(Dispatchers.IO),
            AiEnrichmentEngine()
        ),
        database, context
    )

    private companion object {
        const val NAME = "backup-moment-test.db"
    }
}
