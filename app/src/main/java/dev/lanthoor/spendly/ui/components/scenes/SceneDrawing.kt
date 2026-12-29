package dev.lanthoor.spendly.ui.components.scenes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.lanthoor.spendly.ui.screens.dashboard.race.Face
import dev.lanthoor.spendly.ui.screens.dashboard.race.GROUND_Y
import dev.lanthoor.spendly.ui.screens.dashboard.race.HareCoat
import dev.lanthoor.spendly.ui.screens.dashboard.race.HareShade
import dev.lanthoor.spendly.ui.screens.dashboard.race.RaceMood
import dev.lanthoor.spendly.ui.screens.dashboard.race.SceneColors
import dev.lanthoor.spendly.ui.screens.dashboard.race.TortoiseSkin
import dev.lanthoor.spendly.ui.screens.dashboard.race.at
import dev.lanthoor.spendly.ui.screens.dashboard.race.box
import dev.lanthoor.spendly.ui.screens.dashboard.race.drawHareFace
import dev.lanthoor.spendly.ui.screens.dashboard.race.drawSittingHareBody
import dev.lanthoor.spendly.ui.screens.dashboard.race.drawTortoise
import dev.lanthoor.spendly.ui.screens.dashboard.race.drawWholeCarrot
import dev.lanthoor.spendly.ui.screens.dashboard.race.grass
import dev.lanthoor.spendly.ui.screens.dashboard.race.line
import dev.lanthoor.spendly.ui.screens.dashboard.race.oval
import dev.lanthoor.spendly.ui.screens.dashboard.race.path
import dev.lanthoor.spendly.ui.screens.dashboard.race.stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.tan

/** A scene is drawn in units: this wide and tall, with the ground at y 118. */
internal const val SCENE_WIDTH = 240f
internal const val SCENE_HEIGHT = 130f

private const val SITTING_Y = 117.5f
private const val STANDING_PHASE = 0.15f
private const val FOOT_ABOVE_GROUND = 4.7f
private const val SEESAW_Y = 102f
private const val RAIN_DROPS = 7
private const val BOARD_SQUARES = 6

private val Gold = Color(0xFFF6CF74)
private val GoldDark = Color(0xFFE0AE45)
private val KiteBlue = Color(0xFF9BD6F2)

/** Draws [scene] as it is [seconds] after it began. */
internal fun DrawScope.drawScene(scene: Scene, seconds: Float, colors: SceneColors) {
    stroke(colors.ground, 2.5f, 14f, GROUND_Y, SCENE_WIDTH - 14f, GROUND_Y)
    grass(28f, 7f, colors.grass)
    grass(214f, 8f, colors.grass)
    stroke(colors.pebbles, 1.6f, 52f, 123f, 64f, 123f)
    stroke(colors.pebbles, 1.6f, 170f, 123f, 180f, 123f)
    when (scene) {
        Scene.NAP -> drawNap(seconds, colors)
        Scene.JUGGLE -> drawJuggling(seconds)
        Scene.KITE -> drawKite(seconds, colors)
        Scene.HIDE_AND_SEEK -> drawHideAndSeek(seconds)
        Scene.SEESAW -> drawSeesaw(seconds)
        Scene.UMBRELLA -> drawUmbrella(seconds, colors)
        Scene.BOARD_GAME -> drawBoardGame(seconds)
        Scene.CARROT_TOWER -> drawCarrotTower(seconds)
    }
}

/** A tortoise standing still, [size] times as large as in the race. A negative [facing] looks left. */
private fun DrawScope.standingTortoise(
    x: Float,
    size: Float,
    facing: Float,
    face: Face,
    seconds: Float,
    feet: Float = GROUND_Y
) {
    val mood = when (face) {
        Face.SULK -> RaceMood.EXPENSES_AHEAD
        else -> RaceMood.COMFORTABLE
    }
    at(x, feet - FOOT_ABOVE_GROUND * size, scaleX = size * facing, scaleY = size) {
        drawTortoise(STANDING_PHASE, seconds, mood)
    }
}

/** A sitting hare, with its head tilted by [tilt] degrees and arms reaching to ([handX], [handY]). */
private fun DrawScope.sittingHare(
    face: Face,
    seconds: Float,
    tilt: Float = 0f,
    ears: Float = 0f,
    handX: Float = 17f,
    handY: Float = -16f
) {
    drawSittingHareBody(tailAngle = -10f)
    at(6f, -42f, tilt) { at(0f, -2f) { drawHareFace(ears, ears, face, seconds) } }
    stroke(HareShade, 5f, 6f, -29f, handX + 2f, handY - 3f)
    stroke(HareCoat, 5.4f, 3f, -27f, handX, handY)
    oval(handX, handY, 3.4f, 3.1f, HareCoat)
}

