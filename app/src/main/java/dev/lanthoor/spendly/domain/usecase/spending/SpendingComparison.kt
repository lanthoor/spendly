package dev.lanthoor.spendly.domain.usecase.spending

import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** First and last day of a stretch of time, both included. */
data class DayRange(val start: LocalDate, val end: LocalDate) {
    operator fun contains(day: LocalDate): Boolean = day in start..end
}

/** What was spent in a category, next to what was spent there in the period before. */
data class CategoryChange(
    val category: Category,
    val amount: Long,
    val previousAmount: Long
) {
    /** More than zero when more was spent than before. */
    val difference: Long get() = amount - previousAmount
}

/** Compares a period with the same stretch of the period before it, so part months are fair. */
object SpendingComparison {

    /** The days of [month] that have happened. A month that is over, or yet to come, counts whole. */
    fun elapsedDays(month: YearMonth, today: LocalDate): DayRange {
        val last = if (YearMonth.from(today) == month) today else month.atEndOfMonth()
        return DayRange(month.atDay(1), last)
    }

    /**
     * The days of the month before [month] to compare with: up to the same day while [month] is
     * running, and all of it otherwise.
     */
    fun sameDaysOfPreviousMonth(month: YearMonth, today: LocalDate): DayRange {
        val previous = month.minusMonths(1)
        val last = if (YearMonth.from(today) == month && today.dayOfMonth < month.lengthOfMonth()) {
            previous.atDay(minOf(today.dayOfMonth, previous.lengthOfMonth()))
        } else {
            previous.atEndOfMonth()
        }
        return DayRange(previous.atDay(1), last)
    }

    fun total(expenses: List<Expense>, days: DayRange, zone: ZoneId = ZoneId.systemDefault()): Long =
        expenses.filter { it.day(zone) in days }.sumOf { it.amount }

    /** Categories with spending in [current], biggest first. Spending without one counts as Others. */
    fun byCategory(
        expenses: List<Expense>,
        categories: List<Category>,
        current: DayRange,
        previous: DayRange,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<CategoryChange> {
        val known = categories.associateBy { it.id }
        fun totals(days: DayRange): Map<Long, Long> = expenses
            .filter { it.day(zone) in days }
            .groupBy { expense ->
                expense.categoryId?.takeIf { it in known } ?: Category.OTHERS_CATEGORY_ID
            }
            .mapValues { (_, group) -> group.sumOf { it.amount } }

        val before = totals(previous)
        return totals(current)
            .mapNotNull { (id, amount) ->
                known[id]?.let { CategoryChange(it, amount, before[id] ?: 0L) }
            }
            .sortedByDescending { it.amount }
    }

    private fun Expense.day(zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(date).atZone(zone).toLocalDate()
}
