package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import kotlinx.coroutines.delay

/** The app's round spinner. */
@Composable
fun SpendlySpinner(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.primaryContainer,
        strokeWidth = 5.dp,
        strokeCap = StrokeCap.Round,
        modifier = modifier.size(44.dp)
    )
}

/**
 * Spinner in the middle of the screen, with what is being loaded underneath. A screen reader is told about it
 * only if it takes a while.
 */
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier, message: String? = null) {
    val spoken = message ?: stringResource(R.string.label_loading)
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPOKEN_AFTER_MILLIS)
        isSlow = true
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {
                if (isSlow) {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = spoken
                }
            }
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SpendlySpinner()
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 16.dp)
                    // The description above says it, and once is enough
                    .then(if (isSlow) Modifier.clearAndSetSemantics {} else Modifier)
            )
        }
    }
}

/** How long something takes before a screen reader is told that it's still going on. */
const val SPOKEN_AFTER_MILLIS = 1_000L

private const val LOADED_STAYS_MILLIS = 3_000L

/**
 * Says that a screen has loaded after all. What "Try again" brings back only shows, and a screen reader
 * would otherwise be left with silence.
 */
@Composable
fun SpokenRecovery(hasFailed: Boolean, hasLoaded: Boolean) {
    var isOwed by remember { mutableStateOf(false) }
    LaunchedEffect(hasFailed) { if (hasFailed) isOwed = true }
    if (isOwed && hasLoaded) {
        val loaded = stringResource(R.string.msg_loaded)
        Box(
            Modifier
                .size(1.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = loaded
                }
        )
        LaunchedEffect(Unit) {
            delay(LOADED_STAYS_MILLIS)
            isOwed = false
        }
    }
}
