package dev.lanthoor.spendly.utils

data class SmsFingerprint(
    val strictKey: String,
    val strictBodyTimestampKey: String,
    val strictBodySenderKey: String,
    val hasSender: Boolean,
    val semanticSenderKey: String?,
    val semanticAnySenderKey: String?,
    val referenceKey: String?,
    val timestamp: Long
)

object SmsFingerprintFactory {
    private val senderPrefixRegex = Regex("^[a-z]{2}-")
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

        val strictKey = "s:$normalizedSender|b:$normalizedBody|t:$timestamp"
        val strictBodyTimestampKey = "b:$normalizedBody|t:$timestamp"
        val strictBodySenderKey = "s:$normalizedSender|b:$normalizedBody"
        val hasSender = normalizedSender.isNotBlank()

        val hasStrongSemanticFields = parsed != null &&
            (fullEnding(parsed) != null || parsed.merchantName?.isNotBlank() == true)

        val semanticAnySenderKey = if (hasStrongSemanticFields) {
            val parsedTransaction = checkNotNull(parsed)
            val accountHint = normalizeToken(fullEnding(parsedTransaction))
            val merchant = normalizeToken(parsedTransaction.merchantName ?: parsedTransaction.description)
            "a:${parsedTransaction.amount}|ty:${parsedTransaction.transactionType.name}|acc:$accountHint|m:$merchant"
        } else {
            null
        }

        val semanticSenderKey = if (hasSender && semanticAnySenderKey != null) {
            "s:$normalizedSender|$semanticAnySenderKey"
        } else {
            null
        }

        val referenceKey = parsed?.let { transaction ->
            upiReferenceRegex.find(normalizedBody)?.let { match ->
                "r:${match.groupValues[1]}|a:${transaction.amount}|ty:${transaction.transactionType.name}"
            }
        }

        return SmsFingerprint(
            strictKey = strictKey,
            strictBodyTimestampKey = strictBodyTimestampKey,
            strictBodySenderKey = strictBodySenderKey,
            hasSender = hasSender,
            semanticSenderKey = semanticSenderKey,
            semanticAnySenderKey = semanticAnySenderKey,
            referenceKey = referenceKey,
            timestamp = timestamp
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