/** The hare dozes off against the tortoise's shell. */
private fun DrawScope.drawNap(seconds: Float, colors: SceneColors) {
    val lean = between(seconds, 0.6f, 2.4f)
    standingTortoise(150f, 1.5f, facing = 1f, Face.CALM, seconds)
    at(98f + 8f * lean, SITTING_Y, 16f * lean, scaleX = 1.2f, scaleY = 1.2f) {
        sittingHare(
            face = if (seconds < 2.2f) Face.CALM else Face.ASLEEP,
            seconds = seconds,
            tilt = -14f * lean,
            ears = -28f * lean
        )
    }
    listOf(Triple(62f, 52f, 6f), Triple(50f, 36f, 8f), Triple(36f, 17f, 11f)).forEachIndexed { index, (x, y, size) ->
        val shown = between(seconds, 2.4f + 0.7f * index, 3.1f + 0.7f * index)
        if (shown > 0f) {
            val ink = colors.dust.copy(alpha = shown)
            stroke(ink, 2f, x, y, x + size, y, x, y + size, x + size, y + size)
        }
    }
}

/** The hare juggles three carrots and drops one on the tortoise. */
private fun DrawScope.drawJuggling(seconds: Float) {
    val landed = hasLanded(seconds)
    standingTortoise(166f, 1.35f, facing = -1f, if (landed) Face.SULK else Face.CALM, seconds)
    val reach = if (seconds < 3.4f) 5f * sin(seconds * 11f) else 0f
    at(56f, SITTING_Y, scaleX = 1.2f, scaleY = 1.2f) {
        sittingHare(Face.CALM, seconds, handX = 20f, handY = -30f + reach)
    }
    repeat(3) { index ->
        val spot = juggledCarrot(index, seconds)
        val turn = if (index == 2 && landed) 8f else 70f * index + if (seconds < 2.6f) 160f * seconds else 0f
        at(spot.x, spot.y, turn) { at(-11f, 0f) { drawWholeCarrot() } }
    }
}

/** The tortoise flies a kite, and the wind lifts the hare, who is hanging on to the string. */
private fun DrawScope.drawKite(seconds: Float, colors: SceneColors) {
    val rise = between(seconds, 0.2f, 1.8f)
    val lift = between(seconds, 1.8f, 3.6f)
    val sway = if (seconds < SCENE_SECONDS) 4f * sin(seconds * 3f) * (1f - between(seconds, 3.6f, 5f)) else 0f
    val kiteX = 190f + sway
    val kiteY = 62f - 38f * rise
    val handX = 74f
    val handY = 96f
    // Where the hare holds on, part of the way up the string
    val gripX = handX + (kiteX - handX) * 0.68f
    val gripY = handY + (kiteY - handY) * 0.68f - 6f * lift

    standingTortoise(46f, 1.3f, facing = 1f, if (lift > 0.5f) Face.SCARED else Face.CALM, seconds)
    stroke(colors.dust, 1.3f, handX, handY, gripX, gripY, kiteX, kiteY + 8f)
    at(kiteX, kiteY, 14f + sway) {
        drawPath(ScenePaths.kite, Gold)
        line(ScenePaths.kiteSticks, GoldDark, 1.4f)
        line(ScenePaths.kiteTail, colors.dust, 1.2f)
        oval(-5f, 29f, 3.6f, 1.8f, KiteBlue)
        oval(3f, 38f, 3.6f, 1.8f, KiteBlue)
    }
    val hareY = SITTING_Y + (gripY + 36f - SITTING_Y) * lift
    at(gripX - 26f * 1.05f, hareY, -10f * lift, scaleX = 1.05f, scaleY = 1.05f) {
        sittingHare(
            face = if (lift > 0.1f) Face.SCARED else Face.CALM,
            seconds = seconds,
            ears = -20f * lift,
            handX = 26f,
            handY = (gripY - hareY) / 1.05f
        )
    }
}

/** The hare hides behind the shell while the tortoise looks the wrong way. Its ears give it away. */
private fun DrawScope.drawHideAndSeek(seconds: Float) {
    val duck = between(seconds, 1.6f, 2.3f) - between(seconds, 3.2f, 4.1f)
    val twitch = if (seconds > 4.1f && seconds < 4.8f) 7f * sin((seconds - 4.1f) * 18f) else 0f
    at(104f, 52f + 26f * duck) { at(0f, 0f, scaleX = 1.25f, scaleY = 1.25f) { drawHareFace(14f + twitch, -4f, Face.CALM, seconds) } }
    val looking = if (seconds > 1.4f && seconds < 3f) -1f else 1f
    standingTortoise(124f, 1.75f, facing = looking, Face.CALM, seconds)
}

/** The tortoise steps on the low-slung end of a seesaw, and the hare shoots up. */
private fun DrawScope.drawSeesaw(seconds: Float) {
    val tilt = seesawTilt(seconds)
    val flight = hareFlight(seconds)
    val slope = tan(tilt * PI.toFloat() / 180f)
    // The tortoise walks up to the left end, then stands on it
    val step = between(seconds, 0.3f, 1.4f)
    val tortoiseX = 28f + 36f * step
    val feet = if (step < 1f) GROUND_Y else SEESAW_Y - 3f - 56f * slope
    drawPath(ScenePaths.fulcrum, GoldDark)
    at(120f, SEESAW_Y, tilt) { stroke(Gold, 5f, -74f, 0f, 74f, 0f) }
    standingTortoise(tortoiseX, 1.15f, facing = 1f, Face.CALM, seconds, feet)
    at(170f, SEESAW_Y - 3f + 50f * slope - flight, -0.5f * flight) {
        sittingHare(
            face = if (seconds > 1.6f) Face.SCARED else Face.CALM,
            seconds = seconds,
            ears = -0.8f * flight
        )
    }
}

