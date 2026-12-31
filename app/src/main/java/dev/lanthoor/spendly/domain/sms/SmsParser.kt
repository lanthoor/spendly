package dev.lanthoor.spendly.domain.sms

import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.domain.model.BankIdentifier

/**
 * Result of SMS parsing with confidence score.
 */
data class ParsedTransaction(
    val amount: Long,  // in paise (e.g., ₹100.50 = 10050)
    val transactionType: TransactionType,  // EXPENSE or INCOME
    val date: Long,  // timestamp in milliseconds
    val description: String,  // merchant name or transaction description
    val accountHint: String?,  // last 4 digits of account/card (e.g., "1234"), or 3 where that is all
    val merchantName: String?,  // extracted merchant name if available
    val confidence: Float  // 0.0-1.0, higher = more confident
) {
    /**
     * Checks if this parsed transaction is reliable enough to show to user.
     * Threshold: 0.7 (70% confidence)
     */
    fun isReliable(): Boolean = confidence >= 0.7f
}

/**
 * Service for parsing bank SMS messages into transaction data.
 *
 * This service uses regex patterns to extract transaction details from
 * SMS messages sent by Indian banks and UPI providers. Each bank has
 * unique SMS formats, so we maintain bank-specific parsing logic.
 *
 * **Confidence Scoring:**
 * - Amount found: +0.4
 * - Transaction type found: +0.3
 * - Account hint found: +0.2
 * - Merchant/description found: +0.1
 *
 * **Minimum confidence:** 0.7 (must find amount + type + either account or merchant)
 */
object SmsParser {
    private const val TAG = "SmsParser"

    /**
     * Attempts to parse a bank SMS message into transaction data.
     *
     * @param smsBody The SMS message body
     * @param sender The SMS sender address
     * @param smsTimestamp The timestamp when SMS was received (fallback for date)
     * @return ParsedTransaction if parsing successful and confidence >= 0.7, null otherwise
     */
    fun parseBankSms(smsBody: String, sender: String, smsTimestamp: Long): ParsedTransaction? {
        // Nothing from a sender that is not on the list is read
        val bank = BankIdentifier.identify(sender)
        if (bank == BankIdentifier.UNKNOWN || shouldRejectSms(smsBody)) {
            return null
        }

        // Return only if confidence is high enough
        return parseAs(bank, smsBody, smsTimestamp)?.takeIf { it.isReliable() }
    }

    /**
     * Every way the message can be read. A stored message does not keep its sender, so comparing it
     * with the inbox has to allow for whichever bank's rules read it there.
     */
    fun readings(smsBody: String, smsTimestamp: Long): List<ParsedTransaction> {
        if (shouldRejectSms(smsBody)) return emptyList()
        return BankIdentifier.entries
            .mapNotNull { parseAs(it, smsBody, smsTimestamp) }
            .filter { it.isReliable() }
            .distinct()
    }

