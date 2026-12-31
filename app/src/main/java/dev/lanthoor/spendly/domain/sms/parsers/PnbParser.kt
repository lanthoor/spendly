package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for Punjab National Bank UPI SMS, such as
 * "A/c X1234 debited INR 80.00 Dt 20-12-26 10:15:00 to NAME thru UPI" and
 * "A/c X1234 credited for INR 80.00 on 20-12-26 10:15:00 by NAME thru UPI".
 */
class PnbParser : BaseBankParser() {

    override fun extractAccountHint(smsBody: String): String? {
        val pnbPattern = Regex("""A/c\s*X+(\d{4})""", RegexOption.IGNORE_CASE)
        return pnbPattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        val pnbPattern = Regex("""\d:\d{2}(?::\d{2})?\s+(?:to|by)\s+(.+?)\s+thru\b""", RegexOption.IGNORE_CASE)
        return pnbPattern.find(smsBody)?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        return extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "PNB Debit Transaction"
            TransactionType.INCOME -> "PNB Credit Transaction"
            null -> "PNB Transaction"
        }
    }
}
