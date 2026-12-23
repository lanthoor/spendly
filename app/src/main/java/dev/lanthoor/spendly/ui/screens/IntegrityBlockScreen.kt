package dev.lanthoor.spendly.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.FullScreenMessage
import dev.lanthoor.spendly.ui.components.SpendlyIcons

/** Shown instead of the app when the phone didn't pass Google's check. [reason] helps support. */
@Composable
fun IntegrityBlockScreen(reason: String?, onRetry: () -> Unit) {
    FullScreenMessage(
        icon = SpendlyIcons.SecurityFailed,
        title = stringResource(R.string.integrity_block_title),
        message = stringResource(R.string.integrity_block_message),
        details = stringResource(R.string.integrity_block_action),
        buttonText = stringResource(R.string.button_try_again),
        onClick = onRetry,
        isError = true,
        footnote = reason?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.integrity_block_error, it) }
    )
}
