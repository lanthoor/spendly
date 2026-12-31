package dev.lanthoor.spendly.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.theme.spendlyColors

/** Bottom sheet with a title, scrolling content and an optional row of buttons that stays put. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpendlySheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isScrollable: Boolean = true,
    headerAction: @Composable () -> Unit = {},
    guard: DiscardGuard? = null,
    buttons: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (LocalIsHidden.current) return
    val currentGuard by rememberUpdatedState(guard)
    // Swiping down, a tap outside and the screen reader's dismiss all ask here before the sheet hides
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        // Never half open: a sheet is either away or as tall as what it holds
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { it != SheetValue.Hidden || currentGuard?.mayClose() != false }
    )
    val hasChanges = guard?.hasChanges == true
    ModalBottomSheet(
        onDismissRequest = { if (guard?.mayClose() != false) onDismiss() },
        sheetState = sheetState,
        // Back is taken over below while there is something to lose, so the sheet doesn't start to close
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !hasChanges),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = MaterialTheme.spendlyColors.scrim,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(MaterialTheme.spendlyColors.inactiveDot, RoundedCornerShape(2.dp))
            )
        },
        // Stays between the system's buttons and the camera when the phone is on its side
        modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        // In the sheet's own window, so the question is over the sheet even when both come back at once
        if (guard != null) AskBeforeDiscarding(guard)
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .semantics { heading() }
                )
                headerAction()
            }
            Spacer(Modifier.size(8.dp))
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(
                        if (isScrollable) {
                            Modifier.moreBelowHint(scroll, MaterialTheme.colorScheme.surface).verticalScroll(scroll)
                        } else {
                            Modifier
                        }
                    ),
                content = { WithoutFloatingBar { content() } }
            )
            ToastHost(modifier = Modifier.padding(top = 12.dp), isInSheet = true)
            if (buttons != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    content = buttons
                )
            }
        }
    }
}

/** One choice in a sheet: tile, name, optional second line and a tick when it is the current one. */
@Composable
fun OptionRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) scheme.primaryContainer else Color.Transparent)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (isSelected) {
            Icon(SpendlyIcons.Check, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * A dialog that fills the screen has a window of its own, which starts with white system icons. This
 * makes them suit the page behind them.
 */
@Composable
fun MatchDialogSystemBars() {
    val view = LocalView.current
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }
}

/** Below this, as on a phone on its side, popups give up padding to show more. */
private val SHORT_WINDOW = 480.dp

@Composable
internal fun isWindowShort(): Boolean = LocalWindowInfo.current.containerDpSize.height < SHORT_WINDOW

private val HintHeight = 28.dp

/**
 * Fades out the foot of a scrolling area, over a line, while there is more to scroll to. Without it
 * a popup that ends between two rows looks as if that were all.
 */
@Composable
private fun Modifier.moreBelowHint(scroll: ScrollState, background: Color): Modifier {
    val line = MaterialTheme.colorScheme.outline
    return drawWithContent {
        drawContent()
        if (scroll.canScrollForward) drawMoreBelow(background, line)
    }
}

internal fun DrawScope.drawMoreBelow(background: Color, line: Color) {
    val top = size.height - HintHeight.toPx()
    drawRect(
        Brush.verticalGradient(listOf(background.copy(alpha = 0f), background), top, size.height),
        Offset(0f, top),
        Size(size.width, HintHeight.toPx())
    )
    // Wholly inside the area, or half of it would be clipped away
    val y = size.height - 1.dp.toPx() / 2
    drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
}

/** Centred popup. Every dialog in the app uses this, so they all look the same. */
@Composable
fun SpendlyDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBackground: Color = MaterialTheme.colorScheme.primaryContainer,
    isDismissible: Boolean = true,
    sideMargin: Dp = 24.dp,
    // For a popup with a field to type in: it then stays above the keyboard
    avoidsKeyboard: Boolean = false,
    buttons: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    if (LocalIsHidden.current) return
    // Read here, as inside the dialog the window is the dialog's own
    val isShort = isWindowShort()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = isDismissible,
            dismissOnClickOutside = isDismissible,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = !avoidsKeyboard
        )
    ) {
        Column(
            modifier = modifier
                .then(if (avoidsKeyboard) Modifier.systemBarsPadding().imePadding() else Modifier)
                .padding(horizontal = sideMargin, vertical = if (isShort) 8.dp else 24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(26.dp))
                .padding(start = 20.dp, end = 20.dp)
                .padding(top = if (isShort) 12.dp else 22.dp, bottom = if (isShort) 6.dp else 14.dp)
        ) {
            val scroll = rememberScrollState()
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .moreBelowHint(scroll, MaterialTheme.colorScheme.surface)
                    .verticalScroll(scroll)
            ) {
                if (icon != null) {
                    IconTile(
                        icon = icon,
                        size = 48.dp,
                        tint = iconTint,
                        background = iconBackground,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                if (message != null) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                WithoutFloatingBar { content() }
            }
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isShort) 4.dp else 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                buttons()
            }
        }
    }
}

/** A [DiscardGuard] for the form on screen, with the question it asks. */
@Composable
fun rememberDiscardGuard(isChanged: Boolean, onClose: () -> Unit): DiscardGuard {
    val changed by rememberUpdatedState(isChanged)
    val close by rememberUpdatedState(onClose)
    val asking = rememberSaveable { mutableStateOf(false) }
    return remember { DiscardGuard({ changed }, { close() }, asking) }
}

/**
 * Shows [guard]'s question, and asks it on Back while there is something to lose. A keyboard that is up gets
 * the first Back, as anywhere. A sheet does this itself for its guard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskBeforeDiscarding(guard: DiscardGuard) {
    // Taken over only once the keyboard has gone, or this would come before the keyboard's own Back
    BackHandler(enabled = guard.hasChanges && !WindowInsets.isImeVisible, onBack = guard::leave)
    if (guard.isAsking) DiscardDialog(onKeep = guard::keepEditing, onDiscard = guard::discard)
}

@Composable
private fun DiscardDialog(onKeep: () -> Unit, onDiscard: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SpendlyDialog(
        title = stringResource(R.string.title_confirm_discard),
        message = stringResource(R.string.msg_confirm_discard),
        onDismiss = onKeep,
        icon = SpendlyIcons.Warning,
        iconTint = scheme.error,
        iconBackground = MaterialTheme.spendlyColors.dangerTile,
        buttons = {
            QuietButton(text = stringResource(R.string.button_keep_editing), onClick = onKeep)
            PrimaryButton(
                text = stringResource(R.string.button_discard),
                onClick = onDiscard,
                color = scheme.error,
                contentColor = scheme.onError
            )
        }
    )
}

/** Asks before something is deleted for good. */
@Composable
fun DeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isConfirmEnabled: Boolean = true,
    confirmLabel: String = stringResource(R.string.button_delete),
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    SpendlyDialog(
        title = title,
        message = message,
        onDismiss = onDismiss,
        modifier = modifier,
        icon = SpendlyIcons.Delete,
        iconTint = scheme.error,
        iconBackground = MaterialTheme.spendlyColors.dangerTile,
        buttons = {
            QuietButton(text = stringResource(R.string.button_cancel), onClick = onDismiss)
            PrimaryButton(
                text = confirmLabel,
                onClick = onConfirm,
                enabled = isConfirmEnabled,
                color = scheme.error,
                contentColor = scheme.onError
            )
        },
        content = content
    )
}
