package dev.lanthoor.spendly.ui.components.scenes

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A scene plays for this long, then stays in the pose it ends in. */
internal const val SCENE_SECONDS = 5f

/** What the tortoise and the hare get up to on an empty page. */
internal enum class Scene { NAP, JUGGLE, KITE, HIDE_AND_SEEK }

/** Picks a scene at random, never the one picked just before. */
internal class ScenePicker(private val random: Random = Random.Default) {
    private var last: Scene? = null

    fun next(): Scene = Scene.entries.filter { it != last }.random(random).also { last = it }
}

/**
 * How tall the picture can be, when [spare] height is left after the words and the button. It shrinks
 * from [tallest] to [shortest], and below that there is no picture.
 */
internal fun pictureHeight(spare: Int, tallest: Int, shortest: Int): Int =
    if (spare < shortest) 0 else minOf(spare, tallest)

/** How far [seconds] is from [start] to [end], from 0 to 1, slow at both ends. */
internal fun between(seconds: Float, start: Float, end: Float): Float {
    val part = ((seconds - start) / (end - start)).coerceIn(0f, 1f)
    return 0.5f - 0.5f * cos(PI.toFloat() * part)
}

internal data class Spot(val x: Float, val y: Float)

private const val JUGGLE_X = 66f
private const val JUGGLE_Y = 42f
private const val JUGGLE_WIDTH = 24f
private const val JUGGLE_HEIGHT = 17f
private const val JUGGLE_TURN_SECONDS = 1.1f
private const val FALL_FROM = 2.6f
private const val FALL_UNTIL = 3.5f
private const val FALL_ARC = 34f

/** Where the dropped carrot comes to rest, on top of the shell. */
private val ON_SHELL = Spot(160f, 68f)

/** Where the carrot rests in the hare's paws once the juggling is over, by [index]. */
private fun inPaws(index: Int) = Spot(70f + 9f * index, 80f)

/**
 * Where juggled carrot [index] of three is. The first two go round and land in the hare's paws; the
 * last one is dropped on the tortoise.
 */
internal fun juggledCarrot(index: Int, seconds: Float): Spot {
    val isDropped = index == 2
    fun round(at: Float): Spot {
        val angle = 2 * PI.toFloat() * (at / JUGGLE_TURN_SECONDS + index / 3f)
        return Spot(JUGGLE_X + JUGGLE_WIDTH * cos(angle), JUGGLE_Y + JUGGLE_HEIGHT * sin(angle))
    }
    if (seconds <= FALL_FROM) return round(seconds)
    val from = round(FALL_FROM)
    val to = if (isDropped) ON_SHELL else inPaws(index)
    val part = ((seconds - FALL_FROM) / (FALL_UNTIL - FALL_FROM)).coerceIn(0f, 1f)
    val arc = if (isDropped) FALL_ARC * sin(PI.toFloat() * part) else 0f
    return Spot(from.x + (to.x - from.x) * part, from.y + (to.y - from.y) * part - arc)
}

/** True once the dropped carrot has landed. */
internal fun hasLanded(seconds: Float): Boolean = seconds >= FALL_UNTIL
