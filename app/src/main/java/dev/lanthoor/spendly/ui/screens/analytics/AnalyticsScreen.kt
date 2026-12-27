package dev.lanthoor.spendly.ui.screens.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.ui.components.EmptyState
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SegmentedControl
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.floatingBarPadding
import dev.lanthoor.spendly.ui.screens.analytics.components.CategoryChangesCard
import dev.lanthoor.spendly.ui.screens.analytics.components.CategoryShareCard
import dev.lanthoor.spendly.ui.screens.analytics.components.MoneyTrendCard
import dev.lanthoor.spendly.ui.screens.analytics.components.RunningTotalCard

@Composable
fun AnalyticsScreen(onAddTransaction: () -> Unit, viewModel: AnalyticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SegmentedControl(
            options = AnalyticsPeriod.entries,
            selected = period,
            onSelect = viewModel::selectPeriod,
            label = { it.label() },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
        )
        when (val current = state) {
            AnalyticsUiState.Loading -> LoadingIndicator()
            AnalyticsUiState.Error -> LoadFailedState(
                stringResource(R.string.msg_error_loading_analytics),
                viewModel::retry,
                Modifier.padding(floatingBarPadding())
            )

            is AnalyticsUiState.Success -> if (current.result.isEmpty) {
                EmptyState(
                    icon = SpendlyIcons.Analytics,
                    title = stringResource(R.string.msg_no_data_available),
                    description = stringResource(R.string.msg_add_transactions_for_analytics),
                    modifier = Modifier.padding(floatingBarPadding()),
                    header = { Headline(current.result, Modifier.padding(horizontal = 16.dp)) }
                ) {
                    PrimaryButton(stringResource(R.string.button_add_a_transaction), onAddTransaction)
                }
            } else {
                Comparison(current)
            }
        }
    }
}

@Composable
private fun Comparison(state: AnalyticsUiState.Success) {
    val result = state.result
    LazyColumn(
        modifier = Modifier.padding(horizontal = 16.dp),
        contentPadding = floatingBarPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "headline") { Headline(result) }
        item(key = "running") { RunningTotalCard(result) }
        if (result.categoryChanges.isNotEmpty()) {
            item(key = "categories") { CategoryChangesCard(result) }
            item(key = "share") { CategoryShareCard(result.expenses, state.categories) }
        }
        // One month would be a single point
        if (result.period != AnalyticsPeriod.MONTH) {
            item(key = "trend") { MoneyTrendCard(result) }
        }
    }
}

@Composable
private fun AnalyticsPeriod.label(): String = stringResource(
    when (this) {
        AnalyticsPeriod.MONTH -> R.string.label_month
        AnalyticsPeriod.CALENDAR_YEAR -> R.string.label_calendar_year
        AnalyticsPeriod.FINANCIAL_YEAR -> R.string.label_financial_year
    }
)

/** What was spent in the period, then how that compares with the one before. */
@Composable
private fun Headline(result: AnalyticsStateResult, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(
                when (result.period) {
                    AnalyticsPeriod.MONTH -> R.string.total_spent_month
                    AnalyticsPeriod.CALENDAR_YEAR -> R.string.total_spent_year
                    AnalyticsPeriod.FINANCIAL_YEAR -> R.string.total_spent_financial_year
                },
                formatRupees(result.total)
            ),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        if (result.previousSpent > 0) {
            Text(
                text = comparison(result),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun comparison(result: AnalyticsStateResult): String {
    val isMonth = result.period == AnalyticsPeriod.MONTH
    val difference = result.spent - result.previousSpent
    return when {
        difference == 0L ->
            stringResource(if (isMonth) R.string.compare_same_month else R.string.compare_same_year)

        difference < 0 -> stringResource(
            if (isMonth) R.string.compare_less_month else R.string.compare_less_year,
            formatRupees(-difference)
        )

        else -> stringResource(
            if (isMonth) R.string.compare_more_month else R.string.compare_more_year,
            formatRupees(difference)
        )
    }
}
