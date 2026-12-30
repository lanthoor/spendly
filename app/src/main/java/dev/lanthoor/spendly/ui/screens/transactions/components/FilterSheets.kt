package dev.lanthoor.spendly.ui.screens.transactions.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.ChoiceChip
import dev.lanthoor.spendly.ui.components.DateRangeSheet
import dev.lanthoor.spendly.ui.components.FieldLabel
import dev.lanthoor.spendly.ui.components.FieldSurface
import dev.lanthoor.spendly.ui.components.IconMapper
import dev.lanthoor.spendly.ui.components.PickerField
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SegmentedControl
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.ui.screens.transactions.TransactionFilters
import dev.lanthoor.spendly.ui.screens.transactions.TransactionType

@Composable
fun TransactionType.label(): String = stringResource(
    when (this) {
        TransactionType.ALL -> R.string.label_all
        TransactionType.EXPENSE -> R.string.label_spent
        TransactionType.INCOME -> R.string.label_received
    }
)

/** Dates, type and categories together. Nothing changes in the list until the button is tapped. */
@Composable
fun FilterSheet(
    filters: TransactionFilters,
    categories: List<Category>,
    countMatching: (TransactionFilters) -> Int,
    onApply: (TransactionFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(filters) }
    var isRangeOpen by rememberSaveable { mutableStateOf(false) }
    val count = countMatching(draft)

    SpendlySheet(
        title = stringResource(R.string.screen_filter_transactions_title),
        onDismiss = onDismiss,
        buttons = {
            SecondaryButton(stringResource(R.string.button_clear_all), onClear, Modifier.weight(1f))
            PrimaryButton(
                text = pluralStringResource(R.plurals.show_transactions, count, count),
                onClick = { onApply(draft) },
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        val start = draft.startDate
        val end = draft.endDate
        PickerField(
            label = stringResource(R.string.label_dates),
            value = if (start != null && end != null) {
                stringResource(R.string.date_span, formatDate(start), formatDate(end))
            } else {
                stringResource(R.string.label_any_date)
            },
            onClick = { isRangeOpen = true },
            icon = SpendlyIcons.Calendar,
            surface = FieldSurface.SHEET,
            isPlaceholder = start == null
        )
        FieldLabel(stringResource(R.string.label_type))
        SegmentedControl(
            options = TransactionType.entries,
            selected = draft.type,
            onSelect = { draft = draft.copy(type = it) },
            label = { it.label() },
            surface = FieldSurface.SHEET
        )
        FieldLabel(stringResource(R.string.label_categories))
        CategoryChips(categories, draft.categories) { draft = draft.copy(categories = it) }
    }

    if (isRangeOpen) {
        DateRangeSheet(
            start = draft.startDate,
            end = draft.endDate,
            onApply = { first, last ->
                draft = draft.copy(startDate = first, endDate = last)
                isRangeOpen = false
            },
            onClear = {
                draft = draft.copy(startDate = null, endDate = null)
                isRangeOpen = false
            },
            onDismiss = { isRangeOpen = false }
        )
    }
}

/** The shortcut behind the Category chip. */
@Composable
fun CategoryFilterSheet(
    selected: Set<Long>,
    categories: List<Category>,
    onApply: (Set<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(selected) }
    SpendlySheet(
        title = stringResource(R.string.label_categories),
        onDismiss = onDismiss,
        buttons = {
            SecondaryButton(
                stringResource(R.string.button_clear),
                { onApply(emptySet()) },
                Modifier.weight(1f)
            )
            PrimaryButton(stringResource(R.string.button_apply), { onApply(draft) }, Modifier.weight(1f))
        }
    ) {
        CategoryChips(categories, draft) { draft = it }
    }
}

@Composable
private fun CategoryChips(categories: List<Category>, selected: Set<Long>, onChange: (Set<Long>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEach { category ->
            val isSelected = category.id in selected
            ChoiceChip(
                text = category.name,
                icon = IconMapper.getIcon(category.icon),
                isSelected = isSelected,
                visibleHeight = 40.dp,
                onClick = {
                    onChange(if (isSelected) selected - category.id else selected + category.id)
                }
            )
        }
    }
}
