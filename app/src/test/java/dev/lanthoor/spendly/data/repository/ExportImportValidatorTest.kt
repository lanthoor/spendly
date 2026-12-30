package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.exportimport.AccountExport
import dev.lanthoor.spendly.data.exportimport.CategoryExport
import dev.lanthoor.spendly.data.exportimport.ExpenseExport
import dev.lanthoor.spendly.data.exportimport.ExportMetadata
import dev.lanthoor.spendly.data.exportimport.IncomeExport
import dev.lanthoor.spendly.data.exportimport.ReceiptExport
import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import dev.lanthoor.spendly.data.exportimport.TransactionAiEnrichmentExport
import dev.lanthoor.spendly.domain.repository.ImportValidation
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportImportValidatorTest {
    private val expense = ExpenseExport(
        id = 3, amount = 100, categoryId = 1, date = 1, description = "Lunch", accountId = 2, createdAt = 1,
        modifiedAt = 1, smsSourceId = null, smsBody = null, smsConfidence = null, smsTimestamp = null
    )
    private val income = IncomeExport(
        id = 4, amount = 100, categoryId = 1, source = null, date = 1, description = "Refund", accountId = 2,
        isRecurring = false, linkedExpenseId = 3, createdAt = 1, modifiedAt = 1, smsSourceId = null, smsBody = null,
        smsConfidence = null, smsTimestamp = null
    )
    private val details = TransactionAiEnrichmentExport(
        id = 5, transactionType = "EXPENSE", transactionId = 3, status = "PENDING", displayDescription = null,
        counterpartyName = null, counterpartyRole = "", counterpartyType = "", identifierType = "",
        identifierValue = null, paymentRail = "", confidence = null, reason = null, modelName = null,
        promptVersion = 1, enrichedAt = null, createdAt = 1, modifiedAt = 1
    )
    private val backup = SpendlyExport(
        metadata = ExportMetadata(
            appVersion = "1", databaseVersion = 6, exportDate = 1,
            recordCounts = mapOf("categories" to 1, "aiEnrichments" to 1)
        ),
        categories = listOf(CategoryExport(1, "Food", "restaurant", 0, false, 1)),
        accounts = listOf(AccountExport(2, "Bank", "BANK", "bank", 0, false, 1, 1, 1)),
        expenses = listOf(expense),
        income = listOf(income),
        aiEnrichments = listOf(details),
        receipts = emptyList(),
        budgets = emptyList(),
        recurringTransactions = emptyList()
    )

    private fun errors(backup: SpendlyExport) = when (val result = ExportImportValidator().validateExport(backup)) {
        is ImportValidation.Invalid -> result.errors
        ImportValidation.Valid -> emptyList()
    }

    @Test
    fun `a complete backup is accepted`() {
        assertEquals(emptyList<String>(), errors(backup))
        assertEquals(
            emptyList<String>(),
            errors(backup.copy(aiEnrichments = listOf(details.copy(transactionType = "INCOME", transactionId = 4))))
        )
    }

    @Test
    fun `a backup from another currency or a newer app is refused`() {
        val metadata = backup.metadata.copy(currency = "USD", exportVersion = 3)
        assertEquals(
            listOf("Unsupported currency: USD", "Export version 3 not supported"),
            errors(backup.copy(metadata = metadata))
        )
    }

    @Test
    fun `missing records are noticed`() {
        val counts = mapOf("categories" to 2, "aiEnrichments" to 2)
        assertEquals(
            listOf("Category count mismatch", "AI enrichment count mismatch"),
            errors(backup.copy(metadata = backup.metadata.copy(recordCounts = counts)))
        )
    }

    @Test
    fun `transactions must point to records in the backup`() {
        assertEquals(
            listOf(
                "Expense 3 references missing category 8", "Expense 3 references missing account 9",
                "Income 4 references missing category 8", "Income 4 references missing account 9",
                "Income 4 references missing expense 7"
            ),
            errors(
                backup.copy(
                    expenses = listOf(expense.copy(categoryId = 8, accountId = 9)),
                    income = listOf(income.copy(categoryId = 8, accountId = 9, linkedExpenseId = 7))
                )
            )
        )
    }

    @Test
    fun `a receipt must belong to an expense in the backup`() {
        val receipt = ReceiptExport(6, 3, "receipts/a.pdf", "PDF", 4, false, 1, "")
        assertEquals(emptyList<String>(), errors(backup.copy(receipts = listOf(receipt))))
        assertEquals(
            listOf("Receipt 6 references missing expense 9"),
            errors(backup.copy(receipts = listOf(receipt.copy(expenseId = 9))))
        )
    }

    @Test
    fun `AI details must be of a known kind and point to a transaction`() {
        fun errorsOf(details: TransactionAiEnrichmentExport) = errors(backup.copy(aiEnrichments = listOf(details)))
        assertEquals(listOf("AI enrichment 5 references missing expense 9"), errorsOf(details.copy(transactionId = 9)))
        assertEquals(
            listOf("AI enrichment 5 references missing income 3"), errorsOf(details.copy(transactionType = "INCOME"))
        )
        assertEquals(
            listOf("AI enrichment 5 has invalid transaction type LOAN", "AI enrichment 5 has invalid status LOST"),
            errorsOf(details.copy(transactionType = "LOAN", status = "LOST"))
        )
    }
}
