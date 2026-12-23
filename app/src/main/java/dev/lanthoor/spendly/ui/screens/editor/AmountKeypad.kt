package dev.lanthoor.spendly.ui.screens.editor

import dev.lanthoor.spendly.ui.components.formatIndianNumber

internal const val KEY_POINT = '.'
internal const val KEY_DELETE = '<'
internal const val KEYPAD = "123456789.0<"
private const val MAX_RUPEE_DIGITS = 9
private const val PAISE_DIGITS = 2

/** The typed amount after pressing [key]. Presses that would make it invalid change nothing. */
fun pressKey(amount: String, key: Char): String {
    val point = amount.indexOf(KEY_POINT)
    return when {
        key == KEY_DELETE -> amount.dropLast(1)
        key == KEY_POINT -> if (point >= 0) amount else amount.ifEmpty { "0" } + KEY_POINT
        point >= 0 -> if (amount.length - point > PAISE_DIGITS) amount else amount + key
        amount == "0" -> key.toString()
        amount.length >= MAX_RUPEE_DIGITS -> amount
        else -> amount + key
    }
}

/** "₹1,23,456.5" while it is still being typed. */
fun typedAmount(amount: String): String {
    val rupees = amount.substringBefore(KEY_POINT).ifEmpty { "0" }
    val rest = if (KEY_POINT in amount) KEY_POINT + amount.substringAfter(KEY_POINT) else ""
    return "₹" + formatIndianNumber(rupees) + rest
}
