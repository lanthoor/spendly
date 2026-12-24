package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import dev.lanthoor.spendly.domain.model.LineChartEntry
import dev.lanthoor.spendly.utils.CurrencyUtils

/** The words a screen reader says about the chart. */
internal data class LineChartWords(
    val intro: String,
    val income: String,
    val expense: String,
    val netWorth: String,
    val tapForDetails: String,
    val selected: String
)

/** Says what the chart holds, and the chosen point or how to choose one. */
internal fun lineChartDescription(
    words: LineChartWords,
    incomeData: List<LineChartEntry>,
    expenseData: List<LineChartEntry>,
    netWorthData: List<LineChartEntry>,
    selectedPointIndex: Int?,
    selectedDataType: String?
): String = buildString {
    append(words.intro)
    listOf(words.income to incomeData, words.expense to expenseData, words.netWorth to netWorthData)
        .filter { (_, data) -> data.isNotEmpty() }
        .forEach { (name, data) -> append(" $name data: ${data.size} points. ") }
    if (selectedPointIndex == null || selectedDataType == null) {
        append(" ${words.tapForDetails}")
        return@buildString
    }
    val line = when (selectedDataType) {
        "income" -> incomeData
        "expense" -> expenseData
        "networth" -> netWorthData
        else -> emptyList()
    }
    line.getOrNull(selectedPointIndex)?.let {
        append(" ${words.selected} ${it.dateLabel}, ${CurrencyUtils.formatPaise(it.amount)}.")
    }
}
