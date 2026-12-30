package dev.lanthoor.spendly.ui.screens.analytics.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatDayMonth
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.spending.CategoryChange
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import dev.lanthoor.spendly.domain.usecase.spending.wholePercent
import dev.lanthoor.spendly.ui.components.CategoryChangeRow
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SpendlyCard
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.CustomLineChart
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.TrendLine
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.color
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.drawPoint
import dev.lanthoor.spendly.ui.theme.spendlyColors
import java.time.YearMonth

/** The name of a period: "December", "2026" or "2026-27". */
@Composable
private fun periodName(period: AnalyticsPeriod, days: DayRange): String = when (period) {
    AnalyticsPeriod.MONTH -> formatMonthName(YearMonth.from(days.start))
    AnalyticsPeriod.CALENDAR_YEAR -> days.start.year.toString()
    AnalyticsPeriod.FINANCIAL_YEAR ->
        stringResource(R.string.financial_year_span, days.start.year, days.end.year % 100)
}

@Composable
fun RunningTotalCard(result: AnalyticsStateResult) {
    val current = periodName(result.period, result.days)
    val previous = periodName(result.period, result.previousDays)
    SpendlyCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem(current, MaterialTheme.colorScheme.primary, 4.dp)
            if (result.hasPrevious) LegendItem(previous, MaterialTheme.spendlyColors.previousLine, 2.dp)
            if (result.budget != null && !budgetFitsOnChart(LocalDensity.current.fontScale)) {
                LegendItem(
                    stringResource(R.string.budget_amount, formatRupees(result.budget)),
                    MaterialTheme.spendlyColors.budgetLine,
                    2.dp,
                    isDashed = true
                )
            }
        }
        RunningTotalChart(result, current, previous)
        ChartList(
            note = result.budget?.let { stringResource(R.string.budget_amount, formatRupees(it)) }
        ) { runningEntries(result, current, previous) }
    }
}

/** One line of a chart's list: a day, a month or a category, with what the chart shows for it. */
private data class ChartEntry(val title: String, val amounts: List<Pair<String?, String>>)

/** The chart's numbers as text, shown on request. Each entry is read in one go. */
@Composable
private fun ChartList(note: String? = null, entries: @Composable () -> List<ChartEntry>) {
    var isShown by rememberSaveable { mutableStateOf(false) }
    QuietButton(
        text = stringResource(if (isShown) R.string.button_hide_list else R.string.button_show_as_list),
        onClick = { isShown = !isShown }
    )
    if (!isShown) return
    if (note != null) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    entries().forEach { ChartListRow(it) }
}

