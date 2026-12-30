package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert

/**
 * Shows an amount with Indian commas and the currency symbol in front, or the symbol and 0 when
 * empty. Only what is shown changes: the text of the field stays digits and a decimal point.
 *
 * Indian grouping puts a comma before the last three digits of the whole part, and then before
 * every two: "1,23,45,678.90".
 */
class RupeeOutputTransformation(private val symbol: String) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (length == 0) {
            insert(0, "${symbol}0")
            return
        }
        val point = asCharSequence().indexOf('.')
        var comma = (if (point < 0) length else point) - 3
        // From the right, so that the places still to come don't move
        while (comma > 0) {
            insert(comma, ",")
            comma -= 2
        }
        insert(0, symbol)
    }
}
