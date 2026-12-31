package dev.lanthoor.spendly.core.ui.format

import dev.lanthoor.spendly.core.money.CurrencyUtils
import kotlin.math.abs

private const val PAISE_PER_RUPEE = 100L
private const val NO_PAISE = ".00"
private val amountInProgress = Regex("^\\d{0,9}(\\.\\d{0,2})?$")
private const val MINUS = "\u2212"

/** "₹1,340" or "₹1,340.50": paise appear only when there are any. */
fun formatRupees(paise: Long): String {
    val text = CurrencyUtils.formatPaise(abs(paise)).removeSuffix(NO_PAISE)
    return if (paise < 0) MINUS + text else text
}

/** A daily amount is only a guide, so it reads better without paise. */
fun wholeRupees(paise: Long): Long =
    if (paise < PAISE_PER_RUPEE) paise else paise / PAISE_PER_RUPEE * PAISE_PER_RUPEE

/** The amount as typed into a form: digits only, without commas or needless zeros. */
fun amountInputText(paise: Long): String {
    val rupees = paise / PAISE_PER_RUPEE
    val rest = paise % PAISE_PER_RUPEE
    return if (rest == 0L) rupees.toString() else "%d.%02d".format(rupees, rest)
}

/** True while [text] can still become an amount: up to nine digits, then up to two after the point. */
fun isAmountInput(text: String): Boolean = amountInProgress.matches(text)

/** True when two typed amounts say the same: "250" and "250.00" do. */
fun isSameAmount(first: String, second: String): Boolean =
    first == second || parseAmountInput(first)?.let { it == parseAmountInput(second) } == true

/** Reads a typed amount, or null when it isn't one or isn't more than zero. */
fun parseAmountInput(text: String): Long? = try {
    CurrencyUtils.parseRupeesToPaise(if (text.startsWith(".")) "0$text" else text).takeIf { it > 0 }
} catch (_: NumberFormatException) {
    null
}
