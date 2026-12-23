package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.model.LineChartEntry

@Composable
internal fun rememberLineChartAccessibilityDescription(
    incomeData: List<LineChartEntry>,
    expenseData: List<LineChartEntry>,
    netWorthData: List<LineChartEntry>,
    selectedPointIndex: Int?,
    selectedDataType: String?
): String {
    val words = LineChartWords(
        intro = stringResource(R.string.analytics_chart_intro),
        income = stringResource(R.string.label_income),
        expense = stringResource(R.string.label_expense),
        netWorth = stringResource(R.string.label_net_worth),
        tapForDetails = stringResource(R.string.msg_tap_point_for_details),
        selected = stringResource(R.string.msg_currently_selected)
    )
    return remember(words, incomeData, expenseData, netWorthData, selectedPointIndex, selectedDataType) {
        lineChartDescription(words, incomeData, expenseData, netWorthData, selectedPointIndex, selectedDataType)
    }
}
