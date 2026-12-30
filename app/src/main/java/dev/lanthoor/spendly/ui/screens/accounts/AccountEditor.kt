package dev.lanthoor.spendly.ui.screens.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.ui.components.AccountSheet
import dev.lanthoor.spendly.ui.components.DeleteDialog
import dev.lanthoor.spendly.ui.components.FieldLabel
import dev.lanthoor.spendly.ui.components.FieldSurface
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.InputField
import dev.lanthoor.spendly.ui.components.OptionRow
import dev.lanthoor.spendly.ui.components.PickerField
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.ui.components.icon
import dev.lanthoor.spendly.ui.components.label
import dev.lanthoor.spendly.ui.components.rememberDiscardGuard

/** The sheet that adds or changes an account, with the choices it opens. */
@Composable
internal fun AccountEditor(viewModel: AccountViewModel, accounts: List<AccountSummary>) {
    val open by viewModel.form.collectAsStateWithLifecycle()
    val form = open ?: return
    var isChoosingType by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }

    val guard = rememberDiscardGuard(form.isChanged, viewModel::close)

    SpendlySheet(
        title = stringResource(if (form.original == null) R.string.title_add_account else R.string.title_edit_account),
        onDismiss = viewModel::close,
        guard = guard,
        headerAction = {
            if (form.canDelete) {
                SpendlyIconButton(
                    icon = SpendlyIcons.Delete,
                    contentDescription = stringResource(R.string.cd_delete_account),
                    onClick = { isDeleting = true },
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        buttons = {
            SecondaryButton(stringResource(R.string.button_cancel), guard::leave, Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(if (form.original == null) R.string.title_add_account else R.string.button_save),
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
        AccountFields(form, viewModel::update, onChooseType = { isChoosingType = true })
    }

    if (isChoosingType) {
        AccountTypeSheet(
            selected = form.type,
            onPick = { type ->
                viewModel.update { it.copy(type = type) }
                isChoosingType = false
            },
            onDismiss = { isChoosingType = false }
        )
    }
    val summary = accounts.find { it.account.id == form.original?.id }
    if (isDeleting && summary != null) {
        DeleteAccountDialog(
            summary = summary,
            others = accounts.map { it.account }.filter { it.id != summary.account.id },
            onConfirm = { replacement ->
                isDeleting = false
                viewModel.delete(replacement)
            },
            onDismiss = { isDeleting = false }
        )
    }
}

@Composable
private fun AccountFields(
    form: AccountForm,
    onEdit: ((AccountForm) -> AccountForm) -> Unit,
    onChooseType: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InputField(
            label = stringResource(R.string.label_name),
            value = form.name,
            onValueChange = { name -> onEdit { it.copy(name = name.take(MAX_NAME_LENGTH), isNameTaken = false) } },
            surface = FieldSurface.SHEET,
            placeholder = stringResource(R.string.hint_account_name),
            errorText = if (form.isNameTaken) stringResource(R.string.error_account_name_taken) else null
        )
        PickerField(
            label = stringResource(R.string.label_type),
            value = form.type.label(),
            onClick = onChooseType,
            surface = FieldSurface.SHEET,
            icon = form.type.icon()
        )
        FieldLabel(stringResource(R.string.label_colour))
        ColorChoices(form.color, onPick = { color -> onEdit { it.copy(color = color) } })
    }
}

@Composable
private fun ColorChoices(selected: Int, onPick: (Int) -> Unit) {
    val names = stringArrayResource(R.array.account_colour_names)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ACCOUNT_COLORS.forEachIndexed { index, color ->
            val isSelected = color == selected
            val ring = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .selectable(isSelected, role = Role.RadioButton) { onPick(color) }
                    .semantics { contentDescription = names[index] }
                    .border(3.dp, ring, CircleShape)
                    .padding(7.dp)
                    .background(Color(color), CircleShape)
            )
        }
    }
}

@Composable
private fun AccountTypeSheet(selected: AccountType, onPick: (AccountType) -> Unit, onDismiss: () -> Unit) {
    SpendlySheet(title = stringResource(R.string.title_account_type), onDismiss = onDismiss) {
        AccountType.entries.forEach { type ->
            OptionRow(
                title = type.label(),
                isSelected = type == selected,
                onClick = { onPick(type) },
                leading = { IconTile(type.icon(), size = 36.dp) }
            )
        }
    }
}

@Composable
private fun DeleteAccountDialog(
    summary: AccountSummary,
    others: List<Account>,
    onConfirm: (replacementId: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var replacement by remember {
        mutableStateOf(others.find { it.id == Account.DEFAULT_ACCOUNT_ID } ?: others.firstOrNull())
    }
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    DeleteDialog(
        title = stringResource(R.string.title_delete_named, summary.account.name),
        message = deleteMessage(summary),
        isConfirmEnabled = replacement != null,
        onConfirm = { replacement?.let { onConfirm(it.id) } },
        onDismiss = onDismiss
    ) {
        if (summary.isUsed) {
            PickerField(
                label = stringResource(R.string.label_move_transactions_to),
                value = replacement?.name.orEmpty(),
                onClick = { isChoosing = true },
                surface = FieldSurface.SHEET,
                icon = replacement?.type?.icon(),
                modifier = Modifier.padding(top = 14.dp)
            )
        }
    }
    if (isChoosing) {
        AccountSheet(
            accounts = others,
            selectedId = replacement?.id,
            onPick = {
                replacement = it
                isChoosing = false
            },
            onDismiss = { isChoosing = false }
        )
    }
}

/** What the account holds, all of which moves to another account. */
@Composable
private fun deleteMessage(summary: AccountSummary): String {
    val count = summary.transactionCount
    val recurring = summary.recurringCount
    return when {
        !summary.isUsed -> stringResource(R.string.msg_account_no_transactions)
        count == 0 -> pluralStringResource(R.plurals.msg_account_recurring_only, recurring, recurring)
        else -> pluralStringResource(
            if (recurring == 0) R.plurals.msg_account_transactions else R.plurals.msg_account_transactions_and_recurring,
            count,
            count,
            pluralStringResource(R.plurals.expense_count, summary.expenseCount, summary.expenseCount),
            summary.incomeCount
        )
    }
}
