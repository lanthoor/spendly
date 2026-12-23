package dev.lanthoor.spendly.ui.screens.dashboard.race

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The lane is drawn in units: 300 wide, with the ground at y 118. */
internal const val LANE_WIDTH = 300f
internal const val GROUND_Y = 118f
private const val GROUND_REPEAT = 150f
/** The hills pass at a third of the speed of the ground, so they look far away. */
private const val HILL_SLOWDOWN = 3f
private const val HARE_FOOT_Y = 117.5f
private const val TORTOISE_FOOT_Y = 113.3f
private const val STILL_HARE_PHASE = 0.35f
private const val STILL_TORTOISE_PHASE = 0.15f

private val Outline = Color(0xFF2A211A)
internal val HareCoat = Color(0xFFD9B48A)
internal val HareShade = Color(0xFFB58A5C)
internal val HareLight = Color(0xFFF1DDC0)
private val HareEarPink = Color(0xFFEFB9A8)
internal val TortoiseSkin = Color(0xFFBFD27F)
internal val TortoiseShade = Color(0xFF97AE58)
internal val TortoiseLight = Color(0xFFDCE8AE)
private val ShellBase = Color(0xFFB9782F)
private val ShellLight = Color(0xFFE9B565)
private val ShellMid = Color(0xFFD9A04F)
private val ShellRim = Color(0xFF8F5C20)
private val ShellShine = Color(0xFFF6D79A)
private val SweatBlue = Color(0xFF9BD6F2)
private val TongueColor = Color(0xFFFF7E8E)
private val MouthDark = Color(0xFF6B1F1F)
private val Blush = Color(0xFFEFA58F)

internal class SceneColors(
    val background: Color,
    val hills: Color,
    val ground: Color,
    val grass: Color,
    val pebbles: Color,
    val dust: Color
)

internal enum class Face { CALM, STRAIN, SCARED, TAUNT, SULK }

internal fun DrawScope.line(path: Path, color: Color, width: Float) =
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

internal fun DrawScope.stroke(color: Color, width: Float, vararg xy: Float) {
    for (i in 0 until xy.size - 3 step 2) {
        drawLine(color, Offset(xy[i], xy[i + 1]), Offset(xy[i + 2], xy[i + 3]), width, StrokeCap.Round)
    }
}

internal fun DrawScope.oval(x: Float, y: Float, rx: Float, ry: Float, color: Color, alpha: Float = 1f) =
    drawOval(color, Offset(x - rx, y - ry), Size(rx * 2, ry * 2), alpha = alpha)

internal fun DrawScope.box(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))

private fun DrawScope.bone(length: Float, width: Float, color: Color) =
    drawLine(color, Offset.Zero, Offset(0f, length), width, StrokeCap.Round)

internal inline fun DrawScope.at(
    x: Float,
    y: Float,
    angle: Float = 0f,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    crossinline block: DrawScope.() -> Unit
) = withTransform({
    translate(x, y)
    if (angle != 0f) rotate(angle, Offset.Zero)
    if (scaleX != 1f || scaleY != 1f) scale(scaleX, scaleY, Offset.Zero)
}) { block() }

internal inline fun DrawScope.at(joint: Joint, crossinline block: DrawScope.() -> Unit) =
    at(joint.x, joint.y, joint.angle, block = block)

/**
 * Draws one moment of the race. [seconds] drives every movement; null draws a still picture for
 * people who turned animations off.
 */
internal fun DrawScope.drawRace(
    mood: RaceMood,
    positions: RacePositions,
    colors: SceneColors,
    seconds: Float?
) {
    val pace = racePace(mood)
    val isStill = seconds == null
    val time = seconds ?: 0f
    val harePhase = if (isStill) STILL_HARE_PHASE else time / pace.hareStride
    val tortoisePhase = if (isStill) STILL_TORTOISE_PHASE else time / pace.tortoiseStride

    drawGround(if (isStill) 0f else time * pace.groundSpeed, colors)
    if (mood == RaceMood.CLOSE) drawRush(positions, colors, time)
    at(positions.hare, HARE_FOOT_Y) {
        drawHare(harePhase, time, mood)
    }
    at(positions.tortoise, TORTOISE_FOOT_Y) {
        drawTortoise(tortoisePhase, time, mood)
    }
    if (mood == RaceMood.CLOSE) {
        drawSweat(positions.hare + 22, 72f, time, count = 3)
        drawSweat(positions.tortoise + 34, 76f, time, count = 3)
    } else if (mood == RaceMood.EXPENSES_AHEAD) {
        drawSweat(positions.tortoise + 32, 78f, time, count = 2)
    }
}

