package dev.lanthoor.spendly.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.ui.theme.spendlyColors
import kotlinx.coroutines.delay

private const val SHORT_TOAST_MILLIS = 4_000L
private const val ACTION_TOAST_MILLIS = 8_000L

data class ToastMessage(
    val text: String,
    val icon: ImageVector,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

/** Holds the one message on show. Lives above the screens, so it survives going back. */
@Stable
class Toaster {
    var current by mutableStateOf<ToastMessage?>(null)
        private set

    /** Open sheets that show toasts themselves, because a sheet covers the screen underneath. */
    internal var sheetHosts by mutableIntStateOf(0)

    fun success(text: String) = show(ToastMessage(text, SpendlyIcons.Check))

    fun info(text: String, icon: ImageVector = SpendlyIcons.Info) = show(ToastMessage(text, icon))

    fun failure(text: String, retryLabel: String? = null, onRetry: (() -> Unit)? = null) =
        show(ToastMessage(text, SpendlyIcons.Warning, retryLabel, onRetry))

    fun dismiss() {
        current = null
    }

    private fun show(message: ToastMessage) {
        current = message
    }
}

val LocalToaster = staticCompositionLocalOf { Toaster() }

@Composable
fun ToastHost(modifier: Modifier = Modifier, isInSheet: Boolean = false) {
    val toaster = LocalToaster.current
    if (isInSheet) {
        DisposableEffect(toaster) {
            toaster.sheetHosts++
            onDispose { toaster.sheetHosts-- }
        }
    }
    val message = toaster.current.takeIf { isInSheet || toaster.sheetHosts == 0 }
    val accessibility = LocalAccessibilityManager.current

    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        val hasAction = message.onAction != null
        val base = if (hasAction) ACTION_TOAST_MILLIS else SHORT_TOAST_MILLIS
        delay(
            accessibility?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = base,
                containsIcons = true,
                containsText = true,
                containsControls = hasAction
            ) ?: base
        )
        toaster.dismiss()
    }

    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        if (message != null) ToastCard(message, onDismiss = toaster::dismiss)
    }
}

@Composable
private fun ToastCard(message: ToastMessage, onDismiss: () -> Unit) {
    val colors = MaterialTheme.spendlyColors
    Row(
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(colors.toast, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(message.icon, null, tint = colors.toastAction, modifier = Modifier.size(20.dp))
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onToast,
            modifier = Modifier.weight(1f)
        )
        if (message.actionLabel != null && message.onAction != null) {
            TextButton(
                onClick = {
                    onDismiss()
                    message.onAction.invoke()
                }
            ) {
                Text(
                    text = message.actionLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.toastAction
                )
            }
        }
    }
}
