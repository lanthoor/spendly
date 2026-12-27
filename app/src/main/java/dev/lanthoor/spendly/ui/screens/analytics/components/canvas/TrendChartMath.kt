package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ceil

private const val PAISE_PER_RUPEE = 100L
private const val INTERVALS = 4
private const val LAKH = 100_000L
private const val CRORE = 10_000_000L
private const val THOUSAND = 1_000L

/**
 * The round amounts at which the grid lines stand, lowest first. They include zero and reach past
 * [lowest] and [highest], in steps of 1, 2, 2.5 or 5 times a power of ten.
 */
internal fun axisTicks(lowest: Long, highest: Long): List<Long> {
    val low = minOf(lowest, 0L)
    val high = maxOf(highest, 0L)
    val step = roundStep(maxOf((high - low) / INTERVALS, PAISE_PER_RUPEE))
    val first = Math.floorDiv(low, step)
    val last = maxOf(-Math.floorDiv(-high, step), first + 1)
    return (first..last).map { it * step }
}

private fun roundStep(atLeast: Long): Long {
    var power = PAISE_PER_RUPEE
    while (power * 10 <= atLeast) power *= 10
    return listOf(power, power * 2, power * 5 / 2, power * 5, power * 10).first { it >= atLeast }
}

/** A grid line's amount in few characters: "₹0", "₹2.5K", "₹1.25L", "−₹3Cr". */
internal fun axisLabel(paise: Long): String {
    val rupees = abs(paise) / PAISE_PER_RUPEE
    val (unit, suffix) = when {
        rupees >= CRORE -> CRORE to "Cr"
        rupees >= LAKH -> LAKH to "L"
        rupees >= THOUSAND -> THOUSAND to "K"
        else -> 1L to ""
    }
    val number = BigDecimal(rupees).divide(BigDecimal(unit), 2, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
    return (if (paise < 0) "−₹" else "₹") + number + suffix
}

/** Where things go inside the chart. Each month has a column of its own, with its points in the middle. */
internal data class ChartFrame(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val months: Int,
    val lowest: Long,
    val highest: Long
) {
    val columnWidth: Float get() = (right - left) / maxOf(months, 1)

    fun x(month: Int): Float = left + columnWidth * (month + 0.5f)

    fun y(amount: Long): Float {
        val share = (amount - lowest).toDouble() / maxOf(highest - lowest, 1L)
        return bottom - (bottom - top) * share.toFloat()
    }
}

/** The months whose names are written: as many as fit without touching, always with the latest. */
internal fun labelledMonths(months: Int, columnWidth: Float, labelWidth: Float): List<Int> {
    if (months <= 0) return emptyList()
    val every = if (columnWidth <= 0f) months else maxOf(ceil(labelWidth / columnWidth).toInt(), 1)
    return (months - 1 downTo 0 step every).toList().reversed()
}

/**
 * The top left corner of a tooltip for the point [at]: centred above it, or below when there is no
 * room above, and always inside the chart's width.
 */
internal fun tooltipPosition(at: Offset, width: Int, height: Int, chartWidth: Int, gap: Int): IntOffset {
    val x = (at.x.toInt() - width / 2).coerceIn(0, maxOf(chartWidth - width, 0))
    val above = at.y.toInt() - gap - height
    val y = if (above >= 0) above else at.y.toInt() + gap
    return IntOffset(x, y)
}
