package dev.lanthoor.spendly.domain.usecase.widgets

import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardOverviewCalculator
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals
import dev.lanthoor.spendly.domain.usecase.spending.netOfRefunds
import java.time.YearMonth

/** What the month widget shows: the same totals as the month's card on the dashboard. */
fun monthWidgetTotals(expenses: List<Expense>, incomes: List<Income>, month: YearMonth): PeriodTotals {
    val net = netOfRefunds(expenses, incomes)
    return DashboardOverviewCalculator.totals(net.expenses, net.incomes, month, month)
}
