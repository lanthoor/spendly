package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import kotlinx.coroutines.delay

private val ROOM_FOR_ICON = 320.dp

/** Centred message for a screen with nothing to list, or one that couldn't load. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    /** A screen reader says the title when it appears, as it always does for an error. */
    isAnnounced: Boolean = false,
    /** A screen reader says the title of an error when it appears, and again each time this changes. */
    spoken: Int = 0,
    /** Sits at the top and scrolls with the rest, which then follows it instead of being centred. */
    header: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxSize()) {
        // With little height, as above a keyboard, the words matter more than the picture
        val hasRoomForIcon = maxHeight >= ROOM_FOR_ICON
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = if (header == null) Arrangement.Center else Arrangement.spacedBy(48.dp)
        ) {
            header?.invoke()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp)
                    .padding(bottom = 90.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasRoomForIcon) {
                    IconTile(
                        icon = icon,
                        size = 76.dp,
                        tint = if (isError) scheme.error else scheme.primary,
                        background = if (isError) scheme.errorContainer else scheme.primaryContainer
                    )
                }
                // A screen reader speaks a live region that appears, so a new one says it again
                key(spoken) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(top = if (hasRoomForIcon) 20.dp else 4.dp)
                            .semantics {
                                heading()
                                if (isError || isAnnounced) liveRegion = LiveRegionMode.Polite
                            }
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 22.dp)
                        .widthIn(max = 420.dp)
                )
                action?.invoke()
            }
        }
    }
}

/** Shown when a list can't be read. The data itself is untouched, and the text says so. */
@Composable
fun LoadFailedState(title: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    // A screen that fails again looks no different, so say it again a little after each try
    var tries by remember { mutableIntStateOf(0) }
    var spoken by remember { mutableIntStateOf(0) }
    LaunchedEffect(tries) {
        if (tries > 0) {
            delay(SPOKEN_AFTER_MILLIS)
            spoken = tries
        }
    }
    EmptyState(
        icon = SpendlyIcons.Warning,
        title = title,
        description = stringResource(R.string.msg_still_saved),
        isError = true,
        spoken = spoken,
        modifier = modifier
    ) {
        PrimaryButton(
            text = stringResource(R.string.button_try_again),
            onClick = {
                tries++
                onRetry()
            },
            modifier = Modifier.widthIn(min = 220.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyStatePreview() {
    SpendlyTheme {
        EmptyState(
            icon = SpendlyIcons.Transactions,
            title = stringResource(R.string.empty_no_transactions_title),
            description = stringResource(R.string.empty_no_transactions_desc)
        )
    }
}
