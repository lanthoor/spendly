package dev.lanthoor.spendly.ui.screens.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.isTraversalGroup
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
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.ui.components.AccountSheet
import dev.lanthoor.spendly.ui.components.AskBeforeDiscarding
import dev.lanthoor.spendly.ui.components.DatePickerPopup
import dev.lanthoor.spendly.ui.components.FittedText
import dev.lanthoor.spendly.ui.components.IconMapper
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SegmentedControl
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.categoryColor
import dev.lanthoor.spendly.ui.components.fieldName
import dev.lanthoor.spendly.ui.components.icon
import dev.lanthoor.spendly.ui.components.label
import dev.lanthoor.spendly.ui.components.rememberDiscardGuard
import dev.lanthoor.spendly.ui.components.rememberFieldState
import dev.lanthoor.spendly.ui.components.shortDay
import dev.lanthoor.spendly.ui.screens.editor.components.CategoryLayout
import dev.lanthoor.spendly.ui.screens.editor.components.CategoryTiles
import dev.lanthoor.spendly.ui.screens.editor.components.ReceiptAdder
import dev.lanthoor.spendly.ui.screens.editor.components.RefundSheet
import kotlinx.coroutines.delay

private val DetailShape = RoundedCornerShape(14.dp)

private enum class AddPicker { DATE, ACCOUNT, RECEIPT, REFUND }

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
    val guard = rememberDiscardGuard(!isSaving && viewModel.hasChanges(form, pendingReceipts.size)) {
        viewModel.discard()
        onClose()
    }
    AskBeforeDiscarding(guard)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
    ) {
        // Chosen without the phone's keyboard, so that typing a note doesn't rearrange the screen
        val layout = addLayout(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
        val isBeside = layout == AddLayout.SIDE_BY_SIDE
        val isNarrow = maxWidth.value < NARROW_HALVES_DP
        val header = @Composable {
            AddHeader(form.type, { type -> viewModel.update { it.withType(type) } }, guard::leave, isBeside)
        }
        val amount = @Composable { AmountAndHint(form.amount, category, hint(category, budgetLeft)) }
        val categories = @Composable { scrollsItself: Boolean ->
            CategoryTiles(
                type = form.type,
                categories = Category.usualFor(form.type, choices.categories, form.categoryId),
                selectedId = form.categoryId,
                onPick = { picked -> viewModel.update { it.copy(categoryId = picked.id) } },
                scrollsItself = scrollsItself
            )
        }
        val details = @Composable {
            val refunded = choices.expenses.find { it.id == form.refundForId }
            Details(form, choices.accounts, refunded, pendingReceipts.size, { picker = it }) { note ->
                viewModel.update { it.copy(note = note.take(MAX_NOTE_LENGTH)) }
            }
        }
        // The phone's keyboard needs the room while a note is being typed
        val isTypingNote = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val keypad = @Composable {
            if (!isTypingNote) {
                Keypad(isTight = isBeside) { key -> viewModel.update { it.copy(amount = pressKey(it.amount, key)) } }
            }
        }
        val save = @Composable {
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

        Box(Modifier.fillMaxSize().imePadding()) {
            when (layout) {
                AddLayout.KEYPAD_AT_BOTTOM -> Column {
                    header()
                    CategoryLayout(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                        top = amount,
                        categories = { categories(true) },
                        bottom = details
                    )
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        keypad()
                        save()
                    }
                }

                AddLayout.KEYPAD_SCROLLS -> Column {
                    header()
                    Scrolling(Modifier.weight(1f)) {
                        amount()
                        keypad()
                        Spacer(Modifier.height(14.dp))
                        categories(false)
                        details()
                    }
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)) { save() }
                }

                AddLayout.SIDE_BY_SIDE -> Column {
                    // In split screen a half is too narrow for the header
                    if (isNarrow && !isTypingNote) header()
                    Row(Modifier.weight(1f)) {
                        // Read one side and then the other, not line by line across both
                        Column(
                            Modifier
                                .weight(1f)
                                .semantics { isTraversalGroup = true }
                        ) {
                            // Above a keyboard there is room for little more than the note being typed
                            if (!isTypingNote && !isNarrow) header()
                            Scrolling(Modifier.weight(1f)) {
                                amount()
                                categories(false)
                                details()
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                // So that the keypad is at the bottom, near the thumb, when there is height to spare
                                .fillMaxHeight()
                                .padding(end = 16.dp, top = 2.dp, bottom = 2.dp)
                                .semantics { isTraversalGroup = true },
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom)
                        ) {
                            Column(
                                Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState())
                            ) { keypad() }
                            save()
                        }
                    }
                }
            }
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

        AddPicker.REFUND -> RefundSheet(
            expenses = choices.expenses,
            categories = choices.categories,
            onPick = { picked ->
                viewModel.update { it.copy(refundForId = picked?.id) }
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
    budgetLeft == null -> stringResource(R.string.hint_category, category.name)
    budgetLeft >= 0 -> stringResource(R.string.hint_budget_left, formatRupees(budgetLeft), category.name)
    else -> stringResource(R.string.hint_budget_over, category.name, formatRupees(-budgetLeft))
}

/** What has no room to stay on screen at once, with space below it for the last field. */
@Composable
private fun Scrolling(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        content = content
    )
}

