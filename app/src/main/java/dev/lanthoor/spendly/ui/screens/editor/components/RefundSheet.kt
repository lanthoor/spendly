package dev.lanthoor.spendly.ui.screens.editor.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.ui.components.CategoryTile
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlySheet

/** Picks the expense a refund pays back, or none. */
@Composable
fun RefundSheet(
    expenses: List<Expense>,
    categories: List<Category>,
    onPick: (Expense?) -> Unit,
    onDismiss: () -> Unit
) {
    val byId = remember(categories) { categories.associateBy { it.id } }
    SpendlySheet(
        title = stringResource(R.string.title_select_expense_for_refund),
        onDismiss = onDismiss,
        isScrollable = false,
        buttons = {
            SecondaryButton(
                stringResource(R.string.label_no_linked_expense),
                { onPick(null) },
                Modifier.weight(1f)
            )
        }
    ) {
        if (expenses.isEmpty()) {
            Text(
                text = stringResource(R.string.msg_no_expenses_available),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(expenses, key = { it.id }) { expense ->
                val category = byId[expense.categoryId]
                ListRow(
                    title = expense.description,
                    subtitle = stringResource(
                        R.string.two_details,
                        category?.name ?: stringResource(R.string.label_unknown_category),
                        formatDate(expense.date.toLocalDate())
                    ),
                    leading = { CategoryTile(category) },
                    onClick = { onPick(expense) },
                    trailing = {
                        Text(formatRupees(expense.amount), style = MaterialTheme.typography.titleSmall)
                    }
                )
            }
        }
    }
}
