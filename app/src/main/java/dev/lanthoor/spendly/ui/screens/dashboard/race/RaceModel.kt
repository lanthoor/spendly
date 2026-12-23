package dev.lanthoor.spendly.ui.screens.dashboard.race

private const val CLOSE_FROM = 0.85f
private const val TORTOISE_LEADING_X = 256f
private const val TORTOISE_TRAILING_X = 46f
private const val HARE_LEADING_X = 254f
private const val HARE_START_X = 34f
private const val HARE_LANE_LENGTH = 152f
private const val FRIENDS_TORTOISE_X = 206f
private const val FRIENDS_HARE_X = 84f

/** How the race between income (the tortoise) and expenses (the hare) looks. */
enum class RaceMood {
    /** Nothing came in and nothing was spent, so there is no race and both sit together as friends. */
    FRIENDS,

    /** Income is well ahead. Nobody teases anybody. */
    COMFORTABLE,

    /** More than 85% of income is spent. Both animals strain. */
    CLOSE,

    /** More was spent than came in. The hare teases the tortoise. */
    EXPENSES_AHEAD
}

fun raceMood(income: Long, expenses: Long): RaceMood = when {
    income <= 0L && expenses <= 0L -> RaceMood.FRIENDS
    expenses > income -> RaceMood.EXPENSES_AHEAD
    expenses.toDouble() / income > CLOSE_FROM -> RaceMood.CLOSE
    else -> RaceMood.COMFORTABLE
}

/** Where both animals stand on a lane 300 units long. */
internal data class RacePositions(val tortoise: Float, val hare: Float)

internal fun racePositions(income: Long, expenses: Long): RacePositions = when (raceMood(income, expenses)) {
    RaceMood.FRIENDS -> RacePositions(FRIENDS_TORTOISE_X, FRIENDS_HARE_X)
    RaceMood.EXPENSES_AHEAD -> RacePositions(TORTOISE_TRAILING_X, HARE_LEADING_X)
    RaceMood.COMFORTABLE, RaceMood.CLOSE -> RacePositions(
        tortoise = TORTOISE_LEADING_X,
        hare = HARE_START_X + (expenses.toDouble() / income).toFloat() * HARE_LANE_LENGTH
    )
}

/** Seconds per stride of each animal and how fast the ground passes, in units per second. */
internal data class RacePace(val hareStride: Float, val tortoiseStride: Float, val groundSpeed: Float)

internal fun racePace(mood: RaceMood): RacePace = when (mood) {
    RaceMood.CLOSE -> RacePace(0.6f, 0.27f, 115f)
    RaceMood.EXPENSES_AHEAD -> RacePace(0.86f, 0.55f, 40f)
    RaceMood.COMFORTABLE, RaceMood.FRIENDS -> RacePace(1.15f, 0.74f, 29f)
}

/** The ground and the hills are drawn so that they look the same again after this many units. */
internal const val GROUND_REPEAT = 150f

/** The hills pass at a third of the speed of the ground, so they look far away. */
private const val HILL_SLOWDOWN = 3f

/** How far to move the ground after running [distance]. It starts over before the drawing runs out. */
internal fun groundShift(distance: Float): Float = -distance % GROUND_REPEAT

internal fun hillShift(distance: Float): Float = groundShift(distance / HILL_SLOWDOWN)
