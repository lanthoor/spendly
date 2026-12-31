package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.isAmountInput
import dev.lanthoor.spendly.ui.theme.spendlyColors

private val FieldShape = RoundedCornerShape(16.dp)
private const val SHRINK_STEP = 0.92f
private const val SMALLEST_SCALE = 0.3f

/** Where a field sits: on the page (white fields) or inside a sheet (page-coloured fields). */
enum class FieldSurface { PAGE, SHEET }

@Composable
fun fieldColor(surface: FieldSurface): Color = when (surface) {
    FieldSurface.PAGE -> MaterialTheme.colorScheme.surface
    FieldSurface.SHEET -> MaterialTheme.colorScheme.background
}

/**
 * Names a text field that shows no label of its own. Use it inside the decoration box: TalkBack
 * then says the name along with what was typed, which a content description would not promise.
 */
fun Modifier.fieldName(name: String): Modifier = semantics { text = AnnotatedString(name) }

/** A field that opens a picker when tapped. */
@Composable
fun PickerField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surface: FieldSurface = FieldSurface.PAGE,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    showArrow: Boolean = true,
    isPlaceholder: Boolean = false,
    errorText: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(FieldShape)
                .background(fieldColor(surface))
                .then(errorBorder(errorText))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { if (errorText != null) error(errorText) }
                .heightIn(min = 58.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (leading != null) {
                leading()
            } else if (icon != null) {
                Icon(icon, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isPlaceholder) scheme.onSurfaceVariant else scheme.onSurface,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (showArrow) {
                Icon(
                    SpendlyIcons.Expand,
                    null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        FieldError(errorText)
    }
}

/** A text field in the same shape as [PickerField]. */
@Composable
fun InputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    surface: FieldSurface = FieldSurface.PAGE,
    icon: ImageVector? = SpendlyIcons.Note,
    placeholder: String = "",
    errorText: String? = null,
    singleLine: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberFieldState(value, onValueChange)
    Column(modifier) {
        BasicTextField(
            state = state,
            lineLimits = if (singleLine) {
                TextFieldLineLimits.SingleLine
            } else {
                TextFieldLineLimits.MultiLine(maxHeightInLines = 4)
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { if (errorText != null) error(errorText) },
            decorator = { innerField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(FieldShape)
                        .background(fieldColor(surface))
                        .then(errorBorder(errorText))
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (icon != null) {
                        Icon(icon, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        Box(Modifier.padding(top = 2.dp)) {
                            if (state.text.isEmpty() && placeholder.isNotEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerField()
                        }
                    }
                }
            }
        )
        FieldError(errorText)
    }
}

private const val HIDDEN_LETTER = "\u2022"

/** A field for a password, hidden as it is typed until the eye is tapped. */
@Composable
fun PasswordField(
    label: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    onDone: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    var isShown by remember { mutableStateOf(false) }
    val inView = remember { BringIntoViewRequester() }
    // In a short popup the words under the field would otherwise be out of sight
    LaunchedEffect(errorText) { if (errorText != null) inView.bringIntoView() }
    Column(modifier.bringIntoViewRequester(inView)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(FieldShape)
                .background(fieldColor(FieldSurface.SHEET))
                .then(errorBorder(errorText))
                .heightIn(min = 58.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicSecureTextField(
                state = state,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                textObfuscationMode = if (isShown) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
                onKeyboardAction = onDone?.let { done -> KeyboardActionHandler { done() } },
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        if (errorText != null) error(errorText)
                        // The field hides the letters on screen but hands them to screen readers as typed
                        if (!isShown) editableText = AnnotatedString(HIDDEN_LETTER.repeat(state.text.length))
                    },
                decorator = { innerField ->
                    Column(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        Box(Modifier.padding(top = 2.dp)) { innerField() }
                    }
                }
            )
            IconButton(onClick = { isShown = !isShown }) {
                Icon(
                    imageVector = if (isShown) SpendlyIcons.Hide else SpendlyIcons.Show,
                    contentDescription = stringResource(
                        if (isShown) R.string.action_hide_password else R.string.action_show_password
                    ),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        FieldError(errorText)
    }
}

/** The big centred amount in edit forms. Shrinks as the number grows, so no digit is cut off. */
@Composable
fun AmountField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    surface: FieldSurface = FieldSurface.PAGE,
    errorText: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    val symbol = stringResource(R.string.label_currency_symbol)
    val focus = remember { FocusRequester() }
    val state = rememberFieldState(value, onValueChange)
    Column(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(fieldColor(surface))
                .then(errorBorder(errorText, CardShape))
                // A tap anywhere on the card starts typing
                .pointerInput(Unit) { detectTapGestures { focus.requestFocus() } }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val style = fittedStyle(
                    text = "$symbol${state.text},,,,",
                    style = MaterialTheme.typography.displayMedium,
                    maxWidth = maxWidth
                ).copy(color = scheme.onSurface, textAlign = TextAlign.Center)
                BasicTextField(
                    state = state,
                    inputTransformation = AmountsOnly,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = style,
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    outputTransformation = remember(symbol) { RupeeOutputTransformation(symbol) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .semantics { if (errorText != null) error(errorText) },
                    decorator = { innerField ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            innerField()
                        }
                    }
                )
            }
        }
        FieldError(errorText)
    }
}

/**
 * Turns down anything typed or pasted that would leave something other than an amount. Commas and
 * the rupee sign are dropped first: what is copied from the field comes with its commas.
 */
private val AmountsOnly = InputTransformation {
    for (place in length - 1 downTo 0) {
        if (charAt(place) == ',' || charAt(place) == '₹') delete(place, place + 1)
    }
    if (!isAmountInput(asCharSequence().toString())) revertAllChanges()
}

/** The largest version of [style], down to a readable limit, in which [text] fits on one line. */
@Composable
private fun fittedStyle(text: String, style: TextStyle, maxWidth: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val available = with(LocalDensity.current) { maxWidth.toPx() }
    var scale = 1f
    while (scale > SMALLEST_SCALE) {
        val candidate = style.scaled(scale)
        if (measurer.measure(text, candidate, softWrap = false, maxLines = 1).size.width <= available) break
        scale *= SHRINK_STEP
    }
    return style.scaled(scale)
}

private fun TextStyle.scaled(scale: Float) =
    copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)

private fun errorBorderStroke(color: Color) = BorderStroke(1.5.dp, color)

@Composable
private fun errorBorder(errorText: String?, shape: RoundedCornerShape = FieldShape): Modifier =
    if (errorText == null) {
        Modifier
    } else {
        Modifier.border(errorBorderStroke(MaterialTheme.colorScheme.error), shape)
    }

@Composable
fun FieldError(errorText: String?) {
    if (errorText != null) {
        Text(
            text = errorText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp)
        )
    }
}

