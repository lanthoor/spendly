package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for SMS from payment apps, such as
 * "You've paid Rs.80 via PhonePe wallet for NAME. Not you?" and
 * "Paytm payment of Rs.80 to NAME successful on 20-12-26".
 */
class UpiParser : BaseBankParser() {

    private val amount = """(?:Rs\.?|INR|₹)\s*[\d,]+(?:\.\d+)?"""

    // Where a name stops: at the words that say how or when, or at the end of the sentence
    private val nameEnd = """(?=\s+(?:via|using|from|on|successful|is successful|was successful)\b|\.\s|\.$|$)"""

    private val successfulPayment =
        Regex("""\bpayment of $amount to .+? (?:is |was )?successful\b""", RegexOption.IGNORE_CASE)
    private val notSuccessful = Regex("""\b(?:not|un)\s*successful\b""", RegexOption.IGNORE_CASE)
    private val walletPayee = Regex("""PhonePe wallet for (.+?)(?=\.\s|\.$|$)""", RegexOption.IGNORE_CASE)
    private val paidPayee =
        Regex("""$amount\s+(?:paid\s+|sent\s+)?to\s+(?!your\b)(.+?)$nameEnd""", RegexOption.IGNORE_CASE)
    private val payer =
        Regex("""$amount\s+(?:received\s+|credited\s+)?from\s+(?!your\b)(.+?)$nameEnd""", RegexOption.IGNORE_CASE)

    override fun extractTransactionType(smsBody: String): TransactionType? {
        val paymentWentThrough =
            successfulPayment.containsMatchIn(smsBody) && !notSuccessful.containsMatchIn(smsBody)
        return when {
            smsBody.contains("sent", ignoreCase = true) -> TransactionType.EXPENSE
            smsBody.contains("paid", ignoreCase = true) -> TransactionType.EXPENSE
            smsBody.contains("received", ignoreCase = true) -> TransactionType.INCOME
            else -> super.extractTransactionType(smsBody)
                ?: TransactionType.EXPENSE.takeIf { paymentWentThrough }
        }
    }

    override fun extractMerchant(smsBody: String): String? {
        val upiIdPattern = Regex("""(?:to|from)\s+([\w.-]+@[\w.-]+)""", RegexOption.IGNORE_CASE)
        upiIdPattern.find(smsBody)?.let { return it.groupValues[1].trimEnd('.') }
        val named = walletPayee.find(smsBody) ?: paidPayee.find(smsBody) ?: payer.find(smsBody)
        return named?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "UPI Payment"
            TransactionType.INCOME -> "UPI Receipt"
            null -> "UPI Transaction"
        }
    }
}
