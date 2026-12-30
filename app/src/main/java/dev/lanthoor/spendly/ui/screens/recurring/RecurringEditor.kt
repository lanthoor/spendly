package dev.lanthoor.spendly.ui.screens.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.RecurringFrequency
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatDayMonth
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import dev.lanthoor.spendly.ui.components.AccountSheet
import dev.lanthoor.spendly.ui.components.AmountField
import dev.lanthoor.spendly.ui.components.CategorySheet
import dev.lanthoor.spendly.ui.components.CategoryTile
import dev.lanthoor.spendly.ui.components.DatePickerField
import dev.lanthoor.spendly.ui.components.DeleteDialog
import dev.lanthoor.spendly.ui.components.FieldLabel
import dev.lanthoor.spendly.ui.components.FieldSurface
import dev.lanthoor.spendly.ui.components.InputField
import dev.lanthoor.spendly.ui.components.PickerField
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SegmentedControl
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.ui.components.icon
import dev.lanthoor.spendly.ui.components.label
import dev.lanthoor.spendly.ui.components.rememberDiscardGuard
import java.time.LocalDate

private enum class RecurringPicker { CATEGORY, ACCOUNT, DELETE }

/** The sheet that adds or changes a recurring transaction, with the choices it opens. */
@Composable
internal fun RecurringEditor(viewModel: RecurringTransactionViewModel, state: RecurringListState.Success) {
    val open by viewModel.form.collectAsStateWithLifecycle()
    val form = open ?: return
    val isNew = form.original == null
    var picker by rememberSaveable { mutableStateOf<RecurringPicker?>(null) }

    val guard = rememberDiscardGuard(form.isChanged(AppClock.today()), viewModel::close)

    SpendlySheet(
        title = stringResource(if (isNew) R.string.title_add_recurring else R.string.title_edit_recurring),
        onDismiss = viewModel::close,
        guard = guard,
        headerAction = {
            if (!isNew) {
                SpendlyIconButton(
                    icon = SpendlyIcons.Delete,
                    contentDescription = stringResource(R.string.cd_delete_recurring),
                    onClick = { picker = RecurringPicker.DELETE },
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        buttons = {
            SecondaryButton(stringResource(R.string.button_cancel), guard::leave, Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(if (isNew) R.string.button_add else R.string.button_save),
                onClick = viewModel::save,
                enabled = form.canSave,
                missing = stringResource(R.string.button_enter_amount),
                isBusy = form.isBusy,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        RecurringFields(form, state, viewModel::update) { picker = it }
    }

    when (picker) {
        RecurringPicker.CATEGORY -> CategorySheet(
            categories = Category.allFor(form.type, state.categories),
            selectedId = form.categoryId,
            onPick = { picked ->
                viewModel.update { it.copy(categoryId = picked.id) }
                picker = null
            },
            onDismiss = { picker = null }
        )

        RecurringPicker.ACCOUNT -> AccountSheet(
            accounts = state.accounts,
            selectedId = form.accountId,
            onPick = { picked ->
                viewModel.update { it.copy(accountId = picked.id) }
                picker = null
            },
            onDismiss = { picker = null }
        )

        RecurringPicker.DELETE -> form.original?.let { recurring ->
            DeleteRecurringDialog(
                recurring = recurring,
                onConfirm = {
                    picker = null
                    viewModel.delete()
                },
                onDismiss = { picker = null }
            )
        }

        null -> Unit
    }
}

@Composable
private fun RecurringFields(
    form: RecurringForm,
    state: RecurringListState.Success,
    onEdit: ((RecurringForm) -> RecurringForm) -> Unit,
    onOpen: (RecurringPicker) -> Unit
) {
    val category = state.categories.find { it.id == form.categoryId }
    val account = state.accounts.find { it.id == form.accountId }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SegmentedControl(
            options = listOf(TransactionType.EXPENSE, TransactionType.INCOME),
            selected = form.type,
            onSelect = { type -> onEdit { it.withType(type) } },
            label = { it.label() },
            surface = FieldSurface.SHEET
        )
        AmountField(
            label = stringResource(R.string.label_amount),
            value = form.amount,
            onValueChange = { text -> onEdit { it.copy(amount = text) } },
            surface = FieldSurface.SHEET
        )
        PickerField(
            label = stringResource(R.string.label_category),
            value = category?.name ?: stringResource(R.string.label_unknown_category),
            onClick = { onOpen(RecurringPicker.CATEGORY) },
            surface = FieldSurface.SHEET,
            leading = { CategoryTile(category, size = 36.dp) }
        )
        PickerField(
            label = stringResource(R.string.label_account),
            value = account?.name.orEmpty(),
            onClick = { onOpen(RecurringPicker.ACCOUNT) },
            surface = FieldSurface.SHEET,
            icon = account?.type?.icon() ?: SpendlyIcons.Bank
        )
        InputField(
            label = stringResource(R.string.label_note),
            value = form.note,
            onValueChange = { note -> onEdit { it.copy(note = note.take(MAX_NOTE_LENGTH)) } },
            surface = FieldSurface.SHEET,
            placeholder = stringResource(R.string.hint_recurring_note)
        )
        FieldLabel(stringResource(R.string.label_repeats))
        SegmentedControl(
            options = RecurringFrequency.entries,
            selected = form.frequency,
            onSelect = { frequency -> onEdit { it.copy(frequency = frequency) } },
            label = { it.label() },
            surface = FieldSurface.SHEET
        )
        DatePickerField(
            timestamp = form.nextDate(AppClock.today()),
            onChange = { date -> onEdit { it.copy(pickedDate = date) } },
            label = stringResource(R.string.label_next_on),
            surface = FieldSurface.SHEET
        )
    }
}

@Composable
private fun DeleteRecurringDialog(recurring: RecurringTransaction, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    DeleteDialog(
        title = stringResource(R.string.title_delete_named, recurring.description),
        message = stringResource(R.string.msg_delete_recurring, formatDayMonth(recurring.nextDate.toLocalDate())),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
