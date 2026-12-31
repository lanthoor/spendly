package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.local.entities.ImportedSmsEntity
import dev.lanthoor.spendly.data.local.dao.ImportedSmsDao
import dev.lanthoor.spendly.data.local.SmsBodyHash
import android.content.ContextWrapper
import androidx.room.InvalidationTracker
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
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
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.utils.FileUtils
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.unused
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.concurrent.Executor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * What happens to the receipt files around a restore. What the database keeps and undoes is covered
 * by BackupRoundTripTest on the emulator.
 */
class ExportImportRestoreTest {
    private val picture = "%PDF picture"

    @get:Rule
    val folder = TemporaryFolder()

    /** What the receipts table holds once the restore is over, saved or undone. */
    private var receiptsAfter = emptyList<ReceiptEntity>()
    private var failing = false
    private var cannotList = false
    private var holdsRecords = false
    private var unwritable = false
    private var version = 8
    private var smsBody: String? = null
    private var smsAt: Long? = null
    private val readSms = mutableListOf<ImportedSmsEntity>()

    private val food = CategoryEntity(id = 1, name = "Food", icon = "food", color = 1, isCustom = true, sortOrder = 1)
    private val wallet = AccountEntity(
        id = 2, name = "Wallet", type = "CASH", icon = "wallet", color = 1, isCustom = true, sortOrder = 1,
        createdAt = 1, modifiedAt = 1
    )
    private val lunch = ExpenseEntity(
        id = 3, amount = 100, categoryId = 1, accountId = 2, date = 1, description = "Lunch", createdAt = 1,
        modifiedAt = 1
    )
    private val bill = ReceiptEntity(
        id = 4, expenseId = 3, filePath = "receipts/old.jpg", fileType = "PDF", fileSizeBytes = 7, compressed = false,
        createdAt = 1
    )

    private val salary = IncomeEntity(
        id = 5, amount = 500, categoryId = 1, source = "OTHER", accountId = 2, date = 1, description = "Pay",
        linkedExpenseId = null, createdAt = 1, modifiedAt = 1
    )

