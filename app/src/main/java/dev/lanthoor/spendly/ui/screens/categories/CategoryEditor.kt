package dev.lanthoor.spendly.ui.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.ColorChoices
import dev.lanthoor.spendly.ui.components.DeleteDialog
import dev.lanthoor.spendly.ui.components.FieldLabel
import dev.lanthoor.spendly.ui.components.FieldSurface
import dev.lanthoor.spendly.ui.components.IconMapper
import dev.lanthoor.spendly.ui.components.InputField
import dev.lanthoor.spendly.ui.components.OptionRow
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.ui.components.rememberDiscardGuard

/** The sheet that adds or changes a category, with the question it asks before deleting one. */
@Composable
internal fun CategoryEditor(viewModel: CategoryViewModel, own: List<CategorySummary>) {
    val open by viewModel.form.collectAsStateWithLifecycle()
    val form = open ?: return
    var isDeleting by rememberSaveable { mutableStateOf(false) }

    val guard = rememberDiscardGuard(form.isChanged, viewModel::close)

    SpendlySheet(
        title = stringResource(if (form.original == null) R.string.title_add_category else R.string.title_edit_category),
        onDismiss = viewModel::close,
        guard = guard,
        headerAction = {
            if (form.original != null) {
                SpendlyIconButton(
                    icon = SpendlyIcons.Delete,
                    contentDescription = stringResource(R.string.cd_delete_category),
                    onClick = { isDeleting = true },
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        buttons = {
            SecondaryButton(stringResource(R.string.button_cancel), guard::leave, Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(if (form.original == null) R.string.title_add_category else R.string.button_save),
                onClick = viewModel::save,
                enabled = form.canSave,
                missing = stringResource(
                    if (form.isNameTaken) R.string.button_change_name else R.string.button_enter_name
                ),
                isBusy = form.isBusy,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        CategoryFields(form, viewModel::update)
    }

    val summary = own.find { it.category.id == form.original?.id }
    if (isDeleting && summary != null) {
        DeleteCategoryDialog(
            summary = summary,
            onConfirm = { combineBudgets ->
                isDeleting = false
                viewModel.delete(combineBudgets)
            },
            onDismiss = { isDeleting = false }
        )
    }
}

@Composable
private fun CategoryFields(form: CategoryForm, onEdit: ((CategoryForm) -> CategoryForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InputField(
            label = stringResource(R.string.label_name),
            value = form.name,
            onValueChange = { name ->
                onEdit { it.copy(name = name.take(MAX_CATEGORY_NAME_LENGTH), isNameTaken = false) }
            },
            surface = FieldSurface.SHEET,
            placeholder = stringResource(R.string.hint_category_name),
            errorText = if (form.isNameTaken) stringResource(R.string.error_category_name_taken) else null
        )
        FieldLabel(stringResource(R.string.label_icon))
        IconChoices(form.icon, onPick = { icon -> onEdit { it.copy(icon = icon) } })
        FieldLabel(stringResource(R.string.label_colour))
        ColorChoices(
            colors = CATEGORY_COLORS,
            names = stringArrayResource(R.array.account_colour_names),
            selected = form.color,
            onPick = { color -> onEdit { it.copy(color = color) } }
        )
    }
}

@Composable
private fun IconChoices(selected: String, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CATEGORY_ICONS.forEach { choice ->
            val isSelected = choice.key == selected
            val name = stringResource(choice.label)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(shape)
                    .selectable(isSelected, role = Role.RadioButton) { onPick(choice.key) }
                    .semantics { contentDescription = name }
                    .background(if (isSelected) scheme.primaryContainer else Color.Transparent)
                    .border(2.dp, if (isSelected) scheme.primary else Color.Transparent, shape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = IconMapper.getIcon(choice.key),
                    contentDescription = null,
                    tint = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun DeleteCategoryDialog(
    summary: CategorySummary,
    onConfirm: (combineBudgets: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var combine by rememberSaveable { mutableStateOf(true) }
    DeleteDialog(
        title = stringResource(R.string.title_delete_named, summary.category.name),
        message = deleteMessage(summary),
        onConfirm = { onConfirm(combine) },
        onDismiss = onDismiss
    ) {
        if (summary.budgetCount > 0) {
            Column(
                Modifier
                    .padding(top = 14.dp)
                    .selectableGroup()
            ) {
                FieldLabel(
                    pluralStringResource(R.plurals.category_budget_months, summary.budgetCount, summary.budgetCount)
                )
                OptionRow(
                    title = stringResource(R.string.option_combine_budget),
                    subtitle = stringResource(R.string.option_combine_budget_detail),
                    isSelected = combine,
                    onClick = { combine = true }
                )
                OptionRow(
                    title = stringResource(R.string.option_delete_budget),
                    isSelected = !combine,
                    onClick = { combine = false }
                )
            }
        }
    }
}

/** What happens to what the category holds. */
@Composable
private fun deleteMessage(summary: CategorySummary): String {
    val sentences = mutableListOf<String>()
    val count = summary.transactionCount
    if (count > 0) sentences += pluralStringResource(R.plurals.msg_category_transactions_move, count, count)
    val recurring = summary.recurringCount
    if (recurring > 0) sentences += pluralStringResource(R.plurals.msg_category_recurring_move, recurring, recurring)
    if (sentences.isEmpty()) {
        sentences += stringResource(
            if (summary.budgetCount == 0) R.string.msg_account_no_transactions else R.string.msg_category_only_budget
        )
    }
    return sentences.joinToString(" ")
}
