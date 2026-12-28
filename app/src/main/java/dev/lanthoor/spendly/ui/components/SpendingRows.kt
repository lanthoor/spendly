package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.usecase.spending.CategoryChange
import dev.lanthoor.spendly.ui.theme.spendlyColors

private const val FULL = 100f

/** Green while there is plenty left, then amber, orange and, once it is overspent, red. */
@Composable
fun budgetColor(percentUsed: Float): Color {
    val colors = MaterialTheme.spendlyColors
    return when (budgetLevel(percentUsed)) {
        BudgetLevel.OVERSPENT -> MaterialTheme.colorScheme.error
        BudgetLevel.NEARLY_USED -> colors.over
        BudgetLevel.GETTING_LOW -> colors.warning
        BudgetLevel.PLENTY -> colors.positive
    }
}

/** [budgetColor] on the hero card, which is dark in both themes. */
@Composable
fun heroBudgetColor(percentUsed: Float): Color {
    val colors = MaterialTheme.spendlyColors
    return when (budgetLevel(percentUsed)) {
        BudgetLevel.OVERSPENT -> colors.heroError
        BudgetLevel.NEARLY_USED -> colors.heroOver
        BudgetLevel.GETTING_LOW -> colors.heroWarning
        BudgetLevel.PLENTY -> colors.heroPositive
    }
}

/** What the colour of a budget says, in words. An overspent one already says so with its amount. */
@Composable
fun budgetWarning(percentUsed: Float): String? = when (budgetLevel(percentUsed)) {
    BudgetLevel.GETTING_LOW -> stringResource(R.string.budget_getting_low)
    BudgetLevel.NEARLY_USED -> stringResource(R.string.budget_nearly_used)
    BudgetLevel.PLENTY, BudgetLevel.OVERSPENT -> null
}

/** "₹140 left" or "₹360 over". */
@Composable
fun leftOrOver(left: Long): String = if (left >= 0) {
    stringResource(R.string.budget_left, formatRupees(left))
} else {
    stringResource(R.string.budget_over, formatRupees(-left))
}

/** A category budget with what's left of it, as shown on the dashboard. */
@Composable
fun BudgetMeterRow(name: String, category: Category?, left: Long, percentUsed: Float, modifier: Modifier = Modifier) {
    val color = budgetColor(percentUsed)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryTile(category, size = 36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // The amount drops to its own line where it doesn't fit beside the name
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp)
                )
                FittedText(text = leftOrOver(left), style = MaterialTheme.typography.titleSmall, color = color)
            }
            MeterBar(percentUsed / FULL, color)
            budgetWarning(percentUsed)?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = color) }
        }
    }
}

/** A category with what was spent and how that differs from the period before. */
@Composable
fun CategoryChangeRow(
    change: CategoryChange,
    largestAmount: Long,
    sameText: String,
    modifier: Modifier = Modifier,
    barHeight: Dp = 8.dp,
    showsChange: Boolean = true,
    /** A line under the bar, such as the share of all spending. */
    note: String? = null
) {
    val colors = MaterialTheme.spendlyColors
    val scheme = MaterialTheme.colorScheme
    val difference = change.difference
    val changeText = @Composable {
        FittedText(
            text = when {
                difference == 0L -> sameText
                difference > 0 -> stringResource(R.string.spent_more, formatRupees(difference))
                else -> stringResource(R.string.spent_less, formatRupees(-difference))
            },
            style = MaterialTheme.typography.bodySmall,
            color = when {
                difference == 0L -> scheme.onSurfaceVariant
                difference > 0 -> colors.over
                else -> colors.positive
            }
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryTile(change.category, size = 36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CategoryHeading(Modifier.fillMaxWidth()) {
                Text(
                    text = change.category.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    ),
                    color = scheme.onSurface
                )
                FittedText(
                    text = formatRupees(change.amount),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface
                )
                if (showsChange) changeText()
            }
            MeterBar(
                fraction = if (largestAmount > 0) change.amount.toFloat() / largestAmount else 0f,
                color = categoryColor(change.category),
                height = barHeight
            )
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * The name, the amount and, third, what changed: on one line where all fit. If they don't, the name
 * is kept whole and the change goes below, as does the amount where it would push the name out.
 */
@Composable
private fun CategoryHeading(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints -> categoryHeading(measurables, constraints.maxWidth) }
}

private fun MeasureScope.categoryHeading(measurables: List<Measurable>, width: Int): MeasureResult {
    val (name, amount) = measurables
    val gap = 10.dp.roundToPx()
    val loose = Constraints(maxWidth = width)
    val sum = amount.measure(loose)
    val change = measurables.getOrNull(2)?.measure(loose)
    val nameWidth = name.maxIntrinsicWidth(Constraints.Infinity)
    if (change != null && nameWidth + change.width + sum.width + 2 * gap <= width) {
        val text = name.measure(loose)
        val height = maxOf(text.height, change.height, sum.height)
        return layout(width, height) {
            text.placeRelative(0, (height - text.height) / 2)
            change.placeRelative(width - sum.width - gap - change.width, (height - change.height) / 2)
            sum.placeRelative(width - sum.width, (height - sum.height) / 2)
        }
    }
    val block = wordsAndAmount(name, sum, width, name.minIntrinsicWidth(Constraints.Infinity))
    val changeTop = block.height + 6.dp.roundToPx()
    return layout(width, change?.let { changeTop + it.height } ?: block.height) {
        block.place(this, 0, 0)
        change?.placeRelative(0, changeTop)
    }
}
