package dev.lanthoor.spendly.ui.screens.analytics.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatDayMonth
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import dev.lanthoor.spendly.ui.components.CategoryChangeRow
import dev.lanthoor.spendly.ui.components.SpendlyCard
import dev.lanthoor.spendly.ui.components.categoryColor
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.CustomLineChart
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.CustomPieChart
import dev.lanthoor.spendly.ui.theme.isDark
import dev.lanthoor.spendly.ui.theme.spendlyColors
import dev.lanthoor.spendly.utils.ChartDataTransformer
import java.time.YearMonth

private const val MAX_SLICES = 10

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
        }
        RunningTotalChart(result, current, previous)
    }
}

@Composable
private fun LegendItem(text: String, color: Color, lineHeight: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .size(width = 16.dp, height = lineHeight)
                .background(color, RoundedCornerShape(2.dp))
        )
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
        result.categoryChanges.forEach { change ->
            CategoryChangeRow(change, largest, stringResource(R.string.spent_same), barHeight = 6.dp, showsChange = result.hasPrevious)
        }
    }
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

/** How spending splits over categories. Tapping a slice shows its share. */
@Composable
fun CategoryShareCard(expenses: List<Expense>, categories: List<Category>) {
    val isDark = MaterialTheme.colorScheme.isDark
    val slices = remember(expenses, categories, isDark) {
        ChartDataTransformer.expensesToPieChartData(expenses, categories, isDark).take(MAX_SLICES)
    }
    val byId = remember(categories) { categories.associateBy { it.id } }
    val colored = slices.map { it.copy(color = categoryColor(byId[it.categoryId])) }
    if (colored.isEmpty()) return
    SpendlyCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Title(stringResource(R.string.title_spending_by_category))
        CustomPieChart(data = remember(slices, isDark) { colored })
    }
}

/** Income, expenses and what they add up to, month by month. */
@Composable
fun MoneyTrendCard(result: AnalyticsStateResult) {
    SpendlyCard(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Title(stringResource(R.string.title_month_by_month))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // The same colours as in the chart
            LegendItem(stringResource(R.string.label_income), MaterialTheme.spendlyColors.positive, 4.dp)
            LegendItem(stringResource(R.string.label_expenses), MaterialTheme.colorScheme.error, 4.dp)
            LegendItem(stringResource(R.string.label_balance), MaterialTheme.colorScheme.primary, 4.dp)
        }
        CustomLineChart(
            incomeData = result.incomeTrend,
            expenseData = result.expenseTrend,
            netWorthData = result.balanceTrend
        )
    }
}
