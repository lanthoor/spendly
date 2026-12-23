package dev.lanthoor.spendly.ui.screens.dashboard.race

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos

private const val SEAT_Y = 117.5f
private const val HARE_X = 76f
private const val HARE_SCALE = 1.32f
private const val TORTOISE_X = 233f
private const val TORTOISE_SCALE = 1.24f
private const val HEART_MIDDLE_Y = 6.35f
private const val HEART_SECONDS = 3.4f
private const val CRUMB_SECONDS = 1.3f
private const val CRUMB_FALL = 22f
private const val HOLD_STILL_UNTIL = 0.6f

private val CarrotOrange = Color(0xFFF08A3C)
private val CarrotLine = Color(0xFFC9651F)
private val LeafDark = Color(0xFF7FB35A)
private val LeafLight = Color(0xFF9CCB6E)
private val HeartPink = Color(0xFFFF7E8E)

/** Goes 0, 1, 0 once per [seconds], slow at both ends. */
private fun pulse(time: Float, seconds: Float): Float = 0.5f - 0.5f * cos(TAU * time / seconds)

private fun ease(value: Float): Float = 0.5f - 0.5f * cos(PI.toFloat() * value.coerceIn(0f, 1f))

/** Lifts the carrot for a bite: still at first, up at [top] of the cycle, down again at the end. */
internal fun biteLift(time: Float, seconds: Float, top: Float): Float {
    val p = wrap(time / seconds)
    return when {
        p < HOLD_STILL_UNTIL -> 0f
        p < top -> ease((p - HOLD_STILL_UNTIL) / (top - HOLD_STILL_UNTIL))
        else -> ease((1 - p) / (1 - top))
    }
}

/**
 * The tortoise and the hare sitting together, eating carrots. Shown when nothing came in and nothing
 * was spent. Null [seconds] draws a still picture with the hearts in place and no crumbs.
 */
internal fun DrawScope.drawFriends(colors: SceneColors, seconds: Float?) {
    val time = seconds ?: 0f
    drawPath(FriendsPaths.hill, colors.hills)
    stroke(colors.ground, 2.5f, 0f, GROUND_Y, LANE_WIDTH, GROUND_Y)
    grass(14f, 8f, colors.grass)
    grass(28f, 6f, colors.grass)
    grass(288f, 7f, colors.grass)
    stroke(colors.pebbles, 1.6f, 40f, 123f, 52f, 123f)
    stroke(colors.pebbles, 1.6f, 150f, 123f, 158f, 123f)
    stroke(colors.pebbles, 1.6f, 238f, 123f, 252f, 123f)
    drawEdgeFade(colors)

    at(HARE_X, SEAT_Y, scaleX = HARE_SCALE, scaleY = HARE_SCALE) { drawSittingHare(time) }
    at(TORTOISE_X, SEAT_Y, scaleX = -TORTOISE_SCALE, scaleY = TORTOISE_SCALE) { drawSittingTortoise(time) }
    at(127f, 113f, 3f) { drawCarrot(FriendsPaths.wholeCarrot, FriendsPaths.wholeCarrotLines) }
    at(151f, 105.5f, 172f) { drawCarrot(FriendsPaths.wholeCarrot, FriendsPaths.wholeCarrotLines) }

    drawHeart(160f, 40f, 1f, seconds)
    drawHeart(172f, 52f, 0.62f, seconds?.plus(1.7f))
    if (seconds != null) {
        drawCrumb(107f, 67f, time)
        drawCrumb(111f, 69f, time + 0.5f)
        drawCrumb(184f, 96f, time + 0.3f)
        drawCrumb(181f, 95f, time + 0.9f)
    }
}

private fun DrawScope.drawCarrot(body: Path, lines: Path) {
    line(FriendsPaths.leaves, LeafDark, 2.2f)
    line(FriendsPaths.middleLeaf, LeafLight, 2.2f)
    drawPath(body, CarrotOrange)
    line(lines, CarrotLine, 1.1f)
}

