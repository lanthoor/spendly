package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for Kotak Bank SMS.
 */
class KotakParser : BaseBankParser() {

    /** "Sent Rs.750 from Kotak Bank A/c X1234 to NAME on 20-12-26" */
    private val upiSent = Regex(
        """from Kotak Bank A/c\s*[X*]*(\d{3,4})\s+to\s+(.+?)\s+on\s+\d""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    override fun extractMerchant(smsBody: String): String? {
        return upiSent.find(smsBody)?.groupValues?.get(2)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractAccountHint(smsBody: String): String? {
        val kotakPattern = Regex("""A/c\s*\*+(\d{4})""", RegexOption.IGNORE_CASE)
        return upiSent.find(smsBody)?.groupValues?.get(1)
            ?: kotakPattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        val kotakPattern = Regex("""(\d{1,2})-([A-Za-z]{3})-(\d{2})""")
        return kotakPattern.find(smsBody)?.let { parseDateFromMatch(it, smsTimestamp) }
            ?: extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "Kotak Debit Transaction"
            TransactionType.INCOME -> "Kotak Credit Transaction"
            null -> "Kotak Transaction"
        }
    }
}
