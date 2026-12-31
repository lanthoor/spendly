package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for ICICI Bank SMS.
 */
class IciciParser : BaseBankParser() {

    override fun extractAccountHint(smsBody: String): String? {
        val iciciPattern = Regex("""A/C\s*XX(\d{4})""", RegexOption.IGNORE_CASE)
        return iciciPattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        val patterns = listOf(
            // UPI payment: "debited for Rs 500 on 20-Dec-26; SHOP credited."
            Regex(""";\s*([^;]+?)\s+credited\b""", RegexOption.IGNORE_CASE),
            // UPI receipt: "credited with Rs 500 on 20-Dec-26 from NAME. UPI:"
            Regex("""credited with\b.+?\bfrom\s+(.+?)\.\s*UPI""", RegexOption.IGNORE_CASE),
            Regex("""for\s+(?:UPI/)?(.+?)(?:\.|$)""", RegexOption.IGNORE_CASE)
        )
        return patterns.firstNotNullOfOrNull { it.find(smsBody)?.groupValues?.get(1)?.trim() }
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        val iciciPattern = Regex("""(\d{1,2})-([A-Za-z]{3})-(\d{2})""")
        return iciciPattern.find(smsBody)?.let { parseDateFromMatch(it, smsTimestamp) }
            ?: super.extractDate(smsBody, smsTimestamp)
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "ICICI Debit Transaction"
            TransactionType.INCOME -> "ICICI Credit Transaction"
            null -> "ICICI Transaction"
        }
    }
}
