package dev.lanthoor.spendly.ui.screens.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.core.ui.format.withDate
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.AccountSheet
import dev.lanthoor.spendly.ui.components.AskBeforeDiscarding
import dev.lanthoor.spendly.ui.components.DatePickerPopup
import dev.lanthoor.spendly.ui.components.FittedText
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SegmentedControl
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.fieldName
import dev.lanthoor.spendly.ui.components.icon
import dev.lanthoor.spendly.ui.components.label
import dev.lanthoor.spendly.ui.components.rememberDiscardGuard
import dev.lanthoor.spendly.ui.components.shortDay
import dev.lanthoor.spendly.ui.screens.editor.components.CategoryLayout
import dev.lanthoor.spendly.ui.screens.editor.components.CategoryTiles
import dev.lanthoor.spendly.ui.screens.editor.components.ReceiptAdder
import kotlinx.coroutines.delay

private val DetailShape = RoundedCornerShape(14.dp)

private enum class AddPicker { DATE, ACCOUNT, RECEIPT }

/** Amount first: a keypad, the categories and a save button that says what it will save. */
@Composable
fun AddTransactionScreen(onClose: () -> Unit, viewModel: TransactionEditorViewModel = hiltViewModel()) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val budgetLeft by viewModel.budgetLeft.collectAsStateWithLifecycle()
    val pendingReceipts by viewModel.pendingReceipts.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    var picker by rememberSaveable { mutableStateOf<AddPicker?>(null) }
    val category = choices.categories.find { it.id == form.categoryId }

    EditorEvents(viewModel, isNew = true, onClose)
    val guard = rememberDiscardGuard(!isSaving && viewModel.hasChanges(form, pendingReceipts.size), onClose)
    AskBeforeDiscarding(guard)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        AddHeader(form.type, { type -> viewModel.update { it.withType(type) } }, guard::leave)
        CategoryLayout(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            top = {
                Column {
                    TypedAmount(typedAmount(form.amount))
                    Text(
                        text = hint(category, budgetLeft),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 16.dp)
                    )
                }
            },
            categories = {
                CategoryTiles(
                    type = form.type,
                    categories = Category.usualFor(form.type, choices.categories, form.categoryId),
                    selectedId = form.categoryId,
                    onPick = { picked -> viewModel.update { it.copy(categoryId = picked.id) } }
                )
            },
            bottom = {
                Column {
                    Row(
                        modifier = Modifier.padding(top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val account = choices.accounts.find { it.id == form.accountId }
                        DetailButton(shortDay(form.date.toLocalDate()), SpendlyIcons.Calendar, Modifier.weight(1f)) {
                            picker = AddPicker.DATE
                        }
                        DetailButton(
                            account?.name ?: stringResource(R.string.label_account),
                            account?.type?.icon() ?: SpendlyIcons.Bank,
                            Modifier.weight(1f)
                        ) { picker = AddPicker.ACCOUNT }
                        if (form.type == TransactionType.EXPENSE) {
                            val count = pendingReceipts.size
                            DetailButton(
                                if (count == 0) {
                                    stringResource(R.string.label_receipt)
                                } else {
                                    pluralStringResource(R.plurals.receipt_count, count, count)
                                },
                                SpendlyIcons.Receipt,
                                Modifier.weight(1f)
                            ) { picker = AddPicker.RECEIPT }
                        }
                    }
                    NoteField(form.note) { note -> viewModel.update { it.copy(note = note.take(MAX_NOTE_LENGTH)) } }
                }
            }
        )
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // The phone's keyboard needs the room while a note is being typed
            if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
                Keypad { key -> viewModel.update { it.copy(amount = pressKey(it.amount, key)) } }
            }
            PrimaryButton(
                text = form.amountInPaise?.let { stringResource(R.string.button_save_amount, formatRupees(it)) }
                    ?: stringResource(R.string.button_save),
                enabled = form.amountInPaise != null,
                missing = stringResource(R.string.button_enter_amount),
                isBusy = isSaving,
                onClick = viewModel::save,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
            )
        }
    }

    val close = { picker = null }
    when (picker) {
        AddPicker.DATE -> DatePickerPopup(
            initial = form.date.toLocalDate(),
            onPick = { day -> viewModel.update { it.copy(date = it.date.withDate(day)) } },
            onDismiss = close
        )

        AddPicker.ACCOUNT -> AccountSheet(
            accounts = choices.accounts,
            selectedId = form.accountId,
            onPick = { picked ->
                viewModel.update { it.copy(accountId = picked.id) }
                close()
            },
            onDismiss = close
        )

        AddPicker.RECEIPT, null -> Unit
    }
    ReceiptAdder(
        isOpen = picker == AddPicker.RECEIPT,
        onClose = close,
        onPicked = viewModel::addReceipt,
        pending = pendingReceipts,
        onRemovePending = viewModel::clearPendingReceipts
    )
}

