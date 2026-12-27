package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.formatShortMonth
import dev.lanthoor.spendly.ui.screens.analytics.components.TrendRow
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.ChartGestureHandler.chartTapGesture
import dev.lanthoor.spendly.ui.theme.spendlyColors
import java.time.YearMonth

/** The colour each line is drawn in, here and in the legend. */
@Composable
internal fun TrendLine.color() = when (this) {
    TrendLine.INCOME -> MaterialTheme.spendlyColors.positive
    TrendLine.EXPENSES -> MaterialTheme.colorScheme.error
    TrendLine.BALANCE -> MaterialTheme.colorScheme.primary
}

private fun TrendLine.amount(row: TrendRow) = when (this) {
    TrendLine.INCOME -> row.income
    TrendLine.EXPENSES -> row.expenses
    TrendLine.BALANCE -> row.balance
}

/**
 * Income, expenses and the running balance, one column for each month. Tapping near a point shows
 * that month's amounts.
 */
@Composable
internal fun CustomLineChart(
    rows: List<TrendRow>,
    modifier: Modifier = Modifier,
    enableEntryAnimation: Boolean = true
) {
    var selected by remember(rows) { mutableStateOf<SelectedLinePoint?>(null) }
    var drawn by remember(rows) { mutableFloatStateOf(if (enableEntryAnimation) 0f else 1f) }
    LaunchedEffect(rows, enableEntryAnimation) {
        if (enableEntryAnimation) animate(0f, 1f, animationSpec = tween(durationMillis = 800)) { value, _ -> drawn = value }
    }

    val colors = TrendLine.entries.map { it.color() }
    val gridColor = MaterialTheme.colorScheme.outline
    val ringColor = MaterialTheme.colorScheme.onSurface
    val textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val months = rows.map { YearMonth.parse(it.month) }
    val names = months.map { formatShortMonth(it) }
    val ticks = axisTicks(
        rows.minOfOrNull { minOf(it.income, it.expenses, it.balance) } ?: 0L,
        rows.maxOfOrNull { maxOf(it.income, it.expenses, it.balance) } ?: 0L
    )
    // The amounts beside the chart get as much room as the widest of them needs
    val labelWidth = ticks.maxOf { textMeasurer.measure(axisLabel(it), textStyle).size.width }
    val labelHeight = textMeasurer.measure("0", textStyle).size.height
    fun frame(size: Size) = with(density) {
        ChartFrame(
            left = labelWidth + 8.dp.toPx(),
            right = size.width - 8.dp.toPx(),
            top = labelHeight / 2f + 4.dp.toPx(),
            bottom = size.height - labelHeight - 12.dp.toPx(),
            months = rows.size,
            lowest = ticks.first(),
            highest = ticks.last()
        )
    }

    val chosen = selected?.let { point ->
        val row = rows[point.month]
        val month = stringResource(R.string.chart_month, formatMonthName(months[point.month]), months[point.month].year)
        month to listOf(
            "${stringResource(R.string.label_income)} ${formatRupees(row.income)}",
            "${stringResource(R.string.label_expenses)} ${formatRupees(row.expenses)}",
            "${stringResource(R.string.label_balance)} ${formatRupees(row.balance)}"
        )
    }
    val description = lineChartDescription(
        intro = stringResource(R.string.analytics_chart_intro),
        hint = stringResource(R.string.msg_amounts_in_list),
        chosen = chosen?.let { (month, amounts) -> "$month: ${amounts.joinToString()}." }
    )

    Box(
        modifier
            .fillMaxWidth()
            .height(280.dp)
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .chartTapGesture(key = rows) { tap, size ->
                    selected = nearestPoint(tap, frame(size), rows, with(density) { 48.dp.toPx() })
                }
        ) {
            val frame = frame(size)
            drawGrid(frame, ticks, gridColor, textMeasurer, textStyle)
            val shown = (rows.size * drawn).toInt().coerceAtLeast(1)
            TrendLine.entries.forEachIndexed { index, line ->
                drawTrendLine(frame, line, colors[index], rows.map(line::amount), shown)
            }
            selected?.let { drawCircle(ringColor, 9.dp.toPx(), it.position, style = Stroke(2.dp.toPx())) }
            drawMonthNames(frame, names, textMeasurer, textStyle)
        }
        val point = selected
        if (point != null && chosen != null) {
            LineChartTooltip(
                month = chosen.first,
                amounts = chosen.second,
                at = point.position,
                onDismiss = { selected = null },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}
