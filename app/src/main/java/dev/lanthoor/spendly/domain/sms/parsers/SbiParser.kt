package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for SBI (State Bank of India) SMS.
 */
class SbiParser : BaseBankParser() {

    /** "A/C X1234 debited by 750.0 on date 20Dec26 trf to SWIGGY Refno", with or without "Rs". */
    private val upiDebit = Regex(
        """debited by\s*(?:Rs\.?\s*|INR\s*)?([\d,]+(?:\.\d+)?)\s*on date\s+\S+\s+trf to\s+(.+?)\s*Ref""",
        RegexOption.IGNORE_CASE
    )

    /** "spent on your SBI Credit Card ending 1234 at SHOP on 20/12/26" */
    private val cardSpend = Regex(
        """SBI Credit Card ending(?: with)?\s*(\d{3,4})(?:\s+at\s+(.+?)\s+on\s+\d)?""",
        RegexOption.IGNORE_CASE
    )

    override fun extractAmount(smsBody: String): Long? {
        return upiDebit.find(smsBody)?.groupValues?.get(1)?.let { parseAmountToPaise(it) }
            ?: super.extractAmount(smsBody)
    }

    override fun extractAccountHint(smsBody: String): String? {
        val sbiPattern = Regex("""(?:Acct\s*XX|A/C\s*X+)(\d{4})""", RegexOption.IGNORE_CASE)
        return cardSpend.find(smsBody)?.groupValues?.get(1)
            ?: sbiPattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        return upiDebit.find(smsBody)?.groupValues?.get(2)?.trim()
            ?: cardSpend.find(smsBody)?.groups?.get(2)?.value?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        val sbiPattern = Regex("""(\d{1,2})([A-Za-z]{3})(\d{2})""")
        return sbiPattern.find(smsBody)?.let { parseDateFromMatch(it, smsTimestamp) }
            ?: super.extractDate(smsBody, smsTimestamp)
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "SBI Debit Transaction"
            TransactionType.INCOME -> "SBI Credit Transaction"
            null -> "SBI Transaction"
        }
    }
}
