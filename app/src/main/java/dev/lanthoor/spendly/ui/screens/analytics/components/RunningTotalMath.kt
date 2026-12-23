package dev.lanthoor.spendly.ui.screens.analytics.components

import dev.lanthoor.spendly.core.ui.format.formatShortMonth
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** A label under the chart, at a day counted from the start of the period. */
internal data class DayMark(val dayIndex: Int, val text: String)

/** Days 1, 10, 20 and the last of a month, or every third month of a year. */
internal fun dayMarks(period: AnalyticsPeriod, days: DayRange): List<DayMark> =
    if (period == AnalyticsPeriod.MONTH) {
        listOf(1, 10, 20, days.end.dayOfMonth).map { DayMark(it - 1, it.toString()) }
    } else {
        listOf(0L, 3L, 6L, 9L).map { months ->
            val start = days.start.plusMonths(months)
            DayMark(ChronoUnit.DAYS.between(days.start, start).toInt(), formatShortMonth(YearMonth.from(start)))
        }
    }

/** The last day on the chart, counted from the first. The period before can be a day longer. */
internal fun lastChartDay(result: AnalyticsStateResult): Int = maxOf(
    ChronoUnit.DAYS.between(result.days.start, result.days.end).toInt(),
    result.previousRunningTotals.lastIndex
)

/** The amount at the top of the chart, never 0. */
internal fun highestAmount(result: AnalyticsStateResult): Long =
    maxOf(result.spent, result.previousRunningTotals.last(), result.budget ?: 0L, 1L)
