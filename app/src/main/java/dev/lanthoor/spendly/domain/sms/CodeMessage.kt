package dev.lanthoor.spendly.domain.sms

/**
 * Tells a message that carries a code from an alert that only mentions codes. A code message is
 * for a payment that has not happened yet, and its text must never be saved.
 */
object CodeMessage {
    private const val CODE_NAME = """(?:\botps?(?![a-z])|\bone[\s-]?time\s+(?:password|passcode|pin)\b|\bverification code\b)"""

    // The inside of a sentence, where the dots of "Card no./CVV" or "Rs.500" do not end it
    private const val GAP = """(?:[^.!?]|\.(?=[/,\w])|(?<=\bno)\.){0,80}?"""

    private val mention = Regex(CODE_NAME, RegexOption.IGNORE_CASE)

    // "Never share your OTP", "Do not disclose PIN/OTP", "The bank never asks for your OTP"
    private val advice = Regex(
        """\b(?:never|do not|don't|dont|not to)\b$GAP\b(?:share|disclose|reveal|tell|asks? for)\b$GAP$CODE_NAME""",
        RegexOption.IGNORE_CASE
    )

    private val givesCode = listOf(
        """(?:$CODE_NAME|\bcode\b)\s*(?:is\b)?\s*[:=-]?\s*\d{4,8}\b""",
        """\b\d{4,8}\s+is\s+(?:your|the|an?)\b""",
        """\buse\s+\d{4,8}\b"""
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    private val moneyMoved = Regex(
        """(?<!will be )(?<!to be )\b(?:debited|credited|spent|withdrawn|deducted|sent|paid|received|""" +
            """reversed|refunded|successful)\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * True for a message to drop because of a code. One that names a code is kept only when every
     * mention is advice about keeping it safe, no code is given and money has already moved.
     */
    fun carriesCode(body: String): Boolean {
        if (!mention.containsMatchIn(body)) return false
        if (mention.containsMatchIn(advice.replace(body, " "))) return true
        return givesCode.any { it.containsMatchIn(body) } || !moneyMoved.containsMatchIn(body)
    }
}