private fun wagAngle(time: Float, seconds: Float): Float = -10f + 22f * pulse(time, seconds)

/** Faces right, with the ground at y 0. */
private fun DrawScope.drawSittingHare(time: Float) {
    at(-17f, -9f, wagAngle(time, 0.9f)) { oval(-3f, -1f, 5.4f, 5f, Color.White) }
    box(6f, -5f, 19f, 5f, 2.5f, HareShade)
    drawPath(FriendsPaths.hareBody, HareCoat)
    drawPath(FriendsPaths.hareBelly, HareLight)
    drawPath(FriendsPaths.hareHaunch, HareCoat)
    line(FriendsPaths.hareHaunchLine, Color(0xFFBE9468), 1.2f)
    box(-3f, -5.2f, 22f, 5.2f, 2.6f, HareCoat)
    oval(16f, -2.4f, 2.6f, 2f, HareLight)

    val chew = pulse(time, 0.42f)
    at(5f, -40f + 0.9f * chew, 1.6f * chew) {
        at(1f, -4f) { drawHareFace(earAngle = 0f, farEarAngle = 0f, face = Face.CALM, time = time) }
    }
    val lift = biteLift(time, 2.6f, 0.78f)
    at(-1.6f * lift, -lift) {
        line(FriendsPaths.hareFarArm, HareShade, 5f)
        at(38f, -36f, -158f) { drawCarrot(FriendsPaths.hareCarrot, FriendsPaths.hareCarrotLines) }
        line(FriendsPaths.hareNearArm, HareCoat, 5.4f)
        oval(29.5f, -34f, 3.4f, 3.1f, HareCoat)
    }
}

/** Faces right, with the ground at y 0. The scene mirrors it so that it looks at the hare. */
private fun DrawScope.drawSittingTortoise(time: Float) {
    at(-25f, -6f, wagAngle(time, racePace(RaceMood.FRIENDS).tortoiseStride)) {
        drawPath(RacePaths.tortoiseTail, TortoiseSkin)
        line(RacePaths.tortoiseTail, TortoiseSkin, 2f)
    }
    oval(-17f, -3.5f, 7f, 3.6f, TortoiseShade)
    oval(13f, -3f, 8f, 3.2f, TortoiseSkin)

    val chew = pulse(time, 1.1f)
    at(21f, -21f + 1.1f * chew, 2.4f * chew) { drawTortoiseFace(Face.CALM, time) }
    at(-2f, -12.5f, -13f) {
        box(-22f, 1f, 45f, 7f, 3.5f, TortoiseLight)
        drawShell()
    }
    val lift = biteLift(time, 4.4f, 0.8f)
    at(-1.8f * lift, -0.8f * lift) {
        line(FriendsPaths.tortoiseFarArm, TortoiseShade, 6f)
        at(58f, -17f, -164f) { drawCarrot(FriendsPaths.tortoiseCarrot, FriendsPaths.tortoiseCarrotLines) }
        line(FriendsPaths.tortoiseNearArm, TortoiseSkin, 6.6f)
        oval(47f, -14f, 3.9f, 3.5f, TortoiseSkin)
    }
}

/** Fades in while it grows and floats up, then fades out. */
private fun DrawScope.drawHeart(x: Float, y: Float, size: Float, seconds: Float?) {
    if (seconds == null) {
        at(x, y, scaleX = size, scaleY = size) { drawPath(FriendsPaths.heart, HeartPink) }
        return
    }
    val p = wrap(seconds / HEART_SECONDS)
    val rise = 1 - (1 - p) * (1 - p)
    val alpha = when {
        p < 0.25f -> p / 0.25f
        p < 0.65f -> 1f
        else -> (1 - p) / 0.35f
    }
    val growth = 0.3f + 0.7f * rise
    at(x, y, scaleX = size, scaleY = size) {
        at(0f, HEART_MIDDLE_Y + 10f - 30f * rise, scaleX = growth, scaleY = growth) {
            at(0f, -HEART_MIDDLE_Y) { drawPath(FriendsPaths.heart, HeartPink, alpha = alpha) }
        }
    }
}

