package dev.lanthoor.spendly.domain.sms

/**
 * Tells from a message's wording whether money moved. A word such as "failed" only counts where it
 * says what happened to the payment, not in a shop's name or in advice about what to do if one fails.
 */
object PaymentOutcome {
    private val sentenceBreak = Regex("""(?<=[.!?;])\s+(?=[A-Za-z])|\n+""")

    // The inside of a sentence, where the dots of "Rs.500.00" do not end it
    private const val GAP = """(?:[^.!?]|(?<=\bRs)\.|\.(?=\d)){0,100}?"""

    private const val NOUN = """\b(?:transaction|txn|payment|transfer|purchase|mandate|recharge|autopay)\b"""
    private const val WENT_WRONG = """(?:failed|declined|rejected|unsuccessful|not successful)"""

    private val failures = listOf(
        // "has failed", "was declined"
        """\b(?:has|have|was|is|got|been)\s+(?:been\s+)?$WENT_WRONG\b""",
        // "txn of Rs.500 failed due to", "payment declined."
        """$NOUN$GAP(?<!\bat )(?<!\bto )\b$WENT_WRONG\b(?=\s*(?:[.,:;!(-]|$|(?:due|for|as|by|because|on)\b))""",
        // "Declined! Rs.500 on your card"
        """^\W*(?:(?:transaction|txn|payment)\s+)?(?:failed|declined)\b""",
        """\bcould not be (?:processed|completed)\b"""
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    private val condition = Regex("""\b(?:if|in case|incase)\b""", RegexOption.IGNORE_CASE)

    private val request = Regex(
        """\b(?:(?:has|have) requested\b|requested (?:money|a payment)\b|(?:payment|collect|money) request\b|""" +
            """request(?:ed|ing)? (?:for )?(?:a payment of )?(?:Rs\.?|INR|₹))""",
        RegexOption.IGNORE_CASE
    )

    // Words saying the money has already moved, so a request mentioned beside them was answered
    private val moneyMoved = Regex(
        """(?<!will be )(?<!to be )\b(?:debited|credited|spent|withdrawn|deducted)\b|""" +
            """\byou(?:'ve| have)? paid\b|\b(?:sent|paid)\s+(?:Rs\.?|INR|₹)|\breceived\s+(?:Rs\.?|INR|₹)|[\d.]\s+received\b""",
        RegexOption.IGNORE_CASE
    )

    // A mandate the bank has only taken in, not yet paid
    private val awaitingProcessing = Regex("""\breceived\b$GAP\bfor processing\b""", RegexOption.IGNORE_CASE)

    private val returned = listOf(
        """\b(?:reversed|refunded)\s+(?:back\s+)?(?:to|into|in)\s+(?:your|the|a/c|acc?t)\b""",
        """(?<!will be )(?<!to be )\b(?:credited back|re-?credited)\b""",
        """\b(?:transaction|txn) reversed\b"""
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    private val returnedAfterFailure = Regex("""\b(?:has|have|is|was) (?:been )?(?:reversed|refunded)\b(?!\s+from)""", RegexOption.IGNORE_CASE)

    private val stillToCome = Regex("""\b(?:will|shall|would)\b""", RegexOption.IGNORE_CASE)

    // A reward beside a spend is not the spend coming back
    private val reward = Regex("""\b(?:cashback|reward|points)\b""", RegexOption.IGNORE_CASE)

    /** True when money from a payment has come back, which makes it money received. */
    fun isMoneyBack(body: String): Boolean {
        val failed = hasFailure(body)
        return body.split(sentenceBreak).filterNot { reward.containsMatchIn(it) }.any { sentence ->
            val patterns = if (failed) returned + returnedAfterFailure else returned
            patterns.any { pattern ->
                val match = pattern.find(sentence) ?: return@any false
                val before = sentence.substring(0, match.range.first)
                !condition.containsMatchIn(before) && !stillToCome.containsMatchIn(before.takeLast(30))
            }
        }
    }

    /** True for a payment that did not happen, or has only been asked for. */
    fun didNotHappen(body: String): Boolean {
        if (isMoneyBack(body)) return false
        if (awaitingProcessing.containsMatchIn(body)) return true
        if (request.containsMatchIn(body) && !moneyMoved.containsMatchIn(body)) return true
        return hasFailure(body)
    }

    private fun hasFailure(body: String): Boolean = body.split(sentenceBreak).any { sentence ->
        failures.any { pattern ->
            val match = pattern.find(sentence) ?: return@any false
            !condition.containsMatchIn(sentence.substring(0, match.range.last))
        }
    }
}