private fun DrawScope.drawGround(distance: Float, colors: SceneColors) {
    withTransform({ translate(-(distance / HILL_SLOWDOWN) % GROUND_REPEAT, 0f) }) {
        drawPath(RacePaths.hills, colors.hills)
    }
    stroke(colors.ground, 2.5f, 0f, GROUND_Y, LANE_WIDTH, GROUND_Y)
    withTransform({ translate(-distance % GROUND_REPEAT, 0f) }) {
        for (start in listOf(0f, GROUND_REPEAT, 2 * GROUND_REPEAT)) {
            grass(start + 14, 8f, colors.grass)
            grass(start + 71, 6f, colors.grass)
            grass(start + 112, 9f, colors.grass)
            stroke(colors.pebbles, 1.6f, start + 30, 123f, start + 40, 123f)
            stroke(colors.pebbles, 1.6f, start + 88, 123f, start + 94, 123f)
            stroke(colors.pebbles, 1.6f, start + 132, 123f, start + 144, 123f)
        }
    }
    drawEdgeFade(colors)
}

/** The scene fades into the card at both ends. This also hides the ground running past it. */
internal fun DrawScope.drawEdgeFade(colors: SceneColors) {
    val clear = colors.background.copy(alpha = 0f)
    val fade = LANE_WIDTH * 0.08f
    drawRect(
        Brush.horizontalGradient(listOf(colors.background, clear), 0f, fade),
        Offset(-1f, 80f),
        Size(fade + 1, 48f)
    )
    drawRect(
        Brush.horizontalGradient(listOf(clear, colors.background), LANE_WIDTH - fade, LANE_WIDTH),
        Offset(LANE_WIDTH - fade, 80f),
        Size(fade + 1, 48f)
    )
}

internal fun DrawScope.grass(x: Float, height: Float, color: Color) {
    stroke(color, 1.6f, x, GROUND_Y, x, GROUND_Y - height)
    stroke(color, 1.6f, x, GROUND_Y, x - 4, GROUND_Y - height + 3)
    stroke(color, 1.6f, x, GROUND_Y, x + 4, GROUND_Y - height + 3)
}

/** Dust behind both animals and speed lines behind the hare. */
private fun DrawScope.drawRush(positions: RacePositions, colors: SceneColors, time: Float) {
    for (x in listOf(positions.hare - 20, positions.tortoise - 24)) {
        for (delay in listOf(0f, 0.23f, 0.47f)) {
            val p = wrap((time + delay) / 0.7f)
            at(x - 22 * p, 118.8f - 7 * p, scaleX = 0.3f + 1.2f * p, scaleY = 0.3f + 1.2f * p) {
                oval(0f, -3.8f, 4.5f, 3.8f, colors.dust, alpha = 0.9f * (1 - p))
            }
        }
    }
    listOf(Triple(0f, 84f, 0f), Triple(6f, 94f, 0.2f), Triple(-2f, 103f, 0.38f)).forEach { (shift, y, delay) ->
        val p = wrap((time + delay) / 0.55f)
        val alpha = if (p < 0.4f) p / 0.4f else (1 - p) / 0.6f
        val x = positions.hare - 30 - shift + 8 - 24 * p
        drawLine(colors.dust.copy(alpha = alpha), Offset(x, y), Offset(x - 14, y), 1.8f, StrokeCap.Round)
    }
}

private fun DrawScope.drawSweat(x: Float, y: Float, time: Float, count: Int) {
    repeat(count) { i ->
        val p = wrap((time + (i + 1) * 0.283f) / 0.85f)
        val fall = p * p
        val alpha = if (p < 0.2f) p / 0.2f else (1 - p) / 0.8f
        val size = 0.4f + 0.6f * fall
        at(x - 4 * i - 15 * fall, y + 3 * (i % 2) + 9 * fall, scaleX = size, scaleY = size) {
            drawPath(RacePaths.drop, SweatBlue, alpha = alpha)
        }
    }
}

