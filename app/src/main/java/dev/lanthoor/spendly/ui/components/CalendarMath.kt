package dev.lanthoor.spendly.ui.components

import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

internal const val DAYS_PER_WEEK = 7

/** The weeks that show [month], each with seven places. Days of other months are null. */
internal fun weeksOf(month: YearMonth, firstWeekday: DayOfWeek): List<List<LocalDate?>> {
    val start = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstWeekday))
    return generateSequence(start) { it.plusWeeks(1) }
        .takeWhile { it <= month.atEndOfMonth() }
        .map { week ->
            List(DAYS_PER_WEEK) { index -> week.plusDays(index.toLong()).takeIf { YearMonth.from(it) == month } }
        }
        .toList()
}

/** Days being picked for a filter. [to] stays null until the second tap. */
internal data class PickedRange(val from: LocalDate?, val to: LocalDate?) : Serializable {
    /** The first tap starts a range and the second ends it. A day before the start begins again. */
    fun tap(day: LocalDate): PickedRange =
        if (from == null || to != null || day < from) PickedRange(day, null) else copy(to = day)
}
