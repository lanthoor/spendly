package dev.lanthoor.spendly.ui.screens.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import androidx.compose.ui.semantics.semantics
import dev.lanthoor.spendly.ui.components.GroupCard
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.AccountSheet
import dev.lanthoor.spendly.ui.components.AmountField
import dev.lanthoor.spendly.ui.components.AskBeforeDiscarding
import dev.lanthoor.spendly.ui.components.CategorySheet
import dev.lanthoor.spendly.ui.components.CategoryTile
import dev.lanthoor.spendly.ui.components.DateTimeFields
import dev.lanthoor.spendly.ui.components.DeleteDialog
import dev.lanthoor.spendly.ui.components.InputField
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.PickerField
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SectionLabel
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar
import dev.lanthoor.spendly.ui.components.SpokenRecovery
import dev.lanthoor.spendly.ui.components.icon
import dev.lanthoor.spendly.ui.components.rememberDiscardGuard
import dev.lanthoor.spendly.ui.screens.editor.components.ReceiptAdder
import dev.lanthoor.spendly.ui.screens.editor.components.ReceiptTiles
import dev.lanthoor.spendly.ui.screens.editor.components.RefundSheet

private enum class EditPicker { CATEGORY, ACCOUNT, REFUND, RECEIPT, DELETE }

/** Changes or deletes one saved expense or income. */
@Composable
fun EditTransactionScreen(
    type: TransactionType,
    onClose: () -> Unit,
    viewModel: TransactionEditorViewModel = hiltViewModel()
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    var picker by rememberSaveable { mutableStateOf<EditPicker?>(null) }
    val isExpense = type == TransactionType.EXPENSE
    EditorEvents(viewModel, isNew = false, onClose)
    val form by viewModel.form.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val guard = rememberDiscardGuard(!isSaving && viewModel.hasChanges(form), onClose)
    AskBeforeDiscarding(guard)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        SpendlyTopAppBar(
            title = stringResource(if (isExpense) R.string.screen_edit_expense_title else R.string.screen_edit_income_title),
            onBack = guard::leave,
            actions = {
                if (status == EditorStatus.READY) {
                    SpendlyIconButton(
                        icon = SpendlyIcons.Delete,
                        contentDescription = stringResource(
                            if (isExpense) R.string.cd_delete_expense else R.string.cd_delete_income
                        ),
                        onClick = { picker = EditPicker.DELETE },
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
        SpokenRecovery(hasFailed = status == EditorStatus.NOT_FOUND, hasLoaded = status == EditorStatus.READY)
        when (status) {
            EditorStatus.LOADING -> LoadingIndicator()
            EditorStatus.NOT_FOUND -> LoadFailedState(
                stringResource(if (isExpense) R.string.error_open_expense else R.string.error_open_income),
                onRetry = viewModel::load
            )

            EditorStatus.READY -> EditForm(viewModel) { picker = it }
        }
    }
    EditPickers(viewModel, picker, onClose = { picker = null })
}

@Composable
private fun ColumnScope.EditForm(viewModel: TransactionEditorViewModel, onOpen: (EditPicker) -> Unit) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val receipts by viewModel.receipts.collectAsStateWithLifecycle()
    val refunds by viewModel.refunds.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isExpense = form.type == TransactionType.EXPENSE

    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        form.smsBody?.let { SmsSource(it) }
        AmountField(
            label = stringResource(if (isExpense) R.string.label_amount_spent else R.string.label_amount_received),
            value = form.amount,
            onValueChange = { text -> viewModel.update { it.copy(amount = text) } },
            errorText = if (form.amountInPaise == null) stringResource(R.string.error_enter_amount) else null
        )
        val category = choices.categories.find { it.id == form.categoryId }
        PickerField(
            label = stringResource(R.string.label_category),
            value = category?.name ?: stringResource(R.string.label_unknown_category),
            onClick = { onOpen(EditPicker.CATEGORY) },
            leading = { CategoryTile(category, size = 36.dp) }
        )
        if (form.canLinkExpense) {
            val linked = choices.expenses.find { it.id == form.refundForId }
            PickerField(
                label = stringResource(R.string.label_refund_for),
                value = linked?.let { stringResource(R.string.two_details, it.description, formatRupees(it.amount)) }
                    ?: stringResource(R.string.label_no_linked_expense),
                onClick = { onOpen(EditPicker.REFUND) },
                icon = SpendlyIcons.Shopping,
                isPlaceholder = linked == null
            )
        }
        DateTimeFields(form.date, onChange = { date -> viewModel.update { it.copy(date = date) } })
        val account = choices.accounts.find { it.id == form.accountId }
        PickerField(
            label = stringResource(R.string.label_account),
            value = account?.name.orEmpty(),
            onClick = { onOpen(EditPicker.ACCOUNT) },
            icon = account?.type?.icon() ?: SpendlyIcons.Bank
        )
        InputField(
            label = stringResource(R.string.label_note),
            value = form.note,
            onValueChange = { note -> viewModel.update { it.copy(note = note.take(MAX_NOTE_LENGTH)) } },
            placeholder = stringResource(R.string.hint_add_note)
        )
        if (isExpense && refunds.isNotEmpty()) Refunds(refunds)
        if (isExpense) {
            SectionLabel(stringResource(R.string.header_receipts))
            ReceiptTiles(receipts, viewModel::deleteReceipt, onAdd = { onOpen(EditPicker.RECEIPT) })
        }
    }
    PrimaryButton(
        text = stringResource(R.string.button_save_changes),
        onClick = viewModel::save,
        enabled = form.amountInPaise != null,
        missing = stringResource(R.string.button_enter_amount),
        isBusy = isSaving,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
            .heightIn(min = 52.dp)
    )
}

/** What has been paid back of this expense. It changes nothing here: each refund is its own income. */
@Composable
private fun Refunds(refunds: List<Income>) {
    Column {
        SectionLabel(stringResource(R.string.header_refunded, formatRupees(refunds.sumOf { it.amount })))
        GroupCard {
            refunds.forEach { refund ->
                ListRow(
                    title = refund.description,
                    subtitle = formatDate(refund.date.toLocalDate()),
                    // One stop for a screen reader: what it was, when and how much
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    trailing = { Text(formatRupees(refund.amount), style = MaterialTheme.typography.titleSmall) }
                )
            }
        }
    }
}

/** Says where the transaction came from, with the message itself to check the details against. */
@Composable
private fun SmsSource(body: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.primaryContainer, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(SpendlyIcons.Sms, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(R.string.label_created_from_sms),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onPrimaryContainer
            )
        }
        Text(text = body, style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
    }
}