    private val repository by lazy {
        ExportImportRepositoryImpl(
            categoryDao = object : CategoryDao by unused() {
                override suspend fun getAllSnapshot() = listOf(food).filter { holdsRecords }
                override suspend fun insert(category: CategoryEntity) = 11L
                override suspend fun deleteCustomCategories() = Unit
            },
            accountDao = object : AccountDao by unused() {
                override suspend fun getAllSnapshot() = listOf(wallet).filter { holdsRecords }
                override suspend fun insert(account: AccountEntity) = 12L
                override suspend fun deleteCustomAccounts() = Unit
            },
            expenseDao = object : ExpenseDao by unused() {
                override suspend fun getAllSnapshot() = listOf(lunch.copy(smsBody = smsBody, smsTimestamp = smsAt))
                    .filter { holdsRecords }
                override suspend fun insert(expense: ExpenseEntity) = 13L
                override suspend fun deleteAll() = Unit
            },
            incomeDao = object : IncomeDao by unused() {
                override suspend fun getAllSnapshot() = listOf(salary).filter { holdsRecords && smsBody != null }
                override suspend fun insert(income: IncomeEntity) = 15L
                override suspend fun deleteAll() = Unit
            },
            receiptDao = object : ReceiptDao by unused() {
                override suspend fun getAllSnapshot() = if (cannotList) throw IOException("unreadable") else receiptsAfter
                override suspend fun insert(receipt: ReceiptEntity): Long {
                    receiptsAfter = receiptsAfter.filter { it.id != 0L && it != bill } + receipt
                    return 14
                }
                override suspend fun deleteAll() = Unit
            },
            budgetDao = object : BudgetDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<BudgetEntity>()
                override suspend fun deleteAll() {
                    if (failing) throw IOException("stopped")
                }
            },
            recurringTransactionDao = object : RecurringTransactionDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<RecurringTransactionEntity>()
                override suspend fun deleteAll() = Unit
            },
            transactionAiEnrichmentDao = object : TransactionAiEnrichmentDao by unused() {
                override suspend fun getAllSnapshot() = emptyList<TransactionAiEnrichmentEntity>()
                override suspend fun deleteAll() = Unit
            },
            importedSmsDao = object : ImportedSmsDao by unused() {
                override suspend fun getAllSnapshot() = readSms.toList()
                override suspend fun insert(sms: ImportedSmsEntity): Long {
                    readSms += sms
                    return readSms.size.toLong()
                }
                override suspend fun deleteAll() = readSms.clear()
            },
            enrichSmsTransactionsUseCase = EnrichSmsTransactionsUseCase(
                unused(), unused(), unused(), unused(), unused(), unused(), AiEnrichmentEngine()
            ),
            database = FakeDatabase { version },
            context = object : ContextWrapper(null) {
                override fun getFilesDir(): File = if (unwritable) File(folder.root, "receipts/old.jpg") else folder.root
                override fun getCacheDir(): File = folder.root
            }
        )
    }

    private fun oldFile() = File(folder.root, "receipts/old.jpg").apply {
        parentFile?.mkdirs()
        writeText(picture)
    }

    private fun backupOfNothing(): ByteArray {
        val file = ByteArrayOutputStream()
        runBlocking { repository.exportAllData(file) {} }
        return file.toByteArray()
    }

    private fun restore(backup: ByteArray, after: suspend () -> Unit = {}) =
        runBlocking { repository.importAllData(backup.inputStream(), {}, onAfterImport = after) }

    private fun protectedBackup(password: String): ByteArray {
        val file = ByteArrayOutputStream()
        runBlocking { repository.exportAllData(file, password.toCharArray()) {} }
        return file.toByteArray()
    }

    private fun restoreProtected(backup: ByteArray, password: String?) = runBlocking {
        repository.importAllData(backup.inputStream(), {}, password?.toCharArray())
    }

    private fun problem(result: ImportResult) = (result as ImportResult.Failure).problem

    @Test
    fun `a protected backup is unreadable without its password, and restores with it`() {
        holdsRecords = true
        receiptsAfter = listOf(bill)
        oldFile()

        val backup = protectedBackup("secret")

        assertTrue(isProtectedBackup(backup))
        assertFalse(backup.decodeToString().contains("Lunch"))
        assertTrue(runBlocking { repository.isProtected(backup.inputStream()) })
        assertTrue(runBlocking { repository.opensWith(backup.inputStream(), "secret".toCharArray()) })
        assertFalse(runBlocking { repository.opensWith(backup.inputStream(), "Secret".toCharArray()) })

        for (password in listOf(null, "Secret")) {
            assertEquals(BackupProblem.WRONG_PASSWORD, problem(restoreProtected(backup, password)))
        }
        val damaged = backup.clone().also { it[it.size - 1] = (it.last() + 1).toByte() }
        assertEquals(BackupProblem.NOT_A_BACKUP, problem(restoreProtected(damaged, "secret")))
        assertEquals("Nothing was touched", listOf(bill), receiptsAfter)

        val result = restoreProtected(backup, "secret")

        assertTrue(result.toString(), result is ImportResult.Success)
        assertEquals(listOf(picture), receiptTexts())
        assertFalse(File(folder.root, FileUtils.RESTORE_DRAFT).exists())
        assertFalse(File(folder.root, FileUtils.BACKUP_DRAFT).exists())
    }

    @Test
    fun `a backup without a password is not asked for one`() {
        assertFalse(runBlocking { repository.isProtected(backupOfNothing().inputStream()) })
    }


    @Test
    fun `a restore that fails keeps the files the receipts still point to`() {
        val old = oldFile()
        receiptsAfter = listOf(bill)
        val backup = backupOfNothing()
        failing = true

        assertTrue(restore(backup) is ImportResult.Failure)

        assertEquals(picture, old.readText())
    }

    @Test
    fun `a restore that is saved removes the files nothing points to`() {
        val backup = backupOfNothing()
        val old = oldFile()

        assertTrue(restore(backup) is ImportResult.Success)

        assertTrue(!old.exists())
    }

    @Test
    fun `a failing step after the restore does not fail it`() {
        val result = restore(backupOfNothing()) { throw IOException("no model") }

        assertTrue(result is ImportResult.Success)
    }

    private fun backupWithAReceipt(): ByteArray {
        holdsRecords = true
        receiptsAfter = listOf(bill)
        oldFile()
        return backupOfNothing()
    }

    private fun receiptTexts() = File(folder.root, "receipts").listFiles().orEmpty().map { it.readText() }

    @Test
    fun `a restored receipt gets a new file, and the old one goes`() {
        val backup = backupWithAReceipt()

        val result = restore(backup) as ImportResult.Success

        assertEquals(0 to 1, result.receiptsNotRestored to result.recordCounts["receipts"])
        assertEquals(listOf(picture), receiptTexts())
        assertTrue(receiptsAfter.single().filePath != bill.filePath)
    }

    @Test
    fun `a receipt the backup has no file for is counted`() {
        holdsRecords = true
        receiptsAfter = listOf(bill)

        val result = restore(backupOfNothing()) as ImportResult.Success

        assertEquals(1, result.receiptsNotRestored)
    }

    @Test
    fun `a receipt that is damaged in the backup is left out`() {
        val backup = String(backupWithAReceipt()).replace(Regex(""""base64Data": "[^"]+""""), """"base64Data": "*"""")

        val result = restore(backup.toByteArray()) as ImportResult.Success

        assertEquals(1, result.receiptsNotRestored)
        assertEquals(0, result.recordCounts["receipts"])
    }

    /** A backup whose receipt claims to be [type] and holds [content]. */
    private fun backupHolding(type: String, content: ByteArray): ByteArray {
        val encoded = Base64.getEncoder().encodeToString(content)
        return String(backupWithAReceipt())
            .replace(Regex(""""base64Data": "[^"]+""""), """"base64Data": "$encoded"""")
            .replace(""""fileType": "PDF"""", """"fileType": "$type"""")
            .toByteArray()
    }

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2)

    private fun assertLeftOut(backup: ByteArray) {
        receiptsAfter = emptyList()
        val result = restore(backup) as ImportResult.Success

        assertEquals(1 to 0, result.receiptsNotRestored to result.recordCounts["receipts"])
        assertEquals(emptyList<String>(), receiptTexts())
    }

    @Test
    fun `a file that is no picture or PDF is left out, whatever it claims to be`() {
        assertLeftOut(backupHolding("JPG", "<html></html>".toByteArray()))
    }

    @Test
    fun `a picture that claims to be a PDF is left out`() {
        assertLeftOut(backupHolding("PDF", jpeg))
    }

    @Test
    fun `a file of a type the app does not keep is left out`() {
        assertLeftOut(backupHolding("../x".repeat(100), jpeg))
    }

    @Test
    fun `a file larger than the app saves is left out`() {
        assertLeftOut(backupHolding("JPG", jpeg.copyOf(5 * 1024 * 1024 + 1)))
    }

    @Test
    fun `a file far too large is not even decoded`() {
        assertLeftOut(backupHolding("JPG", jpeg.copyOf(6 * 1024 * 1024)))
    }

    @Test
    fun `a picture saved as JPEG under its old type is kept, with its real size`() {
        val result = restore(backupHolding("PNG", jpeg)) as ImportResult.Success

        assertEquals(0, result.receiptsNotRestored)
        val receipt = receiptsAfter.single()
        assertTrue(receipt.filePath.endsWith(".png"))
        assertEquals(jpeg.size.toLong(), receipt.fileSizeBytes)
    }

    @Test
    fun `receipt pictures read from a backup do not stay behind`() {
        val backup = backupWithAReceipt()
        val unpacked = File(folder.root, "receipts-restoring")
        unpacked.mkdirs()
        File(unpacked, "left-by-a-closed-app.jpg").writeText("old")
        failing = true

        assertTrue(restore(backup) is ImportResult.Failure)

        assertTrue(!unpacked.exists())
        assertEquals(listOf(picture), receiptTexts())
    }

    @Test
    fun `a receipt that cannot be unpacked fails the restore`() {
        val backup = backupWithAReceipt()
        unwritable = true

        assertTrue(restore(backup) is ImportResult.Failure)

        assertEquals(listOf(picture), receiptTexts())
    }

    @Test
    fun `a receipt file that cannot be written fails the restore`() {
        val backup = backupWithAReceipt()
        File(folder.root, "receipts").deleteRecursively()
        File(folder.root, "receipts").writeText("in the way")

        assertTrue(restore(backup) is ImportResult.Failure)
    }

    @Test
    fun `files that cannot be tidied up now do not fail the restore`() {
        val backup = backupOfNothing()
        val old = oldFile()
        cannotList = true

        assertTrue(restore(backup) is ImportResult.Success)
        assertTrue(old.exists())
    }

    @Test
    fun `a file that is no backup leaves the receipt files alone`() {
        val old = oldFile()

        assertTrue(restore("holiday photos".toByteArray()) is ImportResult.Failure)

        assertTrue(old.exists())
    }

    @Test
    fun `the record of SMS read comes back from a backup`() {
        val read = ImportedSmsEntity(bodyHash = "abc", sender = "hdfcbk", sentAt = 9)
        readSms += read
        val backup = backupOfNothing()
        readSms.clear()
        readSms += read.copy(bodyHash = "read after the backup")

        assertTrue(restore(backup) is ImportResult.Success)

        assertEquals(listOf(read), readSms.map { it.copy(id = 0) })
    }

    @Test
    fun `a backup from before that record gets one from its SMS transactions`() {
        holdsRecords = true
        version = 7
        smsBody = "Rs 1 debited"
        smsAt = 42
        val backup = backupOfNothing()

        assertTrue(restore(backup) is ImportResult.Success)

        val made = ImportedSmsEntity(bodyHash = SmsBodyHash.of("Rs 1 debited"), sender = null, sentAt = 42)
        assertEquals(listOf(made), readSms.toList())
    }

    private class FakeDatabase(private val schema: () -> Int) : SpendlyDatabase() {
        override val transactionExecutor = Executor { it.run() }
        override val openHelper: SupportSQLiteOpenHelper = object : SupportSQLiteOpenHelper by unused() {
            override val readableDatabase = object : SupportSQLiteDatabase by unused() {
                override var version: Int
                    get() = schema()
                    set(_) = Unit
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
        override fun createInvalidationTracker(): InvalidationTracker = InvalidationTracker(this, "unused")
        override fun clearAllTables() = Unit
    }
}