@Composable
private fun AmountAndHint(amount: String, category: Category?, hint: String) {
    Column {
        TypedAmount(typedAmount(amount))
        // A category is chosen from the start, so it is named plainly where the eye is while typing
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (category != null) {
                Icon(
                    imageVector = IconMapper.getIcon(category.icon),
                    contentDescription = null,
                    tint = categoryColor(category),
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

/** The date, account, receipt or refunded expense, and note. */
@Composable
private fun Details(
    form: TransactionForm,
    accounts: List<Account>,
    refunded: Expense?,
    receiptCount: Int,
    onPick: (AddPicker) -> Unit,
    onNoteChange: (String) -> Unit
) {
    Column {
        // Buttons whose words don't fit side by side, as with large text, take another line
        FlowRow(
            modifier = Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val account = accounts.find { it.id == form.accountId }
            // Each asks for the width of its words on one line, and shares what is left over
            val share = Modifier
                .weight(1f)
                .width(IntrinsicSize.Max)
            // First, so that it is the one in sight on a small phone, above the keypad
            if (form.canLinkExpense) {
                DetailButton(
                    refunded?.let { stringResource(R.string.label_refund_for_named, it.description) }
                        ?: stringResource(R.string.label_refund_for),
                    SpendlyIcons.Shopping,
                    share
                ) { onPick(AddPicker.REFUND) }
            }
            DetailButton(shortDay(form.date.toLocalDate()), SpendlyIcons.Calendar, share) {
                onPick(AddPicker.DATE)
            }
            DetailButton(
                account?.name ?: stringResource(R.string.label_account),
                account?.type?.icon() ?: SpendlyIcons.Bank,
                share
            ) { onPick(AddPicker.ACCOUNT) }
            if (form.type == TransactionType.EXPENSE) {
                DetailButton(
                    if (receiptCount == 0) {
                        stringResource(R.string.label_receipt)
                    } else {
                        pluralStringResource(R.plurals.receipt_count, receiptCount, receiptCount)
                    },
                    SpendlyIcons.Receipt,
                    share
                ) { onPick(AddPicker.RECEIPT) }
            }
        }
        NoteField(form.note, onNoteChange)
    }
}

@Composable
private fun AddHeader(
    type: TransactionType,
    onTypeChange: (TransactionType) -> Unit,
    onClose: () -> Unit,
    /** In half the screen there is no room to keep the choice centred. */
    isNarrow: Boolean
) {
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
                .padding(horizontal = if (isNarrow) 8.dp else 24.dp)
        )
        if (!isNarrow) Spacer(Modifier.size(48.dp))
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun NoteField(note: String, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(R.string.label_note)
    val state = rememberFieldState(note, onChange)
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        decorator = { field ->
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
                    if (state.text.isEmpty()) {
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
    )
}

@Composable
private fun Keypad(isTight: Boolean = false, onKey: (Char) -> Unit) {
    val gap = if (isTight) 4.dp else 6.dp
    val keyHeight = if (isTight) 48.dp else 50.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        KEYPAD.chunked(KEYS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { key -> KeypadKey(key, { onKey(key) }, Modifier.weight(1f).heightIn(min = keyHeight)) }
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
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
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
