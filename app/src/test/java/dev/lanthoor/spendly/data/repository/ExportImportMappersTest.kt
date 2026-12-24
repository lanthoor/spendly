package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.local.entities.AccountEntity
import dev.lanthoor.spendly.data.local.entities.BudgetEntity
import dev.lanthoor.spendly.data.local.entities.CategoryEntity
import dev.lanthoor.spendly.data.local.entities.ExpenseEntity
import dev.lanthoor.spendly.data.local.entities.IncomeEntity
import dev.lanthoor.spendly.data.local.entities.ReceiptEntity
import dev.lanthoor.spendly.data.local.entities.RecurringTransactionEntity
import dev.lanthoor.spendly.data.local.entities.TransactionAiEnrichmentEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Everything has to come back from a backup unchanged, apart from the ids, which are new. */
class ExportImportMappersTest {
    private val newIds = IdMappings(
        categories = mutableMapOf(1L to 11L),
        accounts = mutableMapOf(2L to 12L),
        expenses = mutableMapOf(3L to 13L),
        income = mutableMapOf(4L to 14L)
    )
    private val expense = ExpenseEntity(
        id = 3, amount = 420_50, categoryId = 1, date = 5, description = "Swiggy", accountId = 2, createdAt = 6,
        modifiedAt = 7, smsSourceId = 8, smsBody = "Rs.420.50 spent", smsConfidence = 0.9f, smsTimestamp = 9,
        smsReviewed = false
    )
    private val income = IncomeEntity(
        id = 4, amount = 500_00, categoryId = 1, source = "REFUND", date = 5, description = "Refund", accountId = 2,
        isRecurring = true, linkedExpenseId = 3, createdAt = 6, modifiedAt = 7, smsSourceId = 8,
        smsBody = "Rs.500 credited", smsConfidence = 0.8f, smsTimestamp = 9, smsReviewed = false
    )
    private val details = TransactionAiEnrichmentEntity(
        id = 5, transactionType = "EXPENSE", transactionId = 3, status = "ENRICHED", displayDescription = "Dinner",
        counterpartyName = "Swiggy", counterpartyRole = "PAYEE", counterpartyType = "MERCHANT",
        identifierType = "VPA", identifierValue = "a@b", paymentRail = "UPI", confidence = 0.7f, reason = "r",
        modelName = "m", promptVersion = 2, enrichedAt = 3, createdAt = 4, modifiedAt = 5
    )
    private val rent = RecurringTransactionEntity(
        id = 6, transactionType = "EXPENSE", amount = 900_00, categoryId = 1, accountId = 2, description = "Rent",
        frequency = "MONTHLY", nextDate = 3, lastProcessed = 4, createdAt = 5, modifiedAt = 6
    )

    @Test
    fun `an expense and an income keep everything, including whether they were checked`() {
        assertEquals(
            expense.copy(id = 0, categoryId = 11, accountId = 12),
            expense.toExport().toEntity(newIds)
        )
        assertEquals(
            income.copy(id = 0, categoryId = 11, accountId = 12, linkedExpenseId = 13),
            income.toExport().toEntity(newIds)
        )
    }

    @Test
    fun `categories, accounts, budgets and recurring ones keep everything`() {
        val category = CategoryEntity(id = 1, name = "Pets", icon = "pets", color = 5, isCustom = true, sortOrder = 4)
        assertEquals(category.copy(id = 0), category.toExport().toEntity())
        val account = AccountEntity(
            id = 2, name = "Card", type = "CARD", icon = "creditcard", color = 3, isCustom = true, sortOrder = 1,
            createdAt = 5, modifiedAt = 6
        )
        assertEquals(account.copy(id = 0), account.toExport().toEntity())
        val budget = BudgetEntity(
            id = 3, categoryId = 1, amount = 100, month = 12, year = 2026, notification75Sent = true,
            notification100Sent = true, createdAt = 5, modifiedAt = 6
        )
        assertEquals(budget.copy(id = 0, categoryId = 11), budget.toExport().toEntity(newIds))
        assertNull(budget.copy(categoryId = null).toExport().toEntity(newIds).categoryId)
        assertEquals(rent.copy(id = 0, categoryId = 11, accountId = 12), rent.toExport().toEntity(newIds))
    }

    @Test
    fun `a receipt goes to its expense's new id and to its new file`() {
        val receipt = ReceiptEntity(1, 3, "receipts/one.jpg", "JPG", 10, true, 5)
        val backup = receipt.toExport("AAAA")
        assertEquals("AAAA", backup.base64Data)
        assertEquals(receipt.copy(id = 0, expenseId = 13, filePath = "new.jpg"), backup.toEntity(13, "new.jpg"))
    }

    @Test
    fun `AI details follow their transaction`() {
        assertEquals(details.copy(id = 0, transactionId = 13), details.toExport().toEntity(newIds))
        val forIncome = details.copy(transactionType = "INCOME", transactionId = 4)
        assertEquals(forIncome.copy(id = 0, transactionId = 14), forIncome.toExport().toEntity(newIds))
    }

    @Test
    fun `a backup that points at something it lacks is refused`() {
        val nothing = IdMappings()
        listOf(
            { expense.toExport().toEntity(nothing) },
            { income.toExport().toEntity(nothing) },
            { rent.toExport().toEntity(nothing) },
            { rent.toExport().toEntity(IdMappings(categories = mutableMapOf(1L to 11L))) },
            { details.toExport().toEntity(nothing) },
            { details.copy(transactionType = "INCOME").toExport().toEntity(nothing) },
            { details.copy(transactionType = "OTHER").toExport().toEntity(newIds) }
        ).forEach { restore -> assertThrows(IllegalStateException::class.java) { restore() } }
    }
}