/** Small label above a control that has no label of its own. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

/** Two to four choices side by side, one always on. */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    surface: FieldSurface = FieldSurface.PAGE,
    isStacked: Boolean = false
) {
    val colors = MaterialTheme.spendlyColors
    val track = Modifier
        .fillMaxWidth()
        .background(
            if (surface == FieldSurface.SHEET) colors.segmentTrackInSheet else colors.segmentTrack,
            FieldShape
        )
        .selectableGroup()
    val segment: @Composable (T, Modifier) -> Unit = { option, place ->
            val isSelected = option == selected
            Box(
                modifier = place
                    .clip(FieldShape)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) }
                    )
                    .padding(4.dp)
                    .background(
                        if (isSelected) colors.segmentSelected else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                FittedText(
                    text = label(option),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    smallest = smallestLabel
                )
            }
    }
    val labels = options.map { label(it) }
    BoxWithConstraints(modifier) {
        // Stacked where a name would otherwise have to get too small to read
        if (isStacked || !segmentsFitBeside(labels, maxWidth)) {
            Column(track) { options.forEach { segment(it, Modifier.fillMaxWidth().heightIn(min = 48.dp)) } }
        } else {
            Row(track.height(48.dp)) { options.forEach { segment(it, Modifier.weight(1f).fillMaxHeight()) } }
        }
    }
}

/** How much wider than its room a segment's name may be, and shrink to fit, before segments are stacked. */
private const val MOST_SHRINKING = 14f / 12f
private val SegmentPadding = 20.dp

/** Whether [labels] can sit side by side in [width] and still be close to their full size. */
@Composable
fun segmentsFitBeside(labels: List<String>, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleSmall
    val density = LocalDensity.current
    val room = with(density) { (width / labels.size - SegmentPadding).toPx() }
    return labels.all { measurer.measure(it, style, softWrap = false).size.width <= room * MOST_SHRINKING }
}

/**
 * Pill-shaped filter that is either on or off. Looks 36dp tall but is easy to tap at 48dp.
 * Where only one of several can be on, give them [Role.RadioButton] inside a selectableGroup.
 * One that opens a list instead of switching takes [Role.Button], and says what it does with [onClickLabel].
 */
@Composable
fun ChoiceChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showArrow: Boolean = false,
    visibleHeight: Dp = 36.dp,
    role: Role = Role.Checkbox,
    onClickLabel: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (role == Role.Button) {
                    Modifier.clickable(onClickLabel = onClickLabel, role = role, onClick = onClick)
                } else {
                    Modifier.selectable(selected = isSelected, role = role, onClick = onClick)
                }
            )
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = visibleHeight)
                .clip(shape)
                .background(if (isSelected) scheme.primary else Color.Transparent)
                .border(1.dp, if (isSelected) scheme.primary else scheme.outlineVariant, shape)
                .padding(start = 14.dp, end = if (showArrow) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val color = if (isSelected) scheme.onPrimary else scheme.onBackground
            if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(17.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1)
            if (showArrow) Icon(SpendlyIcons.Expand, null, tint = color, modifier = Modifier.size(15.dp))
        }
    }
}
