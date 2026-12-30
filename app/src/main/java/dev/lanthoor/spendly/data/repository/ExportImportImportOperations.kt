package dev.lanthoor.spendly.data.repository

import android.content.Context
import android.util.Log
import dev.lanthoor.spendly.data.exportimport.BudgetExport
import dev.lanthoor.spendly.data.exportimport.ExpenseExport
import dev.lanthoor.spendly.data.exportimport.IncomeExport
import dev.lanthoor.spendly.data.exportimport.ReceiptExport
import dev.lanthoor.spendly.data.exportimport.RecurringTransactionExport
import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.data.local.dao.BudgetDao
import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.dao.ExpenseDao
import dev.lanthoor.spendly.data.local.SmsBodyHash
import dev.lanthoor.spendly.data.local.dao.ImportedSmsDao
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.entities.ImportedSmsEntity
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.dao.RecurringTransactionDao
import dev.lanthoor.spendly.data.local.dao.TransactionAiEnrichmentDao
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.utils.FileUtils
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException

private const val IMPORT_TAG = "ExportImportImportOperations"

class ExportImportImportOperations(
    private val categoryDao: CategoryDao,
    private val accountDao: AccountDao,
    private val expenseDao: ExpenseDao,
    private val incomeDao: IncomeDao,
    private val receiptDao: ReceiptDao,
    private val budgetDao: BudgetDao,
    private val recurringTransactionDao: RecurringTransactionDao,
    private val transactionAiEnrichmentDao: TransactionAiEnrichmentDao,
    private val importedSmsDao: ImportedSmsDao,
    private val context: Context
) {

    /** Receipt files are left alone here: until the restore is saved, the old receipts still point to them. */
    suspend fun clearUserData() {
        receiptDao.deleteAll()
        expenseDao.deleteAll()
        incomeDao.deleteAll()
        budgetDao.deleteAll()
        recurringTransactionDao.deleteAll()
        transactionAiEnrichmentDao.deleteAll()
        importedSmsDao.deleteAll()

        categoryDao.deleteCustomCategories()
        accountDao.deleteCustomAccounts()
    }

    suspend fun importMasterData(export: SpendlyExport): IdMappings {
        val mappings = IdMappings()

        export.categories.forEach { categoryExport ->
            if (!categoryExport.isCustom) {
                val existing = categoryDao.getCategoryByName(categoryExport.name)
                if (existing != null) {
                    mappings.categories[categoryExport.id] = existing.id
                } else {
                    val newId = categoryDao.insert(categoryExport.toEntity())
                    mappings.categories[categoryExport.id] = newId
                }
            } else {
                val newId = categoryDao.insert(categoryExport.toEntity())
                mappings.categories[categoryExport.id] = newId
            }
        }

        export.accounts.forEach { accountExport ->
            if (!accountExport.isCustom) {
                val existing = accountDao.getAccountByName(accountExport.name)
                if (existing != null) {
                    mappings.accounts[accountExport.id] = existing.id
                } else {
                    val newId = accountDao.insert(accountExport.toEntity())
                    mappings.accounts[accountExport.id] = newId
                }
            } else {
                val newId = accountDao.insert(accountExport.toEntity())
                mappings.accounts[accountExport.id] = newId
            }
        }

        return mappings
    }

    suspend fun importExpenses(
        expenses: List<ExpenseExport>,
        mappings: IdMappings,
        onProgress: (ImportProgress) -> Unit
    ) = coroutineScope {
        expenses.forEachIndexed { index, expenseExport ->
            ensureActive()
            onProgress(ImportProgress.ImportingExpenses(index + 1, expenses.size))

            val newId = expenseDao.insert(expenseExport.toEntity(mappings))
            mappings.expenses[expenseExport.id] = newId
        }
    }

    /**
     * Moves the files that [ReceiptUnpacker] wrote into [unpacked] to where receipts are kept.
     * Returns how many receipts had no usable file in the backup and were left out.
     */
    suspend fun importReceipts(
        receipts: List<ReceiptExport>,
        unpacked: File,
        mappings: IdMappings,
        onProgress: (ImportProgress) -> Unit
    ): Int = coroutineScope {
        var notRestored = 0
        val receiptsDir = FileUtils.getReceiptsDirectory(context)

        receipts.forEachIndexed { index, receiptExport ->
            ensureActive()
            onProgress(ImportProgress.ImportingReceipts(index + 1, receipts.size))

            val newExpenseId = mappings.expenses[receiptExport.expenseId]
                ?: throw IllegalStateException("Missing expense ID mapping: ${receiptExport.expenseId}")

            val fileName = receiptExport.filePath
            if (fileName.isEmpty()) {
                notRestored++
                return@forEachIndexed
            }
            // A file that cannot be moved fails the restore, which keeps the receipts there were
            if (!File(unpacked, fileName).renameTo(File(receiptsDir, fileName))) {
                throw IOException("Could not keep the file of receipt ${receiptExport.id}")
            }
            receiptDao.insert(receiptExport.toEntity(newExpenseId, "receipts/$fileName"))
        }
        notRestored
    }

    suspend fun importIncome(
        income: List<IncomeExport>,
        mappings: IdMappings,
        onProgress: (ImportProgress) -> Unit
    ) = coroutineScope {
        income.forEachIndexed { index, incomeExport ->
            ensureActive()
            onProgress(ImportProgress.ImportingIncome(index + 1, income.size))

            val newId = incomeDao.insert(incomeExport.toEntity(mappings))
            mappings.income[incomeExport.id] = newId
        }
    }

    suspend fun importBudgets(
        budgets: List<BudgetExport>,
        mappings: IdMappings
    ) = coroutineScope {
        budgets.forEach { budgetExport ->
            ensureActive()
            budgetDao.insert(budgetExport.toEntity(mappings))
        }
    }

    suspend fun importRecurringTransactions(
        recurring: List<RecurringTransactionExport>,
        mappings: IdMappings
    ) = coroutineScope {
        recurring.forEach { recurringExport ->
            ensureActive()
            recurringTransactionDao.insert(recurringExport.toEntity(mappings))
        }
    }

    suspend fun importAiEnrichments(
        aiEnrichments: List<dev.lanthoor.spendly.data.exportimport.TransactionAiEnrichmentExport>,
        mappings: IdMappings
    ) = coroutineScope {
        aiEnrichments.forEach { enrichmentExport ->
            ensureActive()
            try {
                transactionAiEnrichmentDao.insert(enrichmentExport.toEntity(mappings))
            } catch (e: Exception) {
                Log.w(IMPORT_TAG, "Skipping invalid AI enrichment ${enrichmentExport.id}", e.forLog())
            }
        }
    }

    /** An older backup has no record of the SMS read, so it is made from its transactions. */
    suspend fun importReadSms(export: SpendlyExport) = coroutineScope {
        val read = if (export.metadata.databaseVersion >= FIRST_VERSION_WITH_READ_SMS) {
            export.importedSms.map { it.toEntity() }
        } else {
            (export.expenses.map { it.smsBody to it.smsTimestamp } + export.income.map { it.smsBody to it.smsTimestamp })
                .mapNotNull { (body, at) ->
                    if (body == null || at == null) return@mapNotNull null
                    ImportedSmsEntity(bodyHash = SmsBodyHash.of(body), sender = null, sentAt = at)
                }
        }
        read.forEach {
            ensureActive()
            importedSmsDao.insert(it)
        }
    }
}

private const val FIRST_VERSION_WITH_READ_SMS = 8
