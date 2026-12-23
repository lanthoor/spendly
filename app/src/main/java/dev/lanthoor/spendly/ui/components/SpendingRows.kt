package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.usecase.spending.CategoryChange
import dev.lanthoor.spendly.ui.theme.spendlyColors

private const val AMBER_FROM = 75f
private const val ORANGE_FROM = 90f
private const val FULL = 100f

/** Green while there is plenty left, then amber, orange and, once it is overspent, red. */
@Composable
fun budgetColor(percentUsed: Float): Color {
    val colors = MaterialTheme.spendlyColors
    return when {
        percentUsed > FULL -> MaterialTheme.colorScheme.error
        percentUsed >= ORANGE_FROM -> colors.over
        percentUsed >= AMBER_FROM -> colors.warning
        else -> colors.positive
    }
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = leftOrOver(left),
                    style = MaterialTheme.typography.titleSmall,
                    color = color,
                    maxLines = 1
                )
            }
            MeterBar(percentUsed / FULL, color)
        }
    }
}

private const val LARGEST_ONE_LINE_SCALE = 1.3f

/** A category with what was spent and how that differs from the period before. */
@Composable
fun CategoryChangeRow(
    change: CategoryChange,
    largestAmount: Long,
    sameText: String,
    modifier: Modifier = Modifier,
    barHeight: Dp = 8.dp,
    showsChange: Boolean = true
) {
    val colors = MaterialTheme.spendlyColors
    val scheme = MaterialTheme.colorScheme
    val difference = change.difference
    val changeText = @Composable {
        Text(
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
            },
            maxLines = 1
        )
    }
    // With large text the change gets a line of its own, so the name still fits
    val isRoomy = LocalDensity.current.fontScale <= LARGEST_ONE_LINE_SCALE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryTile(change.category, size = 36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = change.category.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (showsChange && isRoomy) changeText()
                Text(
                    text = formatRupees(change.amount),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1
                )
            }
            if (showsChange && !isRoomy) changeText()
            MeterBar(
                fraction = if (largestAmount > 0) change.amount.toFloat() / largestAmount else 0f,
                color = categoryColor(change.category),
                height = barHeight
            )
        }
    }
}

private const val PAISE_PER_RUPEE = 100L

/** A daily amount is only a guide, so it reads better without paise. */
fun wholeRupees(paise: Long): Long =
    if (paise < PAISE_PER_RUPEE) paise else paise / PAISE_PER_RUPEE * PAISE_PER_RUPEE
