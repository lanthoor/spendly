package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for Federal Bank SMS, such as
 * "you've received INR 500.00 in your Account XXXXXXXX1234. It was sent by NAME on July 24, 2026" and
 * "Rs 80.00 debited via UPI on 20-12-2026 10:15:00 to VPA shop@bank".
 */
class FederalParser : BaseBankParser() {

    private val incomingSender = Regex("""\bIt was sent by\s+(.+?)\s+on\s""", RegexOption.IGNORE_CASE)

    // "NAME has received Rs 10 from your A/c" is money going out
    private val outgoingPayee = Regex(
        """^(.+?)\s+has received\s+(?:Rs\.?|INR)\s*[\d,.]+\s+from your A/c""",
        RegexOption.IGNORE_CASE
    )
    private val upiPayee = Regex("""\bto\s+(?:VPA\s+)?([\w.-]+@[A-Za-z]\w*)""", RegexOption.IGNORE_CASE)

    override fun extractTransactionType(smsBody: String): TransactionType? {
        return when {
            outgoingPayee.containsMatchIn(smsBody) -> TransactionType.EXPENSE
            incomingSender.containsMatchIn(smsBody) -> TransactionType.INCOME
            else -> super.extractTransactionType(smsBody)
        }
    }

    override fun extractAccountHint(smsBody: String): String? {
        val pattern = Regex("""(?:A/c|card ending with)\s*[X*]*(\d{4})(?!\d)""", RegexOption.IGNORE_CASE)
        return pattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        // A sender is sometimes only a number, which names nobody
        val named = incomingSender.find(smsBody)?.groupValues?.get(1)?.takeIf { name -> name.any { it.isLetter() } }
        return named
            ?: (outgoingPayee.find(smsBody) ?: upiPayee.find(smsBody))?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        // "18AUG2026", whose year the generic pattern would cut to "20"
        val joined = Regex("""(\d{1,2})([A-Za-z]{3})(\d{4})""").find(smsBody)
        return joined?.let { parseDateFromMatch(it, smsTimestamp) }
            ?: extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }
}
