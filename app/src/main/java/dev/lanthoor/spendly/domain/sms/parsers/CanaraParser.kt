package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for Canara Bank SMS, such as
 * "Rs.80.00 paid thru A/C XX1234 on 20-12-26 10:15:00 to NAME, UPI Ref 123" and
 * "Acct XXX123 Dr. INR 80.00 on 20/12/26 to NAME; UPI: 123".
 */
class CanaraParser : BaseBankParser() {

    private val paidThrough = Regex("""\bpaid thru A/C\b""", RegexOption.IGNORE_CASE)

    // Only straight after the account, as offers also say "Cr INR"
    private val debitOrCredit = Regex(
        """\b(?:A/c|Acct)\s+[X*]*\d+\s+(Dr|Cr)\.?\s+(?:INR|Rs\.?|₹)""",
        RegexOption.IGNORE_CASE
    )
    private val rtgsSender = Regex("""\bby Sender\s+([^,]+)""", RegexOption.IGNORE_CASE)
    private val counterparty = Regex(
        """\b(?:to|from)\s+([^;,]+?)\s*(?:[;,]\s*(?:UPI|IMPS|NEFT|RTGS)|-Canara)""",
        RegexOption.IGNORE_CASE
    )

    override fun extractTransactionType(smsBody: String): TransactionType? {
        if (paidThrough.containsMatchIn(smsBody)) return TransactionType.EXPENSE
        return when (debitOrCredit.find(smsBody)?.groupValues?.get(1)?.lowercase()) {
            "dr" -> TransactionType.EXPENSE
            "cr" -> TransactionType.INCOME
            else -> super.extractTransactionType(smsBody)
        }
    }

    override fun extractMerchant(smsBody: String): String? {
        return (rtgsSender.find(smsBody) ?: counterparty.find(smsBody))?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        return extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }
}
