package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.ui.geometry.Offset
import dev.lanthoor.spendly.ui.screens.analytics.components.TrendRow

/** A chosen month, and where the point that was tapped stands. */
internal data class SelectedLinePoint(val month: Int, val position: Offset)

/** The point nearest to the tap, of all three lines, or null when none is within [reach]. */
internal fun nearestPoint(
    tap: Offset,
    frame: ChartFrame,
    rows: List<TrendRow>,
    reach: Float
): SelectedLinePoint? = rows
    .flatMapIndexed { month, row ->
        listOf(row.income, row.expenses, row.balance)
            .map { SelectedLinePoint(month, Offset(frame.x(month), frame.y(it))) }
    }
    .minByOrNull { (tap - it.position).getDistance() }
    ?.takeIf { (tap - it.position).getDistance() <= reach }
