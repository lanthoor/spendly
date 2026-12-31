package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for AU Small Finance Bank card SMS, such as
 * "INR 250.00 spent at SHOP on AU Bank Credit Card x1234 20-12-26".
 */
class AuParser : BaseBankParser() {

    private val cardSpend = Regex(
        """spent at\s+(.+?)\s+on AU Bank Credit Card\s*[xX*]*(\d{3,4})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    override fun extractAccountHint(smsBody: String): String? {
        return cardSpend.find(smsBody)?.groupValues?.get(2)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        return cardSpend.find(smsBody)?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        return extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "AU Debit Transaction"
            TransactionType.INCOME -> "AU Credit Transaction"
            null -> "AU Transaction"
        }
    }
}
