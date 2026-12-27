package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp

/** The lines differ in their dashes and point shapes too, not only in colour. */
internal enum class TrendLine(val dash: Float?, val gap: Float) {
    INCOME(dash = null, gap = 0f),
    EXPENSES(dash = 8f, gap = 5f),
    BALANCE(dash = 2f, gap = 5f);

    fun effect(scale: Float): PathEffect? =
        dash?.let { PathEffect.dashPathEffect(floatArrayOf(it * scale, gap * scale)) }
}

/** A circle for income, a square for expenses, a diamond for the balance. */
internal fun DrawScope.drawPoint(line: TrendLine, color: Color, at: Offset, radius: Float) {
    when (line) {
        TrendLine.INCOME -> drawCircle(color, radius, at)
        TrendLine.EXPENSES -> drawRect(color, at - Offset(radius, radius), Size(radius * 2, radius * 2))
        TrendLine.BALANCE -> {
            val half = radius * 1.4f
            val diamond = Path().apply {
                moveTo(at.x, at.y - half)
                lineTo(at.x + half, at.y)
                lineTo(at.x, at.y + half)
                lineTo(at.x - half, at.y)
                close()
            }
            drawPath(diamond, color)
        }
    }
}

/** A grid line at every labelled amount, with a solid one at zero. */
internal fun DrawScope.drawGrid(
    frame: ChartFrame,
    ticks: List<Long>,
    color: Color,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle
) {
    ticks.forEach { tick ->
        val y = frame.y(tick)
        drawLine(
            color = color,
            start = Offset(frame.left, y),
            end = Offset(frame.right, y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = if (tick == 0L) null else PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
        )
        val label = textMeasurer.measure(axisLabel(tick), textStyle)
        drawText(label, topLeft = Offset(frame.left - label.size.width - 8.dp.toPx(), y - label.size.height / 2f))
    }
}

/** The line through the first [shown] of [amounts], and their points. */
internal fun DrawScope.drawTrendLine(
    frame: ChartFrame,
    line: TrendLine,
    color: Color,
    amounts: List<Long>,
    shown: Int
) {
    val points = amounts.take(shown).mapIndexed { month, amount -> Offset(frame.x(month), frame.y(amount)) }
    val path = Path()
    points.forEachIndexed { index, point ->
        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = 2.dp.toPx(),
            cap = StrokeCap.Butt,
            join = StrokeJoin.Round,
            pathEffect = line.effect(density)
        )
    )
    points.forEach { drawPoint(line, color, it, 3.5.dp.toPx()) }
}

/** The names of the months below the chart, as many as fit. */
internal fun DrawScope.drawMonthNames(
    frame: ChartFrame,
    names: List<String>,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle
) {
    val measured = names.map { textMeasurer.measure(it, textStyle) }
    val widest = measured.maxOfOrNull { it.size.width } ?: return
    labelledMonths(names.size, frame.columnWidth, widest + 6.dp.toPx()).forEach { month ->
        val label = measured[month]
        val x = (frame.x(month) - label.size.width / 2f).coerceIn(0f, size.width - label.size.width)
        drawText(label, topLeft = Offset(x, frame.bottom + 8.dp.toPx()))
    }
}
