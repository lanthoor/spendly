package dev.lanthoor.spendly.ui.screens.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SpendlyDialog

/** Explains what has to change in the phone's own settings first. */
@Composable
internal fun OpenSettingsDialog(
    icon: ImageVector,
    title: String,
    message: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    SpendlyDialog(
        title = title,
        message = message,
        icon = icon,
        onDismiss = onDismiss,
        buttons = {
            QuietButton(stringResource(R.string.button_not_now), onDismiss)
            PrimaryButton(
                text = stringResource(R.string.button_open_settings),
                onClick = {
                    onDismiss()
                    onOpen()
                }
            )
        }
    )
}

/** A line of explanation under the title of a sheet. */
@Composable
internal fun SheetNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
    )
}