    private fun parseAs(bank: BankIdentifier, smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        return when (bank) {
            BankIdentifier.HDFC -> parseHdfcSms(smsBody, smsTimestamp)
            BankIdentifier.ICICI -> parseIciciSms(smsBody, smsTimestamp)
            BankIdentifier.SBI,
            BankIdentifier.SBI_CARD -> parseSbiSms(smsBody, smsTimestamp)
            BankIdentifier.AXIS -> parseAxisSms(smsBody, smsTimestamp)
            BankIdentifier.KOTAK -> parseKotakSms(smsBody, smsTimestamp)
            BankIdentifier.SCAPIA -> parseScapiaSms(smsBody, smsTimestamp)
            BankIdentifier.UPI_NPCI,
            BankIdentifier.UPI_PAYTM,
            BankIdentifier.UPI_PHONEPE,
            BankIdentifier.UPI_GPAY -> parseUpiSms(smsBody, smsTimestamp)

            BankIdentifier.PNB -> dev.lanthoor.spendly.domain.sms.parsers.PnbParser().parse(smsBody, smsTimestamp)
            BankIdentifier.AU -> dev.lanthoor.spendly.domain.sms.parsers.AuParser().parse(smsBody, smsTimestamp)
            BankIdentifier.FEDERAL -> dev.lanthoor.spendly.domain.sms.parsers.FederalParser().parse(smsBody, smsTimestamp)
            BankIdentifier.CANARA -> dev.lanthoor.spendly.domain.sms.parsers.CanaraParser().parse(smsBody, smsTimestamp)
            BankIdentifier.BANK_OF_BARODA ->
                dev.lanthoor.spendly.domain.sms.parsers.BankOfBarodaParser().parse(smsBody, smsTimestamp)
            BankIdentifier.UNION -> dev.lanthoor.spendly.domain.sms.parsers.UnionParser().parse(smsBody, smsTimestamp)
            BankIdentifier.INDUSIND -> dev.lanthoor.spendly.domain.sms.parsers.IndusIndParser().parse(smsBody, smsTimestamp)
            BankIdentifier.IDFC_FIRST -> dev.lanthoor.spendly.domain.sms.parsers.IdfcFirstParser().parse(smsBody, smsTimestamp)
            else -> parseGenericBankSms(smsBody, smsTimestamp)
        }
    }

    private fun shouldRejectSms(smsBody: String): Boolean {
        val lowerBody = smsBody.lowercase()

        if (PaymentOutcome.didNotHappen(smsBody)) return true

        if (lowerBody.contains("will be debited")) return true
        if (lowerBody.contains("will be credited")) return true
        if (lowerBody.contains("due on")) return true
        if (lowerBody.contains("emi of")) return true

        if (lowerBody.contains("balance is")) return true
        if (lowerBody.contains("avl bal:") && !lowerBody.contains("debited") && !lowerBody.contains(
                "credited"
            )
        ) {
            return true
        }

        if (CodeMessage.carriesCode(smsBody)) return true

        if (lowerBody.contains("bill of")) return true
        if (lowerBody.contains("statement")) return true

        return false
    }

    fun isKnownBankSender(sender: String): Boolean {
        return BankIdentifier.identify(sender) != BankIdentifier.UNKNOWN
    }

    private fun parseHdfcSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.HdfcParser()
        return parser.parse(smsBody, smsTimestamp)
    }

    // ============================================================
    // ICICI Bank SMS Parsing
    // ============================================================

    /**
     * Parses ICICI Bank SMS using IciciParser class.
     */
    private fun parseIciciSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.IciciParser()
        return parser.parse(smsBody, smsTimestamp)
    }

    private fun parseSbiSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.SbiParser()
        return parser.parse(smsBody, smsTimestamp)
    }

    private fun parseAxisSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.AxisParser()
        return parser.parse(smsBody, smsTimestamp)
    }

    private fun parseKotakSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.KotakParser()
        return parser.parse(smsBody, smsTimestamp)
    }

    private fun parseScapiaSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.ScapiaParser()
        return parser.parse(smsBody, smsTimestamp)
    }

    private fun parseUpiSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.UpiParser()
        return parser.parse(smsBody, smsTimestamp)
    }

    // ============================================================
    // Helper Methods
    // ============================================================

    /**
     * Converts amount string to paise (Long).
     * Handles formats: "1,234.56", "1234.5", "1234"
     */
    private fun parseAmountToPaise(amountStr: String): Long? {
        return try {
            // Remove commas and parse as double
            val cleaned = amountStr.replace(",", "")
            val rupees = cleaned.toDoubleOrNull() ?: return null
            // Convert to paise (multiply by 100)
            (rupees * 100).toLong()
        } catch (e: Exception) {
            null
        }
    }

    private fun parseGenericBankSms(smsBody: String, smsTimestamp: Long): ParsedTransaction? {
        val parser = dev.lanthoor.spendly.domain.sms.parsers.GenericParser()
        return parser.parse(smsBody, smsTimestamp)
    }
}
