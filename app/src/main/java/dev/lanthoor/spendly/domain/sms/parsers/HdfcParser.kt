package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType
import java.time.LocalDateTime
import java.time.ZoneId

private val INDIA = ZoneId.of("Asia/Kolkata")

/**
 * Parser for HDFC Bank SMS.
 */
class HdfcParser : BaseBankParser() {

    private val account = Regex(
        """(?:A/c|Card)\s*(?:ending\s+(?:with\s+)?)?[X*]*(\d{4})(?!\d)""",
        RegexOption.IGNORE_CASE
    )
    private val cardSpendPayee = Regex("""\bAt\s+(?:\.\.)?(.+?)\s+On\s+\d{4}-""", RegexOption.IGNORE_CASE)
    private val transfer = Regex("""\bSent\s+(?:Rs\.?|INR)""", RegexOption.IGNORE_CASE)
    private val transferPayee = Regex("""\bTo\s+(.+?)(?:\s+On\s+\d|\s*\n)""", RegexOption.IGNORE_CASE)
    private val towardsPayee = Regex(
        """\btowards\s+(?!your\b)(.+?)(?:\s+from\b|\s+UMRN\b|\s+ID:|\.(?:\s|$)|\s*\n|$)""",
        RegexOption.IGNORE_CASE
    )

    // A card alert writes when it was paid as 2026-12-28:08:26:20, in India's time
    private val cardTime = Regex("""\bOn\s+(\d{4})-(\d{2})-(\d{2}):(\d{2}):(\d{2}):(\d{2})(?!\d)""", RegexOption.IGNORE_CASE)

    // A notice of a payment still to come says "will be deducted"
    private val deducted = Regex("""\bdeducted\b""", RegexOption.IGNORE_CASE)
    private val toBeDeducted = Regex("""\b(?:will|to)\b[^.]{0,30}?\bdeducted\b""", RegexOption.IGNORE_CASE)

    override fun extractTransactionType(smsBody: String): TransactionType? {
        return super.extractTransactionType(smsBody) ?: TransactionType.EXPENSE.takeIf {
            deducted.containsMatchIn(smsBody) && !toBeDeducted.containsMatchIn(smsBody)
        }
    }

    override fun extractAccountHint(smsBody: String): String? {
        return account.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        val atPattern = Regex("""at\s+([A-Z][A-Z\s]+?)(?:\s+on|\.)""", RegexOption.IGNORE_CASE)
        val payee = cardSpendPayee.find(smsBody)
            ?: transferPayee.takeIf { transfer.containsMatchIn(smsBody) }?.find(smsBody)
            ?: atPattern.find(smsBody)
            ?: towardsPayee.find(smsBody)
        return payee?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }

    override fun extractDate(smsBody: String, smsTimestamp: Long): Long? {
        val hdfcPattern = Regex("""(\d{1,2})-([A-Za-z]{3})-(\d{2})""")
        return cardTime.find(smsBody)?.let { indiaTime(it) }
            ?: hdfcPattern.find(smsBody)?.let { parseDateFromMatch(it, smsTimestamp) }
            ?: super.extractDate(smsBody, smsTimestamp)
    }

    /** Null for a date or time that does not exist. */
    private fun indiaTime(match: MatchResult): Long? {
        val (year, month, day, hour, minute) = match.destructured
        val second = match.groupValues[6]
        return runCatching {
            LocalDateTime.of(
                year.toInt(), month.toInt(), day.toInt(), hour.toInt(), minute.toInt(), second.toInt()
            ).atZone(INDIA).toInstant().toEpochMilli()
        }.getOrNull()
    }

    override fun getDefaultDescription(type: TransactionType?): String {
        return when (type) {
            TransactionType.EXPENSE -> "HDFC Debit Transaction"
            TransactionType.INCOME -> "HDFC Credit Transaction"
            null -> "HDFC Transaction"
        }
    }
}
