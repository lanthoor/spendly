package dev.lanthoor.spendly.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector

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
