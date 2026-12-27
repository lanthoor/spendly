package dev.lanthoor.spendly.ui.screens.analytics.components

import dev.lanthoor.spendly.domain.model.LineChartEntry
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private const val MONTHS = 12L

/**
 * The running totals at one step of the chart: a day of a month, or a month of a year, counted
 * from 1. A total is null where its line has no point.
 */
internal data class RunningRow(val step: Int, val current: Long?, val previous: Long?)

/**
 * The running total chart as rows. A month leaves out the days on which neither total moved, and
 * always has the latest day. A year has the totals at the end of each month.
 */
internal fun runningRows(result: AnalyticsStateResult): List<RunningRow> {
    val previous = result.previousRunningTotals.takeIf { result.hasPrevious }.orEmpty()
    return if (result.period == AnalyticsPeriod.MONTH) {
        dayRows(result.runningTotals, previous)
    } else {
        monthRows(result, previous)
    }
}

private fun dayRows(current: List<Long>, previous: List<Long>): List<RunningRow> =
    (0 until maxOf(current.size, previous.size))
        .filter { day -> day == current.lastIndex || moved(current, day) || moved(previous, day) }
        .map { RunningRow(it + 1, current.getOrNull(it), previous.getOrNull(it)) }

private fun moved(totals: List<Long>, day: Int): Boolean =
    day < totals.size && totals[day] != (totals.getOrNull(day - 1) ?: 0L)

private fun monthRows(result: AnalyticsStateResult, previous: List<Long>): List<RunningRow> =
    (0 until MONTHS).map { month ->
        RunningRow(
            step = month.toInt() + 1,
            current = totalAtMonthEnd(result.runningTotals, result.days.start, month),
            previous = totalAtMonthEnd(previous, result.previousDays.start, month)
        )
    }.filter { it.current != null || it.previous != null }

/** The total at the end of the month, or the latest one if the month isn't over. */
private fun totalAtMonthEnd(totals: List<Long>, start: LocalDate, month: Long): Long? {
    val first = ChronoUnit.DAYS.between(start, start.plusMonths(month)).toInt()
    if (first > totals.lastIndex) return null
    val last = ChronoUnit.DAYS.between(start, start.plusMonths(month + 1)).toInt() - 1
    return totals[minOf(last, totals.lastIndex)]
}

/** The three lines of the month by month chart in one month, given as "2026-12". */
internal data class TrendRow(val month: String, val income: Long, val expenses: Long, val balance: Long)

/**
 * Every month from the first with anything in it to [last], including the empty ones between, so
 * that all three lines stand on the same months. The balance stays as it was through an empty month.
 */
internal fun trendRows(
    income: List<LineChartEntry>,
    expenses: List<LineChartEntry>,
    balance: List<LineChartEntry>,
    last: YearMonth
): List<TrendRow> {
    val incomeByMonth = income.associate { YearMonth.parse(it.date) to it.amount }
    val expensesByMonth = expenses.associate { YearMonth.parse(it.date) to it.amount }
    val balanceByMonth = balance.associate { YearMonth.parse(it.date) to it.amount }
    val first = balanceByMonth.keys.minOrNull() ?: return emptyList()
    val end = maxOf(balanceByMonth.keys.max(), last)
    var running = 0L
    return generateSequence(first) { month -> month.plusMonths(1).takeIf { it <= end } }
        .map { month ->
            running = balanceByMonth[month] ?: running
            TrendRow(month.toString(), incomeByMonth[month] ?: 0L, expensesByMonth[month] ?: 0L, running)
        }
        .toList()
}