@Composable
private fun ChartListRow(entry: ChartEntry) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            // A keyboard can step through the rows, which also scrolls them into view
            .focusable(interactionSource = interaction)
            .indication(interaction, LocalIndication.current)
            .semantics(mergeDescendants = true) {}
    ) {
        Text(
            entry.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        entry.amounts.forEach { (name, amount) ->
            // The amount goes to its own line when large text leaves no room beside the name
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (name != null) {
                    Text(
                        name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
                Text(amount, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun runningEntries(result: AnalyticsStateResult, current: String, previous: String): List<ChartEntry> =
    runningRows(result).map { row ->
        ChartEntry(
            title = if (result.period == AnalyticsPeriod.MONTH) {
                stringResource(R.string.chart_day, row.step)
            } else {
                formatMonthName(YearMonth.from(result.days.start.plusMonths(row.step - 1L)))
            },
            amounts = listOfNotNull(
                row.current?.let { current to formatRupees(it) },
                row.previous?.let { previous to formatRupees(it) }
            )
        )
    }

@Composable
private fun LegendItem(text: String, color: Color, lineHeight: Dp, isDashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // A dashed line is drawn as two short ones
        Row(Modifier.width(16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(if (isDashed) 2 else 1) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(lineHeight)
                        .background(color, RoundedCornerShape(2.dp))
                )
            }
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() }
    )
}

@Composable
fun CategoryChangesCard(result: AnalyticsStateResult) {
    val largest = result.categoryChanges.first().amount
    SpendlyCard(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Title(stringResource(R.string.title_where_it_went))
            if (result.hasPrevious) {
                Text(
                    text = stringResource(R.string.compared_with, daySpan(result.comparedDays)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        val total = result.categoryChanges.sumOf { it.amount }
        result.categoryChanges.forEach { change ->
            val interaction = remember { MutableInteractionSource() }
            CategoryChangeRow(
                change = change,
                largestAmount = largest,
                sameText = stringResource(R.string.spent_same),
                // A keyboard can step through the rows, which also scrolls them into view
                modifier = Modifier
                    .focusable(interactionSource = interaction)
                    .indication(interaction, LocalIndication.current),
                barHeight = 6.dp,
                showsChange = result.hasPrevious,
                note = shareNote(change, total)
            )
        }
    }
}

/** "23% of spending, 5 transactions". */
@Composable
private fun shareNote(change: CategoryChange, total: Long): String {
    val percent = wholePercent(change.amount, total)
    return stringResource(
        R.string.category_share,
        if (percent == 0) stringResource(R.string.percent_under, 1) else stringResource(R.string.percent, percent),
        pluralStringResource(R.plurals.plurals_transactions, change.transactions, change.transactions)
    )
}

/** "1 to 23 Nov", "1 Jan to 23 Dec 2025" or, over a new year, "1 Apr 2024 to 9 Jan 2025". */
@Composable
private fun daySpan(days: DayRange): String {
    val isOneMonth = YearMonth.from(days.start) == YearMonth.from(days.end)
    val start = when {
        isOneMonth -> days.start.dayOfMonth.toString()
        days.start.year == days.end.year -> formatDayMonth(days.start)
        else -> formatDate(days.start)
    }
    return stringResource(R.string.date_span, start, if (isOneMonth) formatDayMonth(days.end) else formatDate(days.end))
}

/** Income, expenses and what they add up to, month by month. */
@Composable
fun MoneyTrendCard(result: AnalyticsStateResult) {
    // The chart and its list show the same rows
    val latest = result.days.start.plusDays(result.runningTotals.lastIndex.toLong())
    val rows = trendRows(result.incomeTrend, result.expenseTrend, result.balanceTrend, YearMonth.from(latest))
    if (rows.isEmpty()) return
    SpendlyCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Title(stringResource(R.string.title_month_by_month))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TrendLegendItem(TrendLine.INCOME, stringResource(R.string.label_income))
            TrendLegendItem(TrendLine.EXPENSES, stringResource(R.string.label_expenses))
            TrendLegendItem(TrendLine.BALANCE, stringResource(R.string.label_balance))
        }
        CustomLineChart(rows)
        ChartList { trendEntries(rows) }
    }
}

/** A short piece of the line and its point, as the chart draws them. */
@Composable
private fun TrendLegendItem(line: TrendLine, text: String) {
    val color = line.color()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(width = 28.dp, height = 12.dp)) {
            drawLine(
                color = color,
                start = Offset(0f, center.y),
                end = Offset(size.width, center.y),
                strokeWidth = 2.dp.toPx(),
                pathEffect = line.effect(density)
            )
            drawPoint(line, color, center, 3.5.dp.toPx())
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun trendEntries(rows: List<TrendRow>): List<ChartEntry> {
    val income = stringResource(R.string.label_income)
    val expenses = stringResource(R.string.label_expenses)
    val balance = stringResource(R.string.label_balance)
    return rows.map { row ->
        val month = YearMonth.parse(row.month)
        ChartEntry(
            title = stringResource(R.string.chart_month, formatMonthName(month), month.year),
            amounts = listOf(
                income to formatRupees(row.income),
                expenses to formatRupees(row.expenses),
                balance to formatRupees(row.balance)
            )
        )
    }
}