private fun DrawScope.drawCrumb(x: Float, y: Float, time: Float) {
    val p = wrap(time / CRUMB_SECONDS)
    val alpha = if (p < 0.15f) p / 0.15f else (1 - p) / 0.85f
    drawCircle(CarrotOrange, 1.3f, Offset(x, y + CRUMB_FALL * p * p), alpha)
}

/** Every fixed shape of the picnic, built once. */
private object FriendsPaths {
    val hill = path("M0 118V104C24 104 26 80 58 80S92 100 120 100S158 86 188 86S228 104 252 102S284 92 300 92V118z")
    val heart = path(
        "M0 3.5C-2.5 -2 -10 -0.5 -7.5 5.5C-6 9 -2 11 0 13C2 11 6 9 7.5 5.5C10 -0.5 2.5 -2 0 3.5z"
    )
    val leaves = path("M-1 -1Q-6 -6 -11 -5.5M-1 1Q-7 3 -11 5.5")
    val middleLeaf = path("M-1 0Q-7 -1 -13 0")
    val wholeCarrot = path(
        "M0 -4.2C7 -5.2 17 -2.6 22.5 -0.7Q24 0 22.5 0.7C17 2.6 7 5.2 0 4.2C-2.6 2.6 -2.6 -2.6 0 -4.2z"
    )
    val wholeCarrotLines = path("M5 -4v2.6M10 3.8v-2.3M15 -2.5v1.8")
    val hareCarrot = bittenCarrot(length = 16f)
    val hareCarrotLines = bittenCarrotLines(length = 16f)
    val tortoiseCarrot = bittenCarrot(length = 19f)
    val tortoiseCarrotLines = bittenCarrotLines(length = 19f)

    val hareBody = smoothPath(
        points(
            -19f, -10f, -17f, -19f, -11f, -28f, -3f, -36f, 5f, -38f, 10f, -33f,
            11f, -24f, 10f, -14f, 9f, -4f, 2f, 0f, -11f, 0f, -17f, -3f
        )
    )
    val hareBelly = smoothPath(
        points(6f, -32f, 10.5f, -26f, 10.5f, -15f, 8f, -6f, 3f, -6f, 2f, -16f, 2.5f, -26f)
    )
    val hareHaunch = smoothPath(
        points(-15f, -8f, -12f, -17f, -3f, -19f, 5f, -14f, 7f, -6f, 3f, 0f, -9f, 0f)
    )
    val hareHaunchLine = path("M-9 -16.5C-3 -20.5 5 -15.5 6 -8")
    val hareFarArm = path("M6 -29Q15 -22 29 -36")
    val hareNearArm = path("M3 -28Q12 -17 28.5 -32.5")
    val tortoiseFarArm = path("M20 -13Q32 -6 44 -14")
    val tortoiseNearArm = path("M17 -10Q31 1 46 -12.5")

    /** Leaves at the left, bitten end at the right. */
    private fun bittenCarrot(length: Float): Path {
        val half = 4.4f - length * 0.11f
        return Path().apply {
            moveTo(0f, -4.2f)
            cubicTo(3f, -5.6f, length * 0.6f, -half - 0.6f, length, -half)
            quadraticTo(length - 2.6f, -half / 2, length - 0.4f, 0f)
            quadraticTo(length - 2.6f, half / 2, length, half)
            cubicTo(length * 0.6f, half + 0.6f, 3f, 5.6f, 0f, 4.2f)
            cubicTo(-2.6f, 2.6f, -2.6f, -2.6f, 0f, -4.2f)
            close()
        }
    }

    private fun bittenCarrotLines(length: Float): Path =
        path("M5 -4v2.6M${length * 0.5f} 4v-2.4M${length * 0.72f} -3v2")
}
