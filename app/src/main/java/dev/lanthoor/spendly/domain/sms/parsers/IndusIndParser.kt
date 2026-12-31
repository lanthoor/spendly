package dev.lanthoor.spendly.domain.sms.parsers

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Parser for IndusInd Bank SMS, such as
 * "A/c *XX1234 debited by Rs 80.00 towards shop@bank. RRN: 123".
 */
open class IndusIndParser : BaseBankParser() {

    private val towardsPayee = Regex(
        """\btowards\s+(?!your\b)(.+?)(?:\.(?:\s|$)|\s+from\b|$)""",
        RegexOption.IGNORE_CASE
    )

    // "towards IMPS/123" names how the money went, not who got it
    private val paymentRail = Regex("""^(?:IMPS|NEFT|RTGS|ACH|UPI)\b""", RegexOption.IGNORE_CASE)

    override fun extractAccountHint(smsBody: String): String? {
        // "201***123456" ends in 3456
        val pattern = Regex("""\*{2,}\d*?(\d{4})(?!\d)""")
        return pattern.find(smsBody)?.groupValues?.get(1)
            ?: super.extractAccountHint(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        val payee = towardsPayee.find(smsBody)?.groupValues?.get(1)?.trim()
        return payee?.takeUnless { paymentRail.containsMatchIn(it) }
            ?: super.extractMerchant(smsBody)
    }
}
