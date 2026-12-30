package dev.lanthoor.spendly.ui.screens.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.AmountField
import dev.lanthoor.spendly.ui.components.CategoryTile
import dev.lanthoor.spendly.ui.components.DeleteDialog
import dev.lanthoor.spendly.ui.components.FieldSurface
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.OptionRow
import dev.lanthoor.spendly.ui.components.PickerField
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.ui.components.rememberDiscardGuard

/** The sheet that adds or changes a budget, with the choices it opens. */
@Composable
internal fun BudgetEditor(viewModel: BudgetViewModel, state: BudgetListState.Success) {
    val open by viewModel.form.collectAsStateWithLifecycle()
    val form = open ?: return
    val isNew = form.original == null
    val category = state.categories.find { it.id == form.categoryId }
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }

    val guard = rememberDiscardGuard(form.isChanged, viewModel::close)

    SpendlySheet(
        title = stringResource(if (isNew) R.string.title_add_budget else R.string.title_edit_budget),
        onDismiss = viewModel::close,
        guard = guard,
        headerAction = {
            if (!isNew) {
                SpendlyIconButton(
                    icon = SpendlyIcons.Delete,
                    contentDescription = stringResource(R.string.cd_delete_budget),
                    onClick = { isDeleting = true },
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        buttons = {
            SecondaryButton(stringResource(R.string.button_cancel), guard::leave, Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(if (isNew) R.string.title_add_budget else R.string.button_save),
                onClick = viewModel::save,
                enabled = form.canSave,
                missing = stringResource(R.string.button_enter_amount),
                isBusy = form.isBusy,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AmountField(
                label = stringResource(R.string.label_monthly_limit),
                value = form.amount,
                onValueChange = { text -> viewModel.update { it.copy(amount = text) } },
                surface = FieldSurface.SHEET
            )
            PickerField(
                label = stringResource(R.string.title_budget_for),
                value = if (form.categoryId == null) {
                    stringResource(R.string.label_all_spending)
                } else {
                    category?.name ?: stringResource(R.string.label_unknown_category)
                },
                onClick = { isChoosing = true },
                surface = FieldSurface.SHEET,
                leading = { CoverageTile(form.categoryId == null, category) }
            )
        }
    }

    if (isChoosing) {
        CoverageSheet(
            choices = budgetChoices(state.categories, state.budgets, form.original),
            selectedId = form.categoryId,
            onPick = { picked ->
                viewModel.update { it.copy(categoryId = picked?.id) }
                isChoosing = false
            },
            onDismiss = { isChoosing = false }
        )
    }
    if (isDeleting) {
        DeleteDialog(
            title = if (form.original?.categoryId == null) {
                stringResource(R.string.title_delete_overall_budget)
            } else {
                stringResource(R.string.title_delete_category_budget, savedName(form, state.categories))
            },
            message = if (form.original?.categoryId == null) {
                stringResource(R.string.msg_delete_overall_budget)
            } else {
                stringResource(R.string.msg_delete_category_budget, savedName(form, state.categories))
            },
            onConfirm = {
                isDeleting = false
                viewModel.delete()
            },
            onDismiss = { isDeleting = false }
        )
    }
}

/** The category the budget has now, which may differ from one just picked but not saved. */
@Composable
private fun savedName(form: BudgetForm, categories: List<Category>): String =
    categories.find { it.id == form.original?.categoryId }?.name ?: stringResource(R.string.label_unknown_category)

@Composable
private fun CoverageTile(isEverything: Boolean, category: Category?) {
    if (isEverything) IconTile(SpendlyIcons.Wallet, size = 36.dp) else CategoryTile(category, size = 36.dp)
}

@Composable
private fun CoverageSheet(
    choices: List<Category?>,
    selectedId: Long?,
    onPick: (Category?) -> Unit,
    onDismiss: () -> Unit
) {
    SpendlySheet(title = stringResource(R.string.title_budget_for), onDismiss = onDismiss) {
        choices.forEach { category ->
            OptionRow(
                title = category?.name ?: stringResource(R.string.label_all_spending),
                subtitle = if (category == null) stringResource(R.string.label_every_category) else null,
                isSelected = category?.id == selectedId,
                onClick = { onPick(category) },
                leading = { CoverageTile(category == null, category) }
            )
        }
    }
}
