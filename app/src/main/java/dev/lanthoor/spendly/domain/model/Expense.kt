package dev.lanthoor.spendly.domain.model

/**
 * Domain model representing an expense transaction.
 * All amounts are stored in paise (Long) for zero precision loss.
 */
data class Expense(
    val id: Long = 0,
    val amount: Long, // in paise
    val categoryId: Long?, // nullable - defaults to Others
    val date: Long, // timestamp in milliseconds
    val description: String,
    val accountId: Long, // required - defaults to Account.DEFAULT_ACCOUNT_ID (1)
    val createdAt: Long,
    val modifiedAt: Long,
    val receipts: List<Receipt> = emptyList(),
    val smsSourceId: Long? = null, // Link to SMS that created this expense (for audit trail)
    val smsBody: String? = null, // Original SMS text for reference
    val smsConfidence: Float? = null, // Parsing confidence score (0.0-1.0)
    val smsTimestamp: Long? = null, // When SMS was received (Unix timestamp)
    val smsReviewed: Boolean = true // False until someone has checked a transaction read from an SMS
) {
    val isFromSms: Boolean get() = smsBody != null
}
