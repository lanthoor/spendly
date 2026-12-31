package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val ButtonShape = RoundedCornerShape(16.dp)
private val ButtonPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)

/** Filled button for the main action. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    color: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    /** What has to be done before the button works, which it then says in place of [text]. */
    missing: String? = null
) {
    val reason = missing?.takeIf { !enabled && !isBusy }
    Button(
        onClick = onClick,
        enabled = enabled && !isBusy,
        shape = ButtonShape,
        contentPadding = ButtonPadding,
        // A reason is there to be read, so it isn't faded like other words on a button that is off
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = contentColor,
            disabledContainerColor = if (reason == null) Color.Unspecified else MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = if (reason == null) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(20.dp)
                    .semantics { contentDescription = text },
                strokeWidth = 2.dp
            )
        } else {
            Text(text = reason ?: text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/** Outlined button for the second choice. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        contentPadding = ButtonPadding,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        // The default is the grey of secondary text, which reads as switched off
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Text-only button, used in dialogs and rows. */
@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

private const val DISABLED_ICON_ALPHA = 0.38f

/** Icon button with the required spoken label and a 48dp touch area. */
@Composable
fun SpendlyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onBackground
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            // A button that can't be used has to look like it
            tint = if (enabled) tint else tint.copy(alpha = DISABLED_ICON_ALPHA),
            modifier = Modifier.size(22.dp)
        )
    }
}
