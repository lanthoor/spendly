package dev.lanthoor.spendly.ui.components.scenes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.screens.dashboard.race.SceneColors
import dev.lanthoor.spendly.ui.theme.spendlyColors

private const val MILLIS = 1000

/** One picker for the whole app, so two pages in a row don't show the same scene. */
private val picker = ScenePicker()

/** A scene and how far it has played. It outlives the picture, which may be hidden for lack of room. */
internal class PlayingScene(val scene: Scene) {
    val seconds = Animatable(0f)
}

/**
 * Picks a scene and plays it once. With the phone's "Remove animations" setting on, it goes straight
 * to the pose it ends in.
 */
@Composable
internal fun rememberPlayingScene(): PlayingScene {
    val playing = remember { PlayingScene(picker.next()) }
    LaunchedEffect(playing) {
        playing.seconds.animateTo(
            SCENE_SECONDS,
            tween((SCENE_SECONDS * MILLIS).toInt(), easing = LinearEasing)
        )
    }
    return playing
}

/** The scene on a card of the scheme's deep colour, on which the animals stand out in light and dark. */
@Composable
internal fun ScenePicture(playing: PlayingScene, modifier: Modifier = Modifier) {
    val hero = MaterialTheme.spendlyColors.hero
    val colors = remember(hero) {
        SceneColors(
            background = hero,
            hills = lerp(hero, Color.White, 0.11f),
            ground = lerp(hero, Color.White, 0.3f),
            grass = lerp(hero, Color.White, 0.36f),
            pebbles = lerp(hero, Color.White, 0.24f),
            dust = lerp(hero, Color.White, 0.7f)
        )
    }
    val description = stringResource(
        when (playing.scene) {
            Scene.NAP -> R.string.cd_scene_nap
            Scene.JUGGLE -> R.string.cd_scene_juggle
            Scene.KITE -> R.string.cd_scene_kite
            Scene.HIDE_AND_SEEK -> R.string.cd_scene_hide_and_seek
            Scene.SEESAW -> R.string.cd_scene_seesaw
            Scene.UMBRELLA -> R.string.cd_scene_umbrella
            Scene.BOARD_GAME -> R.string.cd_scene_board_game
            Scene.CARROT_TOWER -> R.string.cd_scene_carrot_tower
        }
    )
    Canvas(
        modifier
            // Read after the words and the button, though it is drawn above them
            .clearAndSetSemantics {
                contentDescription = description
                traversalIndex = 1f
            }
            .clip(RoundedCornerShape(24.dp))
            .background(hero)
    ) {
        val unit = size.width / SCENE_WIDTH
        scale(unit, unit, Offset.Zero) { drawScene(playing.scene, playing.seconds.value, colors) }
    }
}