private fun DrawScope.drawHare(phase: Float, time: Float, mood: RaceMood) {
    val pose = harePose(if (mood == RaceMood.CLOSE) HareGait.RUN else HareGait.LOPE, phase)
    drawHareLeg(pose.far, isNear = false)
    at(pose.tail) { oval(-3f, -1f, 5.2f, 4.8f, Color.White) }
    at(0f, pose.bodyY, pose.pitch, scaleX = pose.stretch) {
        drawPath(RacePaths.hareBody, HareCoat)
        line(RacePaths.hareBelly, HareLight, 2.6f)
        line(RacePaths.hareBack, Color(0xFFE9CBA6), 1.6f)
    }
    drawHareLeg(pose.near, isNear = true)
    at(pose.head) {
        line(RacePaths.hareNeck, HareCoat, 14f)
        when (mood) {
            RaceMood.EXPENSES_AHEAD -> at(6f, 0f, scaleX = -1f) {
                at(0f, 0f, nod(time)) { at(5f, -6f) { drawHareFace(pose.earAngle, pose.farEarAngle, Face.TAUNT, time) } }
            }

            RaceMood.CLOSE -> at(5f + shake(time), -6f - shake(time) * 0.6f) {
                drawHareFace(pose.earAngle, pose.farEarAngle, Face.STRAIN, time)
            }

            else -> at(5f, -6f) { drawHareFace(pose.earAngle, pose.farEarAngle, Face.CALM, time) }
        }
    }
}

private fun nod(time: Float): Float = 1f + 4.8f * sin(2 * TAU * time / 1.2f - 1.4f)
private fun shake(time: Float): Float = 0.7f * sin(TAU * time / 0.16f)

private fun DrawScope.drawHareLeg(leg: HareLeg, isNear: Boolean) {
    val coat = if (isNear) HareCoat else HareShade
    val pad = if (isNear) HareLight else HareShade
    at(leg.hind.upper) {
        drawPath(RacePaths.hareThigh, coat)
        if (isNear) line(RacePaths.hareThighLine, Color(0xFFBE9468), 1.1f)
    }
    at(leg.hind.lower) { bone(13f, 5f, coat) }
    at(leg.hind.footX, leg.hind.footY, leg.footAngle) {
        box(-3.6f, -2f, 12.5f, 4.6f, 2.3f, coat)
        oval(6.3f, 0.4f, 2.3f, 1.9f, pad)
    }
    at(leg.fore.upper) { bone(9.4f, 5.4f, coat) }
    at(leg.fore.lower) {
        bone(10.4f, 3.8f, coat)
        oval(1.2f, 10.7f, 3f, 2f, pad)
    }
}

internal fun DrawScope.drawHareFace(earAngle: Float, farEarAngle: Float, face: Face, time: Float) {
    at(-3f, -8f, -26f + farEarAngle) { drawPath(RacePaths.hareEar, HareShade) }
    at(1f, -9f, -10f + earAngle) {
        drawPath(RacePaths.hareEar, HareCoat)
        drawPath(RacePaths.hareEarInner, HareEarPink)
    }
    drawPath(RacePaths.hareFace, HareCoat)
    drawPath(RacePaths.hareMuzzle, HareLight)
    oval(15.6f, -1.4f, 2.1f, 1.6f, Color(0xFFB9564D))
    drawEye(7f, -4f, face, time)
    line(RacePaths.hareWhiskers, Color(0xFF8A6A48), 0.6f)
    when (face) {
        Face.CALM -> {
            line(RacePaths.hareSmile, Outline, 1.2f)
            oval(2f, 1.5f, 2.6f, 1.8f, Blush, alpha = 0.7f)
        }

        Face.TAUNT -> {
            oval(11f, 4.2f, 4f, 2.6f, MouthDark)
            val length = 10f * (1.075f - 0.275f * cos(TAU * time / 0.3f))
            box(8.8f, 3.6f, 5f, length, 2.5f, TongueColor)
            oval(2f, 1.5f, 2.8f, 2f, Blush)
        }

        else -> drawGritMouth(12f, 3.5f)
    }
}

private fun DrawScope.drawTortoise(phase: Float, time: Float, mood: RaceMood) {
    val isDashing = mood == RaceMood.CLOSE
    val sway = 0.5f - 0.5f * cos(TAU * phase)
    drawTortoiseLeg(-13f, tortoiseLeg(phase + 0.25f, isDashing), TortoiseShade)
    drawTortoiseLeg(17f, tortoiseLeg(phase + 0.75f, isDashing), TortoiseShade)
    at(-24f, -9f, -10f + 22f * sway) {
        drawPath(RacePaths.tortoiseTail, TortoiseSkin)
        line(RacePaths.tortoiseTail, TortoiseSkin, 2f)
    }
    val tremble = if (isDashing) shake(time) else 0f
    at(22f + 3.4f * sway + tremble, -14.4f - 1.4f * sway, 3f - 7f * sway) {
        drawTortoiseFace(
            when (mood) {
                RaceMood.CLOSE -> Face.SCARED
                RaceMood.EXPENSES_AHEAD -> Face.SULK
                else -> Face.CALM
            },
            time
        )
    }
    val bob = 0.5f - 0.5f * cos(2 * TAU * phase)
    at(0f, -12f - 1.3f * bob, -1.2f + 2.4f * bob) { drawShell() }
    drawTortoiseLeg(-17f, tortoiseLeg(phase + 0.75f, isDashing), TortoiseSkin)
    drawTortoiseLeg(13f, tortoiseLeg(phase + 0.25f, isDashing), TortoiseSkin)
}

