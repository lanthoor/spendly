package dev.lanthoor.spendly.domain.model

/**
 * Domain model for recurring transactions.
 * Represents a template for creating automatic expense/income records.
 */
data class RecurringTransaction(
    val id: Long = 0,
    val transactionType: String, // "EXPENSE" or "INCOME"
    val amount: Long, // Amount in paise
    val categoryId: Long,
    val accountId: Long, // Account for created transactions
    val description: String,
    val frequency: String, // "DAILY", "WEEKLY", "MONTHLY"
    val nextDate: Long, // Unix timestamp for next occurrence
    val lastProcessed: Long?, // Unix timestamp when last transaction was created
    val createdAt: Long,
    val modifiedAt: Long,
    val dayOfMonth: Int = 0 // Day a monthly one falls on; 0 means the day of nextDate
)