/** It rains on the hare only, while the tortoise holds an umbrella. */
private fun DrawScope.drawUmbrella(seconds: Float, colors: SceneColors) {
    val cloud = 40f + 24f * between(seconds, 0f, 1.4f)
    at(cloud, 22f) {
        oval(-12f, 4f, 13f, 9f, colors.dust)
        oval(2f, -2f, 15f, 12f, colors.dust)
        oval(16f, 5f, 12f, 8f, colors.dust)
    }
    if (seconds > 1.2f) {
        repeat(RAIN_DROPS) { index ->
            val fall = (seconds * 1.6f + index * 0.37f) % 1f
            at(cloud - 18f + 6f * index, 34f + 62f * fall) { stroke(KiteBlue, 2f, 0f, 0f, -1.5f, 6f) }
        }
    }
    at(62f, SITTING_Y, scaleX = 1.15f, scaleY = 1.15f) {
        val wet = between(seconds, 1.4f, 2.6f)
        sittingHare(if (wet > 0.5f) Face.SULK else Face.CALM, seconds, tilt = 12f * wet, ears = 70f * wet)
    }
    standingTortoise(168f, 1.35f, facing = -1f, Face.CALM, seconds)
    stroke(Gold, 2.4f, 150f, 100f, 164f, 46f)
    drawPath(ScenePaths.umbrella, Gold)
    line(ScenePaths.umbrellaRibs, GoldDark, 1.2f)
}

/** They play a board game. The tortoise takes ages, and the hare taps its foot. */
private fun DrawScope.drawBoardGame(seconds: Float) {
    at(56f, SITTING_Y, scaleX = 1.2f, scaleY = 1.2f) {
        val waited = between(seconds, 1.5f, 2.5f)
        sittingHare(if (waited > 0.5f) Face.SULK else Face.CALM, seconds, tilt = 8f * waited)
        val tap = if (seconds < SCENE_SECONDS) abs(sin(seconds * 8f)) else 1f
        at(12f, -4f, -28f * tap * waited) { box(0f, -2.6f, 15f, 5.2f, 2.6f, HareCoat) }
    }
    standingTortoise(186f, 1.3f, facing = -1f, Face.CALM, seconds)
    box(96f, 100f, 48f, 7f, 2f, Gold)
    repeat(BOARD_SQUARES) { if (it % 2 == 0) box(96f + 8f * it, 100f, 8f, 7f, 0f, GoldDark) }
    stroke(GoldDark, 4f, 102f, 108f, 100f, 117f, 138f, 108f, 140f, 117f)
    oval(104f, 96f, 4f, 4f, KiteBlue)
    oval(122f, 96f, 4f, 4f, Color.White)
    // The tortoise's piece, hovering while it thinks
    val hover = sin(seconds * 1.3f)
    stroke(TortoiseSkin, 6f, 172f, 103f, 154f, 88f, 136f + 5f * hover, 72f - 3f * abs(hover))
    oval(134f + 5f * hover, 68f - 3f * abs(hover), 4f, 4f, Color.White)
}

/** The hare stacks carrots into a tower while the tortoise watches, and it falls. */
private fun DrawScope.drawCarrotTower(seconds: Float) {
    val fallen = seconds > 3.4f
    at(56f, SITTING_Y, scaleX = 1.2f, scaleY = 1.2f) {
        sittingHare(
            face = if (fallen) Face.SCARED else Face.CALM,
            seconds = seconds,
            ears = if (fallen) -24f else 0f,
            handY = if (seconds < 2.4f) -22f - 6f * abs(sin(seconds * 8f)) else -16f
        )
    }
    standingTortoise(190f, 1.25f, facing = -1f, Face.CALM, seconds)
    repeat(TOWER_CARROTS) { index ->
        val spot = towerCarrot(index, seconds) ?: return@repeat
        val turn = if (fallen) 27f * (index % 3 - 1) else 0f
        at(spot.x, spot.y, turn) { at(-11f, 0f) { drawWholeCarrot() } }
    }
}

private object ScenePaths {
    val fulcrum = path("M120 102L132 117H108z")
    val umbrella = path("M128 52C132 28 196 24 202 50Q190 42 178 49Q166 41 154 49Q142 42 128 52z")
    val umbrellaRibs = path("M165 30Q154 36 154 49M165 30Q178 36 178 49")
    val kite = path("M0 -20L13 -3L0 18L-13 -3z")
    val kiteSticks = path("M0 -20V18M-13 -3H13")
    val kiteTail = path("M0 18Q-10 24 -5 29T3 38Q6 42 2 46")
}
