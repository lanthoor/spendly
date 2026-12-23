package dev.lanthoor.spendly.ui.screens.analytics.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.formatShortMonth
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.spending.DayRange
import dev.lanthoor.spendly.ui.theme.spendlyColors
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** A label under the chart, at a day counted from the start of the period. */
internal data class DayMark(val dayIndex: Int, val text: String)

/** Days 1, 10, 20 and the last of a month, or every third month of a year. */
internal fun dayMarks(period: AnalyticsPeriod, days: DayRange): List<DayMark> =
    if (period == AnalyticsPeriod.MONTH) {
        listOf(1, 10, 20, days.end.dayOfMonth).map { DayMark(it - 1, it.toString()) }
    } else {
        listOf(0L, 3L, 6L, 9L).map { months ->
            val start = days.start.plusMonths(months)
            DayMark(ChronoUnit.DAYS.between(days.start, start).toInt(), formatShortMonth(YearMonth.from(start)))
        }
    }

/** The running total of this period over that of the one before, with the budget as a dashed line. */
@Composable
internal fun RunningTotalChart(result: AnalyticsStateResult, currentName: String, previousName: String) {
    val scheme = MaterialTheme.colorScheme
    val colors = MaterialTheme.spendlyColors
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = scheme.onSurfaceVariant)
    val marks = dayMarks(result.period, result.days)
    val budgetText = result.budget?.let { stringResource(R.string.budget_amount, formatRupees(it)) }
    val description = stringResource(
        R.string.cd_running_total,
        currentName, formatRupees(result.spent), previousName, formatRupees(result.previousSpent)
    ) + budgetText?.let { " $it." }.orEmpty()
    val labelHeight = with(LocalDensity.current) { labelStyle.lineHeight.toDp() }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(PlotHeight + labelHeight + 8.dp)
            .semantics { contentDescription = description }
    ) {
        val lastDay = maxOf(
            ChronoUnit.DAYS.between(result.days.start, result.days.end).toInt(),
            result.previousRunningTotals.lastIndex
        )
        val highest = maxOf(result.spent, result.previousRunningTotals.last(), result.budget ?: 0L, 1L)
        val top = 8.dp.toPx()
        val bottom = PlotHeight.toPx()
        fun point(day: Int, amount: Long) =
            Offset(size.width * day / lastDay, bottom - (bottom - top) * (amount.toFloat() / highest))

        drawLine(scheme.outlineVariant, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
        if (result.budget != null && budgetText != null) {
            val y = point(0, result.budget).y
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            drawLine(colors.budgetLine, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dash)
        }
        if (result.hasPrevious) drawTotals(result.previousRunningTotals, colors.previousLine, 2.dp, ::point)
        drawTotals(result.runningTotals, scheme.primary, 3.5.dp, ::point)
        if (result.budget != null && budgetText != null) {
            // On a patch of the card, so that the lines don't run through the words
            val text = measurer.measure(budgetText, labelStyle.copy(color = colors.budgetLabel))
            val corner = Offset(0f, point(0, result.budget).y + 3.dp.toPx())
            drawRect(scheme.surface, corner, Size(text.size.width + 4.dp.toPx(), text.size.height.toFloat()))
            drawText(text, topLeft = corner)
        }
        val end = point(result.runningTotals.lastIndex, result.spent)
        drawCircle(scheme.surface, 8.5.dp.toPx(), end)
        drawCircle(scheme.primary, 6.dp.toPx(), end)

        marks.forEach { mark ->
            val text = measurer.measure(mark.text, labelStyle)
            val x = size.width * mark.dayIndex / lastDay - text.size.width / 2f
            val left = x.coerceIn(0f, size.width - text.size.width)
            drawText(text, topLeft = Offset(left, bottom + 6.dp.toPx()))
        }
    }
}

private val PlotHeight = 158.dp

private fun DrawScope.drawTotals(totals: List<Long>, color: Color, width: Dp, point: (Int, Long) -> Offset) {
    if (totals.size < 2) return
    val path = Path()
    totals.forEachIndexed { day, amount ->
        val position = point(day, amount)
        if (day == 0) path.moveTo(position.x, position.y) else path.lineTo(position.x, position.y)
    }
    drawPath(path, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
