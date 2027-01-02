package dev.lanthoor.spendly.domain.usecase.widgets

import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardOverviewCalculator
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals
import dev.lanthoor.spendly.domain.usecase.spending.netOfRefunds
import java.time.YearMonth

/** The stretch of time a card widget covers. */
enum class WidgetPeriod { MONTH, FINANCIAL_YEAR, CALENDAR_YEAR }

/**
 * What a widget shows for the [period] that [month] is in: the same totals as that period's card on the
 * dashboard. [yearType] says which months the financial year covers.
 */
fun widgetTotals(
    expenses: List<Expense>,
    incomes: List<Income>,
    period: WidgetPeriod,
    month: YearMonth,
    yearType: YearType
): PeriodTotals {
    val net = netOfRefunds(expenses, incomes)
    return when (period) {
        WidgetPeriod.MONTH -> DashboardOverviewCalculator.totals(net.expenses, net.incomes, month, month)
        WidgetPeriod.FINANCIAL_YEAR ->
            DashboardOverviewCalculator.financialYearTotals(net.expenses, net.incomes, month, yearType)
        WidgetPeriod.CALENDAR_YEAR ->
            DashboardOverviewCalculator.calendarYearTotals(net.expenses, net.incomes, month)
    }
}
