package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for Bank of Baroda SMS, such as
 * "Rs.80.00 Dr. from A/C XXXXXX1234 and Cr. to shop@bank" and
 * "Rs.80 transferred from A/c ...1234 to:NAME. Total Bal:Rs.100CR".
 */
class BankOfBarodaParser : BaseBankParser() {

    private val debitedFrom = Regex("""\bDr\.?\s+from\s+A/c\b""", RegexOption.IGNORE_CASE)
    private val transferredFrom = Regex("""\btransferred from A/c\b""", RegexOption.IGNORE_CASE)

    // "Cr. to" a payee only says who was paid when the message also says "Dr. from"
    private val creditedPayee = Regex("""\bCr\.?\s+to\s+([\w.-]+@[A-Za-z]\w*)""", RegexOption.IGNORE_CASE)
    private val transferPayee = Regex("""\bto:\s*(.+?)\.\s*Total Bal""", RegexOption.IGNORE_CASE)

    override fun extractTransactionType(smsBody: String): TransactionType? {
        val goingOut = debitedFrom.containsMatchIn(smsBody) || transferredFrom.containsMatchIn(smsBody)
        return if (goingOut) TransactionType.EXPENSE else super.extractTransactionType(smsBody)
    }

    override fun extractAccountHint(smsBody: String): String? {
        // The last four of however many digits are shown
        val pattern = Regex("""A/c\s*(?:[X*]+|\.+)\s*\d*?(\d{4})(?!\d)""", RegexOption.IGNORE_CASE)
        return pattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        val payee = transferPayee.find(smsBody)
            ?: creditedPayee.takeIf { debitedFrom.containsMatchIn(smsBody) }?.find(smsBody)
        return payee?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        return extractDashedDate(smsBody, smsTimestamp)
            ?: super.extractDate(smsBody, smsTimestamp)
    }
}
