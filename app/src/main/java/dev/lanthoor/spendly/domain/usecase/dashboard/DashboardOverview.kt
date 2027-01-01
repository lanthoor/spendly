package dev.lanthoor.spendly.domain.usecase.dashboard

import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.usecase.spending.CategoryChange
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private const val PERCENT = 100
private const val DECEMBER = 12

/** Income and expenses of one card in the dashboard carousel. */
data class PeriodTotals(val income: Long, val expenses: Long) {
    val balance: Long get() = income - expenses

    /** Nothing came in and nothing was spent. */
    val isEmpty: Boolean get() = income == 0L && expenses == 0L

    /** Share of income that wasn't spent, or null when nothing was kept or nothing came in. */
    val keptPercent: Int?
        get() = if (income > 0 && balance >= 0) (balance * PERCENT / income).toInt() else null
}

/** How much of the overall budget is left, and what that allows per day until the month ends. */
data class BudgetPace(val left: Long, val perDay: Long?, val daysLeft: Int)

data class DashboardOverview(
    val month: PeriodTotals,
    val calendarYear: PeriodTotals,
    /** Null when the financial year is the calendar year, which is already there. */
    val financialYear: PeriodTotals?,
    /** The year in which the shown financial year starts. */
    val financialYearStart: Int,
    val categoryChanges: List<CategoryChange>,
    val overallPace: BudgetPace?
)

object DashboardOverviewCalculator {

    /** Counts the whole of each period, so entries dated later in the month are included. */
    fun totals(
        expenses: List<Expense>,
        incomes: List<Income>,
        first: YearMonth,
        last: YearMonth,
        zone: ZoneId = ZoneId.systemDefault()
    ): PeriodTotals {
        val start = first.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = last.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return PeriodTotals(
            income = incomes.filter { it.date in start until end }.sumOf { it.amount },
            expenses = expenses.filter { it.date in start until end }.sumOf { it.amount }
        )
    }

    fun financialYearStart(month: YearMonth, yearType: YearType = YearType.FINANCIAL): Int =
        if (month.monthValue >= yearType.firstMonth) month.year else month.year - 1

    fun financialYearTotals(
        expenses: List<Expense>,
        incomes: List<Income>,
        month: YearMonth,
        yearType: YearType = YearType.FINANCIAL
    ): PeriodTotals {
        val first = YearMonth.of(financialYearStart(month, yearType), yearType.firstMonth)
        return totals(expenses, incomes, first, first.plusMonths(DECEMBER - 1L))
    }

    fun calendarYearTotals(expenses: List<Expense>, incomes: List<Income>, month: YearMonth): PeriodTotals =
        totals(expenses, incomes, YearMonth.of(month.year, 1), YearMonth.of(month.year, DECEMBER))

    /** Today counts as a day left. There is no daily amount for other months or once it's all spent. */
    fun pace(overall: BudgetWithProgress, month: YearMonth, today: LocalDate): BudgetPace {
        val left = overall.budget.amount - overall.currentSpent
        val daysLeft = if (YearMonth.from(today) == month) {
            month.lengthOfMonth() - today.dayOfMonth + 1
        } else {
            0
        }
        return BudgetPace(
            left = left,
            perDay = if (daysLeft > 0 && left > 0) left / daysLeft else null,
            daysLeft = daysLeft
        )
    }
}