@Composable
private fun EditPickers(viewModel: TransactionEditorViewModel, picker: EditPicker?, onClose: () -> Unit) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    fun change(edit: (TransactionForm) -> TransactionForm) {
        viewModel.update(edit)
        onClose()
    }
    when (picker) {
        EditPicker.CATEGORY -> CategorySheet(
            categories = Category.allFor(form.type, choices.categories),
            selectedId = form.categoryId,
            onPick = { picked -> change { it.copy(categoryId = picked.id) } },
            onDismiss = onClose
        )

        EditPicker.ACCOUNT -> AccountSheet(
            accounts = choices.accounts,
            selectedId = form.accountId,
            onPick = { picked -> change { it.copy(accountId = picked.id) } },
            onDismiss = onClose
        )

        EditPicker.REFUND -> RefundSheet(
            expenses = choices.expenses,
            categories = choices.categories,
            onPick = { picked -> change { it.copy(refundForId = picked?.id) } },
            onDismiss = onClose
        )

        EditPicker.DELETE -> DeleteTransactionDialog(
            form = form,
            refundCount = viewModel.refunds.collectAsStateWithLifecycle().value.size,
            receiptCount = viewModel.receipts.collectAsStateWithLifecycle().value.size,
            onConfirm = {
                onClose()
                viewModel.delete()
            },
            onDismiss = onClose
        )

        EditPicker.RECEIPT, null -> Unit
    }
    ReceiptAdder(isOpen = picker == EditPicker.RECEIPT, onClose = onClose, onPicked = viewModel::addReceipt)
}

@Composable
private fun DeleteTransactionDialog(
    form: TransactionForm,
    receiptCount: Int,
    refundCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isExpense = form.type == TransactionType.EXPENSE
    val amount = formatRupees(form.amountInPaise ?: 0)
    DeleteDialog(
        title = stringResource(if (isExpense) R.string.title_delete_expense else R.string.title_delete_income),
        message = listOfNotNull(
            if (receiptCount > 0) {
                pluralStringResource(R.plurals.msg_delete_with_receipts, receiptCount, form.note, amount, receiptCount)
            } else {
                stringResource(R.string.msg_delete_transaction, form.note, amount)
            },
            if (refundCount > 0) pluralStringResource(R.plurals.msg_delete_refunds_stay, refundCount, refundCount) else null
        ).joinToString(" "),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
