package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for Union Bank of India SMS, such as
 * "A/c*1234 Dr Rs80.00 on 20-12-26 10:15 by MB 6600 NAME, Bal Rs100.00" and
 * "A/c *1234 Debited for Rs:80.00 on 20-12-2026 10:15:00 by Mob Bk".
 */
class UnionParser : BaseBankParser() {

    private val debitOrCredit = Regex("""\bA/c\s*[X*]*\d{3,4}\s+(Dr|Cr)\s+Rs""", RegexOption.IGNORE_CASE)
    private val mobilePayee = Regex("""\bby MB\s+\d+\s+(.+?),\s*Bal""", RegexOption.IGNORE_CASE)

    override fun extractAmount(smsBody: String): Long? {
        // Also "Rs:80.00", which the generic pattern skips over to the balance after it
        val pattern = Regex("""(?:INR|Rs[.:]?|₹)\s*([\d,]+\.?\d*)""", RegexOption.IGNORE_CASE)
        return pattern.find(smsBody)?.groupValues?.get(1)?.let { parseAmountToPaise(it) }
    }

    override fun extractTransactionType(smsBody: String): TransactionType? {
        return when (debitOrCredit.find(smsBody)?.groupValues?.get(1)?.lowercase()) {
            "dr" -> TransactionType.EXPENSE
            "cr" -> TransactionType.INCOME
            else -> super.extractTransactionType(smsBody)
        }
    }

    override fun extractMerchant(smsBody: String): String? {
        return mobilePayee.find(smsBody)?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        return extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }
}
