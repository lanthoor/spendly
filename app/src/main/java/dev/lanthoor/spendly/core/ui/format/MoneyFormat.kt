package dev.lanthoor.spendly.core.ui.format

import dev.lanthoor.spendly.utils.CurrencyUtils
import kotlin.math.abs

private const val PAISE_PER_RUPEE = 100L
private const val NO_PAISE = ".00"
private const val MINUS = "\u2212"

/** "₹1,340" or "₹1,340.50": paise appear only when there are any. */
fun formatRupees(paise: Long): String {
    val text = CurrencyUtils.formatPaise(abs(paise)).removeSuffix(NO_PAISE)
    return if (paise < 0) MINUS + text else text
}

/** The amount as typed into a form: digits only, without commas or needless zeros. */
fun amountInputText(paise: Long): String {
    val rupees = paise / PAISE_PER_RUPEE
    val rest = paise % PAISE_PER_RUPEE
    return if (rest == 0L) rupees.toString() else "%d.%02d".format(rupees, rest)
}

/** Reads a typed amount, or null when it isn't one or isn't more than zero. */
fun parseAmountInput(text: String): Long? = try {
    CurrencyUtils.parseRupeesToPaise(if (text.startsWith(".")) "0$text" else text).takeIf { it > 0 }
} catch (_: NumberFormatException) {
    null
}