/** The amount as it is typed. A screen reader hears it once the typing stops, not after every key. */
@Composable
private fun TypedAmount(amount: String) {
    var spoken by remember { mutableStateOf(amount) }
    LaunchedEffect(amount) {
        delay(AMOUNT_PAUSE_MILLIS)
        spoken = amount
    }
    FittedText(
        text = amount,
        style = MaterialTheme.typography.displayMedium.copy(fontSize = 56.sp, lineHeight = 68.sp),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            // In place of the text's own words, which would be read out on every change
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            }
    )
}

private const val AMOUNT_PAUSE_MILLIS = 1_000L

@Composable
private fun hint(category: Category?, budgetLeft: Long?): String = when {
    category == null -> ""
    budgetLeft == null -> category.name
    budgetLeft >= 0 -> stringResource(R.string.hint_budget_left, formatRupees(budgetLeft), category.name)
    else -> stringResource(R.string.hint_budget_over, category.name, formatRupees(-budgetLeft))
}

@Composable
private fun AddHeader(type: TransactionType, onTypeChange: (TransactionType) -> Unit, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpendlyIconButton(SpendlyIcons.Close, stringResource(R.string.cd_close), onClose)
        SegmentedControl(
            options = TransactionType.entries,
            selected = type,
            onSelect = onTypeChange,
            label = { it.label() },
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
        )
        Spacer(Modifier.size(48.dp))
    }
}

@Composable
private fun DetailButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(DetailShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
            // Large text shrinks before a long account name is cut short
            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 13.5.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun NoteField(note: String, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(R.string.label_note)
    BasicTextField(
        value = note,
        onValueChange = onChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) { field ->
        Row(
            modifier = Modifier
                .clip(DetailShape)
                .background(scheme.surface)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                SpendlyIcons.Note,
                null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp).fieldName(label)
            )
            Box(Modifier.weight(1f)) {
                if (note.isEmpty()) {
                    Text(
                        text = stringResource(R.string.hint_add_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
                field()
            }
        }
    }
}

@Composable
private fun Keypad(onKey: (Char) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KEYPAD.chunked(KEYS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key -> KeypadKey(key, { onKey(key) }, Modifier.weight(1f)) }
            }
        }
    }
}

private const val KEYS_PER_ROW = 3

@Composable
private fun KeypadKey(key: Char, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val description = when (key) {
        KEY_DELETE -> stringResource(R.string.cd_delete_digit)
        KEY_POINT -> stringResource(R.string.cd_decimal_point)
        else -> null
    }
    Box(
        modifier = modifier
            .clip(DetailShape)
            .background(scheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .heightIn(min = 50.dp),
        contentAlignment = Alignment.Center
    ) {
        if (key == KEY_DELETE) {
            Icon(SpendlyIcons.Backspace, null, tint = scheme.onSurface, modifier = Modifier.size(22.dp))
        } else {
            Text(
                text = key.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.Medium),
                color = scheme.onSurface
            )
        }
    }
}
