package dev.lanthoor.spendly.domain.sms.parsers

/**
 * Parser for IDFC FIRST Bank SMS, which names payees after "towards" as IndusInd does, or as
 * "debited by Rs. 80.00 on 20/12/26; NAME credited".
 */
class IdfcFirstParser : IndusIndParser() {

    private val creditedPayee = Regex(""";\s*([^;.]+?)\s+credited\b""", RegexOption.IGNORE_CASE)

    // The only rupee figure of a card spend abroad is the limit left, not the amount spent
    private val foreignSpend = Regex("""\b(?!INR)[A-Z]{3}\s*[\d,]+(?:\.\d+)?\s+spent\b""")

    override fun extractAmount(smsBody: String): Long? {
        return if (foreignSpend.containsMatchIn(smsBody)) null else super.extractAmount(smsBody)
    }

    override fun extractMerchant(smsBody: String): String? {
        return creditedPayee.find(smsBody)?.groupValues?.get(1)?.trim()
            ?: super.extractMerchant(smsBody)
    }
}
