package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.scenes.PlayingScene
import dev.lanthoor.spendly.ui.components.scenes.SCENE_HEIGHT
import dev.lanthoor.spendly.ui.components.scenes.SCENE_WIDTH
import dev.lanthoor.spendly.ui.components.scenes.ScenePicture
import dev.lanthoor.spendly.ui.components.scenes.pictureHeight
import dev.lanthoor.spendly.ui.components.scenes.rememberPlayingScene
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import kotlinx.coroutines.delay

private val ROOM_FOR_ICON = 320.dp
private val SCENE_TALLEST = 160.dp
private val SCENE_SHORTEST = 88.dp
private val SCENE_GAP = 20.dp
private val SCENE_SIDES = 36.dp

/** Room kept below the button, which the floating navigation bar covers. */
private val BOTTOM_SPACE = 90.dp
private val HEADER_GAP = 48.dp

/** The picture gives up this much more, as the floating bar can reach higher than [BOTTOM_SPACE]. */
private val BAR_CLEARANCE = 28.dp

/**
 * Centred message for a screen with nothing to list, or one that couldn't load. An empty screen has the
 * tortoise and the hare above the words, as far as there is room; a failed one has a warning sign.
 */
@Composable
fun EmptyState(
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
    val playing = if (isError) null else rememberPlayingScene()
    var headerHeight by remember { mutableIntStateOf(0) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        // With little height, as above a keyboard, the words matter more than the picture
        val hasRoomForIcon = maxHeight >= ROOM_FOR_ICON
        val height = constraints.maxHeight
        val words: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp)
                    .padding(bottom = BOTTOM_SPACE),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isError && hasRoomForIcon) {
                    IconTile(
                        icon = SpendlyIcons.Warning,
                        size = 76.dp,
                        tint = scheme.error,
                        background = scheme.errorContainer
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
                            .padding(top = if (isError && hasRoomForIcon) 20.dp else 4.dp)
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = if (header == null) Arrangement.Center else Arrangement.spacedBy(HEADER_GAP)
        ) {
            header?.let { Box(Modifier.onSizeChanged { headerHeight = it.height }) { it() } }
            if (playing == null) {
                words()
            } else {
                SceneAbove(
                    playing = playing,
                    height = {
                        if (header == null) height else height - headerHeight - HEADER_GAP.roundToPx()
                    },
                    words = words
                )
            }
        }
    }
}

/** The scene above the words, as large as the height they leave over allows, or not at all. */
@Composable
private fun SceneAbove(playing: PlayingScene, height: Density.() -> Int, words: @Composable () -> Unit) {
    // The picture is only composed when there is room, so a screen reader never meets a hidden one
    SubcomposeLayout(
        Modifier
            .fillMaxWidth()
            .semantics { isTraversalGroup = true }
    ) { constraints ->
        val width = constraints.maxWidth
        val text = subcompose(Slot.WORDS, words).single().measure(constraints.copy(minHeight = 0))
        val gap = SCENE_GAP.roundToPx()
        val widest = ((width - SCENE_SIDES.roundToPx() * 2) * SCENE_HEIGHT / SCENE_WIDTH).toInt()
        val tall = pictureHeight(
            spare = height() - text.height - gap - BAR_CLEARANCE.roundToPx(),
            tallest = minOf(SCENE_TALLEST.roundToPx(), widest),
            shortest = SCENE_SHORTEST.roundToPx()
        )
        val wide = (tall * SCENE_WIDTH / SCENE_HEIGHT).toInt()
        val picture = if (tall == 0) {
            null
        } else {
            subcompose(Slot.PICTURE) { ScenePicture(playing) }.single().measure(Constraints.fixed(wide, tall))
        }
        val top = if (picture == null) 0 else tall + gap
        layout(width, top + text.height) {
            picture?.placeRelative((width - wide) / 2, 0)
            text.placeRelative(0, top)
        }
    }
}

private enum class Slot { WORDS, PICTURE }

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
            title = stringResource(R.string.empty_no_transactions_title),
            description = stringResource(R.string.empty_no_transactions_desc)
        )
    }
}
