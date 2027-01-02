package dev.lanthoor.spendly.domain.usecase.analytics

import dev.lanthoor.spendly.domain.usecase.spending.netOfRefunds
import dev.lanthoor.spendly.domain.model.LineChartEntry
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardCalculators
import dev.lanthoor.spendly.domain.usecase.spending.CategoryChange
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import dev.lanthoor.spendly.domain.usecase.spending.SpendingComparison
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private const val FINANCIAL_YEAR_FIRST_MONTH = 4

data class AnalyticsStateInput(
    val expenses: List<Expense>,
    val incomes: List<Income>,
    val categories: List<Category>,
    val budgets: List<Budget>,
    val period: AnalyticsPeriod,
    val today: LocalDate,
    /** The month to show. Years are always the current ones. */
    val month: YearMonth = YearMonth.from(today)
)

/** Spending so far in a period, next to the same days of the period before it. */
data class AnalyticsStateResult(
    val period: AnalyticsPeriod,
    /** The whole period, including days still to come. */
    val days: DayRange,
    val previousDays: DayRange,
    /** The days of the previous period that [previousSpent] covers. */
    val comparedDays: DayRange,
    /** Spent up to today, which is what the previous period is compared with. */
    val spent: Long,
    val previousSpent: Long,
    /** Everything spent in the period, counting entries dated later than today, as the Dashboard does. */
    val total: Long,
    /** Total spent by the end of each day so far. */
    val runningTotals: List<Long>,
    /** The same for every day of the previous period. */
    val previousRunningTotals: List<Long>,
    /** The overall budget. Months only. */
    val budget: Long?,
    val categoryChanges: List<CategoryChange>,
    val expenses: List<Expense>,
    val incomeTrend: List<LineChartEntry>,
    val expenseTrend: List<LineChartEntry>,
    val balanceTrend: List<LineChartEntry>,
    /** The period is over, so it is compared with the whole of the one before. */
    val isFinished: Boolean
) {
    /** Whether there is spending to compare with. */
    val hasPrevious: Boolean get() = previousRunningTotals.last() > 0

    val isEmpty: Boolean
        get() = spent == 0L && !hasPrevious && incomeTrend.isEmpty()
}

class BuildAnalyticsStateUseCase {
    fun execute(saved: AnalyticsStateInput): AnalyticsStateResult {
        val net = netOfRefunds(saved.expenses, saved.incomes)
        val input = saved.copy(expenses = net.expenses, incomes = net.incomes)
        // A month that is over is shown as it stood on its last day
        val isPastMonth = input.period == AnalyticsPeriod.MONTH && input.month < YearMonth.from(input.today)
        val today = if (isPastMonth) input.month.atEndOfMonth() else input.today
        val days = wholePeriod(input.period, today)
        val soFar = DayRange(days.start, today)
        val previousDays = previousPeriod(input.period, days)
        val comparedDays = DayRange(previousDays.start, sameDayBefore(input.period, days, previousDays, today))
        val expenses = input.expenses.filter { it.date.toDay() in soFar }
        val incomes = input.incomes.filter { it.date.toDay() in soFar }
        val runningTotals = runningTotals(input.expenses, soFar)
        val expenseTrend = AnalyticsTrendCalculator.aggregateExpensesByMonth(expenses)
        val incomeTrend = AnalyticsTrendCalculator.aggregateIncomesByMonth(incomes)

        return AnalyticsStateResult(
            period = input.period,
            days = days,
            previousDays = previousDays,
            comparedDays = comparedDays,
            spent = runningTotals.last(),
            previousSpent = SpendingComparison.total(input.expenses, comparedDays),
            total = SpendingComparison.total(input.expenses, days),
            runningTotals = runningTotals,
            previousRunningTotals = runningTotals(input.expenses, previousDays),
            budget = if (input.period == AnalyticsPeriod.MONTH) overallBudget(input, today) else null,
            categoryChanges = SpendingComparison.byCategory(input.expenses, input.categories, soFar, comparedDays),
            expenses = expenses,
            incomeTrend = incomeTrend,
            expenseTrend = expenseTrend,
            balanceTrend = AnalyticsTrendCalculator.calculateNetWorthData(incomeTrend, expenseTrend),
            isFinished = days.end < input.today
        )
    }

    private fun wholePeriod(period: AnalyticsPeriod, today: LocalDate): DayRange = when (period) {
        AnalyticsPeriod.MONTH -> today.withDayOfMonth(1).let { DayRange(it, it.plusMonths(1).minusDays(1)) }
        AnalyticsPeriod.CALENDAR_YEAR -> yearFrom(LocalDate.of(today.year, 1, 1))
        AnalyticsPeriod.FINANCIAL_YEAR -> {
            val year = if (today.monthValue >= FINANCIAL_YEAR_FIRST_MONTH) today.year else today.year - 1
            yearFrom(LocalDate.of(year, FINANCIAL_YEAR_FIRST_MONTH, 1))
        }
    }

    private fun yearFrom(start: LocalDate) = DayRange(start, start.plusYears(1).minusDays(1))

    private fun previousPeriod(period: AnalyticsPeriod, days: DayRange): DayRange {
        val start = if (period == AnalyticsPeriod.MONTH) days.start.minusMonths(1) else days.start.minusYears(1)
        return DayRange(start, days.start.minusDays(1))
    }

    /** The last day of a period is compared with the whole of the one before. */
    private fun sameDayBefore(
        period: AnalyticsPeriod,
        days: DayRange,
        previous: DayRange,
        today: LocalDate
    ): LocalDate = when {
        today == days.end -> previous.end
        period == AnalyticsPeriod.MONTH -> today.minusMonths(1)
        else -> today.minusYears(1)
    }

    private fun runningTotals(expenses: List<Expense>, days: DayRange): List<Long> {
        val byDay = expenses.groupingBy { it.date.toDay() }.fold(0L) { sum, expense -> sum + expense.amount }
        return (0..ChronoUnit.DAYS.between(days.start, days.end))
            .runningFold(0L) { sum, offset -> sum + (byDay[days.start.plusDays(offset)] ?: 0L) }
            .drop(1)
    }

    private fun overallBudget(input: AnalyticsStateInput, day: LocalDate): Long? =
        DashboardCalculators.toBudgetsWithProgress(
            allBudgets = input.budgets,
            selectedMonth = day.monthValue,
            selectedYear = day.year,
            categories = input.categories,
            monthExpenses = emptyList()
        ).find { it.budget.isOverallBudget() }?.budget?.amount

    private fun Long.toDay(): LocalDate =
        Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
}
