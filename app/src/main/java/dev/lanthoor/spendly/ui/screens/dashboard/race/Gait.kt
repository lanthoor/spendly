package dev.lanthoor.spendly.ui.screens.dashboard.race

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

internal const val TAU = (2 * PI).toFloat()
private const val HALF_TURN = 180f
private const val JOINT_SLACK = 0.05f
private const val HEEL_LIFT_FROM = 0.65f
private const val TOE_OFF_ANGLE = 38f

internal fun Float.toDegrees(): Float = this * HALF_TURN / PI.toFloat()
private fun Float.toRadians(): Float = this * PI.toFloat() / HALF_TURN

/** Fraction part, also for negative numbers. */
internal fun wrap(value: Float): Float = value - kotlin.math.floor(value)

internal data class Joint(val x: Float, val y: Float, val angle: Float)

/** Both bones of a leg, plus where the foot ends up. Angles are in degrees. */
internal data class LegPose(val upper: Joint, val lower: Joint, val footX: Float, val footY: Float)

/**
 * Bends a two-bone leg so that it reaches from the hip to the foot.
 * [bend] is 1 for knees that point one way and -1 for the other.
 */
internal fun solveLeg(
    hipX: Float,
    hipY: Float,
    footX: Float,
    footY: Float,
    upperLength: Float,
    lowerLength: Float,
    bend: Float
): LegPose {
    val dx = footX - hipX
    val dy = footY - hipY
    val reach = hypot(dx, dy)
        .coerceAtMost(upperLength + lowerLength - JOINT_SLACK)
        .coerceAtLeast(abs(upperLength - lowerLength) + JOINT_SLACK)
    val direction = atan2(-dx, dy)
    val cosine = (upperLength * upperLength + reach * reach - lowerLength * lowerLength) /
        (2 * upperLength * reach)
    val upper = direction - bend * acos(cosine.coerceIn(-1f, 1f))
    val kneeX = hipX - upperLength * sin(upper)
    val kneeY = hipY + upperLength * cos(upper)
    val lower = atan2(
        -(hipX - sin(direction) * reach - kneeX),
        hipY + cos(direction) * reach - kneeY
    )
    return LegPose(
        upper = Joint(hipX, hipY, upper.toDegrees()),
        lower = Joint(kneeX, kneeY, lower.toDegrees()),
        footX = kneeX - lowerLength * sin(lower),
        footY = kneeY + lowerLength * cos(lower)
    )
}

internal data class FootStep(val x: Float, val height: Float, val angle: Float)

/** One foot through a stride: on the ground for [duty] of it, then lifted forward again. */
internal fun footStep(phase: Float, duty: Float, front: Float, rear: Float, lift: Float): FootStep {
    val p = wrap(phase)
    if (p < duty) {
        val k = p / duty
        val heel = max(0f, k - HEEL_LIFT_FROM) / (1 - HEEL_LIFT_FROM)
        return FootStep(front + (rear - front) * k, 0f, heel * TOE_OFF_ANGLE)
    }
    val k = (p - duty) / (1 - duty)
    val eased = 0.5f - 0.5f * cos(PI.toFloat() * k)
    val arc = sin(PI.toFloat() * k).coerceAtLeast(0f)
    return FootStep(
        x = rear + (front - rear) * eased,
        height = -lift * arc.pow(0.8f),
        angle = TOE_OFF_ANGLE + 30f * arc - TOE_OFF_ANGLE * k
    )
}

internal enum class HareGait(
    val duty: Float,
    val bounce: Float,
    val pitch: Float,
    val stretch: Float,
    val hindFront: Float,
    val hindRear: Float,
    val foreFront: Float,
    val foreRear: Float,
    val lift: Float,
    val earAngle: Float,
    val earSwing: Float
) {
    LOPE(0.58f, 3.2f, 5f, 0.04f, 9f, -12f, 11f, -9f, 6f, -3f, 6f),
    RUN(0.34f, 5f, 8f, 0.08f, 13f, -14f, 14f, -12f, 10f, -9f, 11f)
}

internal data class HareLeg(val hind: LegPose, val footAngle: Float, val fore: LegPose)

internal data class HarePose(
    val bodyY: Float,
    val pitch: Float,
    val stretch: Float,
    val near: HareLeg,
    val far: HareLeg,
    val head: Joint,
    val tail: Joint,
    val earAngle: Float,
    val farEarAngle: Float
)

private const val FAR_LEG_DELAY = 0.09f
private const val FAR_EAR_DELAY = 0.93f

internal fun harePose(gait: HareGait, phase: Float): HarePose {
    val p = wrap(phase)
    val y = -19.5f - gait.bounce * (0.5f + 0.5f * cos(2 * TAU * (p - 0.4f)))
    val pitch = -gait.pitch * sin(TAU * (p - 0.05f))
    val stretch = 1 + gait.stretch * cos(TAU * (p - 0.4f))
    val radians = pitch.toRadians()
    fun onBody(bx: Float, by: Float) = Pair(
        bx * stretch * cos(radians) - by * sin(radians),
        y + bx * stretch * sin(radians) + by * cos(radians)
    )

    fun leg(delay: Float): HareLeg {
        val hip = onBody(-12f, 1f)
        val shoulder = onBody(13f, 3f)
        val hind = footStep(p - delay, gait.duty, gait.hindFront, gait.hindRear, gait.lift)
        val fore = footStep(
            p - 0.46f - delay * 1.3f, gait.duty, gait.foreFront, gait.foreRear, gait.lift * 0.9f
        )
        return HareLeg(
            hind = solveLeg(hip.first, hip.second, -12 + hind.x, -2 + hind.height, 12f, 13f, 1f),
            footAngle = hind.angle,
            fore = solveLeg(
                shoulder.first, shoulder.second, 13 + fore.x, -1.5f + fore.height, 9.4f, 10.4f, -1f
            )
        )
    }

    fun ear(at: Float) = gait.earAngle + gait.earSwing * cos(2 * TAU * (at - 0.52f))
    val neck = onBody(18f, -5f)
    val tail = onBody(-20f, -4f)
    return HarePose(
        bodyY = y,
        pitch = pitch,
        stretch = stretch,
        near = leg(0f),
        far = leg(FAR_LEG_DELAY),
        head = Joint(neck.first, neck.second, pitch * 0.35f + 2.5f * sin(TAU * (p - 0.2f))),
        tail = Joint(tail.first, tail.second, pitch - 10 * cos(TAU * (p - 0.5f))),
        earAngle = ear(p),
        farEarAngle = ear(p + FAR_EAR_DELAY)
    )
}

internal fun tortoiseLeg(phase: Float, isDashing: Boolean): LegPose {
    val step = footStep(
        phase = phase,
        duty = if (isDashing) 0.5f else 0.62f,
        front = 5.6f,
        rear = -5.6f,
        lift = if (isDashing) 6f else 4.5f
    )
    return solveLeg(0f, 0f, step.x, 11 + step.height, 6f, 6.1f, 1f)
}