private fun DrawScope.drawTortoiseLeg(x: Float, pose: LegPose, color: Color) = at(x, -12f) {
    at(pose.upper) { bone(6f, 9f, color) }
    at(pose.lower) {
        bone(5.6f, 8.4f, color)
        oval(1.5f, 8f, 5f, 3f, color)
        line(RacePaths.tortoiseNails, Color(0xFF6F8240), 0.9f)
    }
}

internal fun DrawScope.drawShell() {
    box(-22f, 1f, 44f, 6.5f, 3f, TortoiseLight)
    drawPath(RacePaths.shell, ShellBase)
    clipPath(RacePaths.shell) {
        drawPath(RacePaths.shellTopPlate, ShellLight)
        RacePaths.shellSidePlates.forEach { drawPath(it, ShellMid) }
    }
    line(RacePaths.shellShine, ShellShine, 2f)
    box(-28f, -2f, 56f, 7f, 3.5f, ShellRim)
}

internal fun DrawScope.drawTortoiseFace(face: Face, time: Float) {
    line(RacePaths.tortoiseNeck, TortoiseSkin, 9f)
    drawPath(RacePaths.tortoiseFace, TortoiseSkin)
    drawPath(RacePaths.tortoiseChin, TortoiseLight)
    oval(17.3f, -6.2f, 0.6f, 0.8f, Color(0xFF6F8240))
    drawEye(11.5f, -7.5f, face, time)
    when (face) {
        Face.CALM -> {
            line(RacePaths.tortoiseSmile, Outline, 1.3f)
            oval(7f, -3f, 2.4f, 1.6f, Color(0xFFE8A07A), alpha = 0.6f)
        }

        Face.SULK -> curve(11.5f, 0.5f, 14.5f, -2.5f, 17.5f, 0.5f, 1.5f)
        else -> drawGritMouth(15f, -1.5f)
    }
}

private fun DrawScope.curve(x1: Float, y1: Float, cx: Float, cy: Float, x2: Float, y2: Float, width: Float) =
    line(
        Path().apply {
            moveTo(x1, y1)
            quadraticTo(cx, cy, x2, y2)
        },
        Outline,
        width
    )

private fun DrawScope.drawEye(x: Float, y: Float, face: Face, time: Float) {
    when (face) {
        Face.STRAIN -> stroke(Outline, 2f, x - 3, y - 3.5f, x + 2, y, x - 3, y + 3.5f)
        Face.TAUNT -> curve(x - 3, y + 1.5f, x, y - 4f, x + 3, y + 1.5f, 2f)
        Face.SCARED -> {
            oval(x, y, 4f, 4.4f, Color.White)
            oval(x + 1, y, 1.7f, 1.9f, Outline)
        }

        Face.SULK -> {
            oval(x, y + 0.5f, 1.9f, 2.1f, Outline)
            stroke(Outline, 1.8f, x - 4, y - 5.5f, x + 3, y - 3)
        }

        Face.CALM -> {
            val p = wrap(time / 3.6f)
            val open = if (p > 0.94f) 0.1f + 0.9f * abs(p - 0.97f) / 0.03f else 1f
            at(x, y, scaleY = open) {
                oval(0f, 0f, 2.5f, 2.8f, Outline)
                oval(0.8f, -1f, 0.8f, 0.8f, Color.White)
            }
        }
    }
}

/** Clenched teeth and a flushed cheek. */
private fun DrawScope.drawGritMouth(x: Float, y: Float) {
    oval(x - 8, y - 1, 3.6f, 2.6f, Color(0xFFE5484D), alpha = 0.65f)
    box(x - 5, y - 2, 8.5f, 5f, 1.6f, Color.White)
    drawRoundRect(
        Outline, Offset(x - 5, y - 2), Size(8.5f, 5f), CornerRadius(1.6f), style = Stroke(1.1f)
    )
    stroke(Outline, 0.8f, x - 2.2f, y - 2, x - 2.2f, y + 3)
    stroke(Outline, 0.8f, x + 0.7f, y - 2, x + 0.7f, y + 3)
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
