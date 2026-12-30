package dev.lanthoor.spendly.ui.components

/**
 * Format a number string with Indian comma placement.
 *
 * Indian numbering system places commas:
 * - First comma after 3 digits from right
 * - Subsequent commas every 2 digits
 *
 * Examples:
 * - "123" → "123" (no comma)
 * - "1234" → "1,234"
 * - "12345" → "12,345"
 * - "123456" → "1,23,456"
 * - "1234567" → "12,34,567"
 * - "12345678" → "1,23,45,678"
 *
 * @param number Number string to format (should not contain decimal point)
 * @return Formatted string with Indian comma placement
 */
internal fun formatIndianNumber(number: String): String {
    if (number.isEmpty() || number.length <= 3) {
        return number
    }

    val result = StringBuilder()
    var remaining = number.length

    // Last 3 digits (rightmost group)
    val start = number.length - 3
    result.insert(0, number.substring(start))
    remaining -= 3

    // Groups of 2 digits from right to left
    var position = start
    while (remaining > 0) {
        result.insert(0, ',')
        val end = position
        position = maxOf(0, position - 2)
        result.insert(0, number.substring(position, end))
        remaining -= (end - position)
    }

    return result.toString()
}
