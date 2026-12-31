package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for Axis Bank SMS.
 */
class AxisParser : BaseBankParser() {

    override fun extractAccountHint(smsBody: String): String? {
        val axisPattern = Regex("""(?:A/c|Card)\s*\*+(\d{4})""", RegexOption.IGNORE_CASE)
        return axisPattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        // Card spend: "using Axis Bank Credit Card no. XX1234 on 20-12-26 ... at SHOP. Avl limit"
        val cardPattern = Regex(
            """Axis Bank Credit Card no\b.*?\bat\s+(.+?)\.?\s*(?:Avl limit|Not you|$)""",
            RegexOption.IGNORE_CASE
        )
        val axisPattern = Regex("""at\s+([A-Z][A-Z\s]+?)(?:\s+on|\s*$)""", RegexOption.IGNORE_CASE)
        val singleLine = smsBody.replace(Regex("""\s+"""), " ").trim()
        return cardPattern.find(singleLine)?.groupValues?.get(1)?.trim()
            ?: axisPattern.find(smsBody)?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        val axisPattern = Regex("""(\d{1,2})-([A-Za-z]{3})-(\d{2})""")
        return axisPattern.find(smsBody)?.let { parseDateFromMatch(it, smsTimestamp) }
            ?: extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "Axis Debit Transaction"
            TransactionType.INCOME -> "Axis Credit Transaction"
            null -> "Axis Transaction"
        }
    }
}
