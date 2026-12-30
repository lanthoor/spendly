package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.theme.spendlyColors

/** One expense or income in a list. */
@Composable
fun TransactionRow(
    title: String,
    subtitle: String,
    amount: Long,
    isIncome: Boolean,
    category: Category?,
    modifier: Modifier = Modifier,
    isFromSms: Boolean = false,
    horizontalPadding: Dp = 0.dp,
    onClick: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryTile(category)
        WordsAndAmount(Modifier.weight(1f)) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        // With large text the whole name shows, however many lines it takes
                        maxLines = if (LocalDensity.current.fontScale > 1f) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isFromSms) {
                        Icon(
                            imageVector = SpendlyIcons.Sms,
                            contentDescription = stringResource(R.string.cd_from_sms),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            FittedText(
                text = if (isIncome) {
                    stringResource(R.string.amount_received, formatRupees(amount))
                } else {
                    formatRupees(amount)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (isIncome) MaterialTheme.spendlyColors.positive else scheme.onSurface
            )
        }
    }
}

/** Puts the amount beside the words, or on a line of its own where a long one would push them out. */
@Composable
internal fun WordsAndAmount(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { (words, amount), constraints ->
        val sum = amount.measure(Constraints(maxWidth = constraints.maxWidth))
        val block = wordsAndAmount(words, sum, constraints.maxWidth)
        layout(constraints.maxWidth, block.height) { block.place(this, 0, 0) }
    }
}

/** Words and their amount once measured: how tall they are together, and where they go from [place]. */
internal class MeasuredWordsAndAmount(val height: Int, val place: Placeable.PlacementScope.(x: Int, y: Int) -> Unit)

/** The words keep room for their longest one, [longestWord] wide, if the amount is to sit beside them. */
internal fun MeasureScope.wordsAndAmount(
    words: Measurable,
    sum: Placeable,
    width: Int,
    longestWord: Int = 0
): MeasuredWordsAndAmount {
    val gap = 12.dp.roundToPx()
    val isBeside = fitsBeside(sum.width, width, gap, longestWord)
    val text = words.measure(Constraints(maxWidth = if (isBeside) width - sum.width - gap else width))
    val height = if (isBeside) maxOf(text.height, sum.height) else text.height + sum.height
    val textTop = if (isBeside) (height - text.height) / 2 else 0
    val sumTop = if (isBeside) (height - sum.height) / 2 else text.height
    return MeasuredWordsAndAmount(height) { x, y ->
        text.placeRelative(x, y + textTop)
        sum.placeRelative(x + width - sum.width, y + sumTop)
    }
}
