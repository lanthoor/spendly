package dev.lanthoor.spendly.domain.sms

data class SmsFingerprint(
    /** Empty when unknown, as for a saved transaction. */
    val sender: String,
    val body: String,
    val timestamp: Long,
    /** The text with its numbers taken out, the same for two messages a bank writes the same way. */
    val wording: String,
    /** Amount, type, account and place, or null when the message gives too little to go by. */
    val paymentKey: String?,
    val referenceKey: String?
)

object SmsFingerprintFactory {
    private val senderPrefixRegex = Regex("^[a-z]{2}-")
    private val numberRegex = Regex("""\d+(?:[.,]\d+)*""")
    private val collapseWhitespaceRegex = Regex("\\s+")

    // The 12-digit number a UPI payment carries, the same in the bank's message and the payment app's
    private val upiReferenceRegex =
        Regex("""(?:\bupi(?:\s*ref)?(?:\s*no)?|\bref(?:\s*no)?|\brrn)[\s.:/#-]*(\d{12})(?!\d)""")

    fun create(
        sender: String?,
        body: String,
        timestamp: Long,
        parsed: ParsedTransaction?
    ): SmsFingerprint {
        val normalizedSender = normalizeSender(sender)
        val normalizedBody = normalizeBody(body)

        val hasStrongSemanticFields = parsed != null &&
            (fullEnding(parsed) != null || parsed.merchantName?.isNotBlank() == true)

        val paymentKey = if (hasStrongSemanticFields) {
            val parsedTransaction = checkNotNull(parsed)
            val accountHint = normalizeToken(fullEnding(parsedTransaction))
            val merchant = normalizeToken(parsedTransaction.merchantName ?: parsedTransaction.description)
            "a:${parsedTransaction.amount}|ty:${parsedTransaction.transactionType.name}|acc:$accountHint|m:$merchant"
        } else {
            null
        }

        val referenceKey = parsed?.let { transaction ->
            upiReferenceRegex.find(normalizedBody)?.let { match ->
                "r:${match.groupValues[1]}|a:${transaction.amount}|ty:${transaction.transactionType.name}"
            }
        }

        return SmsFingerprint(
            sender = normalizedSender,
            body = normalizedBody,
            timestamp = timestamp,
            wording = normalizedBody.replace(numberRegex, "#"),
            paymentKey = paymentKey,
            referenceKey = referenceKey
        )
    }

    // Three digits are too few to tell that two messages are about the same payment
    private fun fullEnding(parsed: ParsedTransaction): String? = parsed.accountHint?.takeIf { it.length >= 4 }

    fun normalizeSender(sender: String?): String {
        val lowered = sender?.trim()?.lowercase().orEmpty()
        return lowered.replace(senderPrefixRegex, "")
    }

    fun normalizeBody(body: String): String {
        return body.trim()
            .lowercase()
            .replace(collapseWhitespaceRegex, " ")
    }

    private fun normalizeToken(value: String?): String {
        if (value.isNullOrBlank()) return "-"
        return value.trim()
            .lowercase()
            .replace(collapseWhitespaceRegex, " ")
    }
}
