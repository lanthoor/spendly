package dev.lanthoor.spendly.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Shows an amount with Indian commas and the currency symbol in front, or the symbol and 0 when empty. */
class RupeeAmountTransformation(private val symbol: String) : VisualTransformation {
    private val commas = IndianNumberFormatTransformation()

    override fun filter(text: AnnotatedString): TransformedText {
        if (text.isEmpty()) {
            return TransformedText(AnnotatedString("${symbol}0"), EmptyAmountMapping(symbol.length))
        }
        val formatted = commas.filter(text)
        return TransformedText(
            text = AnnotatedString(symbol) + formatted.text,
            offsetMapping = PrefixMapping(symbol.length, formatted.offsetMapping)
        )
    }

    private class EmptyAmountMapping(private val prefix: Int) : OffsetMapping {
        override fun originalToTransformed(offset: Int) = prefix
        override fun transformedToOriginal(offset: Int) = 0
    }

    private class PrefixMapping(
        private val prefix: Int,
        private val inner: OffsetMapping
    ) : OffsetMapping {
        override fun originalToTransformed(offset: Int) = prefix + inner.originalToTransformed(offset)

        override fun transformedToOriginal(offset: Int) =
            inner.transformedToOriginal((offset - prefix).coerceAtLeast(0))
    }
}
