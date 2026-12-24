package dev.lanthoor.spendly.ui.screens.dashboard.race

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val HOLD_STILL_UNTIL = 0.6f
private const val HEART_SECONDS = 3.4f
private const val BLINK_SECONDS = 3.6f

/** Goes 0, 1, 0 once per [seconds], slow at both ends. */
internal fun pulse(time: Float, seconds: Float): Float = 0.5f - 0.5f * cos(TAU * time / seconds)

private fun ease(value: Float): Float = 0.5f - 0.5f * cos(PI.toFloat() * value.coerceIn(0f, 1f))

/** Rises from 0 to 1 at [peak] of the way through, then falls back to 0. */
internal fun riseAndFall(progress: Float, peak: Float): Float =
    if (progress < peak) progress / peak else (1 - progress) / (1 - peak)

/** Lifts the carrot for a bite: still at first, up at [top] of the cycle, down again at the end. */
internal fun biteLift(time: Float, seconds: Float, top: Float): Float {
    val p = wrap(time / seconds)
    return when {
        p < HOLD_STILL_UNTIL -> 0f
        p < top -> ease((p - HOLD_STILL_UNTIL) / (top - HOLD_STILL_UNTIL))
        else -> ease((1 - p) / (1 - top))
    }
}

/** One moment of a heart that fades in while it grows and floats up ([rise] 0 to 1), then fades out. */
internal data class HeartMoment(val rise: Float, val growth: Float, val alpha: Float)

internal fun heartMoment(seconds: Float): HeartMoment {
    val p = wrap(seconds / HEART_SECONDS)
    val rise = 1 - (1 - p) * (1 - p)
    val alpha = when {
        p < 0.25f -> p / 0.25f
        p < 0.65f -> 1f
        else -> (1 - p) / 0.35f
    }
    return HeartMoment(rise, growth = 0.3f + 0.7f * rise, alpha = alpha)
}

/** How far an eye is open: 1 except for a quick blink. */
internal fun eyeOpen(time: Float): Float {
    val p = wrap(time / BLINK_SECONDS)
    return if (p > 0.94f) 0.1f + 0.9f * abs(p - 0.97f) / 0.03f else 1f
}

/** Size of the "Too slow!" bubble over its 2.4 second cycle: pops up, stays, then shrinks away. */
internal fun bubbleScale(seconds: Float?): Float {
    if (seconds == null) return 1f
    val p = wrap(seconds / 2.4f)
    return when {
        p < 0.12f -> 0f
        p < 0.22f -> 1.12f * sin((p - 0.12f) / 0.1f * PI.toFloat() / 2)
        p < 0.28f -> 1.12f - 0.12f * (p - 0.22f) / 0.06f
        p < 0.9f -> 1f
        else -> (1 - p) / 0.1f
    }
}

/** Left edges of both amounts above the race. */
internal data class CalloutPlaces(val tortoise: Float, val hare: Float)

/**
 * Centres each amount above its animal. They move apart when the animals are close together, and
 * stay between 0 and [width] while there is room for both.
 */
internal fun placeCallouts(
    width: Int,
    gap: Int,
    tortoiseTarget: Float,
    hareTarget: Float,
    tortoiseWidth: Int,
    hareWidth: Int
): CalloutPlaces {
    val isTortoiseFirst = tortoiseTarget < hareTarget
    val firstWidth = if (isTortoiseFirst) tortoiseWidth else hareWidth
    val secondWidth = if (isTortoiseFirst) hareWidth else tortoiseWidth
    val first = (minOf(tortoiseTarget, hareTarget) - firstWidth / 2f)
        .coerceIn(0f, (width - secondWidth - gap - firstWidth).toFloat().coerceAtLeast(0f))
    val second = (maxOf(tortoiseTarget, hareTarget) - secondWidth / 2f)
        .coerceAtMost((width - secondWidth).toFloat())
        .coerceAtLeast(first + firstWidth + gap)
    return if (isTortoiseFirst) CalloutPlaces(first, second) else CalloutPlaces(second, first)
}
