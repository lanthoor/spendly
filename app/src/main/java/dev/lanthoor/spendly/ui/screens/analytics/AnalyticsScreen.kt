package dev.lanthoor.spendly.ui.screens.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.ui.components.ClearOfFloatingBar
import dev.lanthoor.spendly.ui.components.EmptyState
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.MonthBar
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SegmentedControl
import dev.lanthoor.spendly.ui.components.SpokenRecovery
import dev.lanthoor.spendly.ui.components.floatingBarPadding
import dev.lanthoor.spendly.ui.components.segmentsFitBeside
import dev.lanthoor.spendly.ui.screens.analytics.components.CategoryChangesCard
import dev.lanthoor.spendly.ui.screens.analytics.components.MoneyTrendCard
import dev.lanthoor.spendly.ui.screens.analytics.components.RunningTotalCard
import java.time.YearMonth

/** Half the space beside the cards. */
private val SIDE_SPACE = 8.dp

@Composable
fun AnalyticsScreen(onAddTransaction: (YearMonth?) -> Unit, viewModel: AnalyticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()
    val yearType by viewModel.yearType.collectAsStateWithLifecycle()

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
    // A month other than this one goes by its name
    val otherMonth = (state as? AnalyticsUiState.Success)?.let { shownMonth(it.result) }
        ?.takeIf { it != AppClock.thisMonth() }
        ?.let { formatMonthName(it) }
    val choices = AnalyticsPeriod.choices(yearType)
    val labels = choices.map { it.label(otherMonth) }
    val isStacked = !segmentsFitBeside(labels, maxWidth - SIDE_SPACE * 4)
    val periods: @Composable (Modifier) -> Unit = { modifier ->
        SegmentedControl(
            options = choices,
            selected = period.under(yearType),
            onSelect = viewModel::selectPeriod,
            label = { it.label(otherMonth) },
            modifier = modifier.padding(top = 12.dp, bottom = 8.dp),
            isStacked = isStacked
        )
    }
    Column(Modifier.fillMaxSize()) {
        val current = state
        // Stacked, it is tall, so it scrolls away with the rest instead of staying at the top
        val scrollsAway = isStacked && current is AnalyticsUiState.Success
        if (!scrollsAway) periods(Modifier.padding(horizontal = SIDE_SPACE * 2))
        SpokenRecovery(
            hasFailed = current == AnalyticsUiState.Error,
            hasLoaded = current is AnalyticsUiState.Success
        )
        when (current) {
            AnalyticsUiState.Loading -> LoadingIndicator()
            AnalyticsUiState.Error -> LoadFailedState(
                stringResource(R.string.msg_error_loading_analytics),
                viewModel::retry,
                Modifier.padding(floatingBarPadding())
            )

            is AnalyticsUiState.Success -> if (current.result.isEmpty) {
                EmptyState(
                    title = emptyTitle(current.result),
                    description = stringResource(R.string.msg_add_transactions_for_analytics),
                    modifier = Modifier.padding(floatingBarPadding()),
                    header = {
                        Column(Modifier.padding(horizontal = SIDE_SPACE)) {
                            if (scrollsAway) periods(Modifier.padding(horizontal = SIDE_SPACE))
                            MonthChoice(current.result, viewModel::selectMonth)
                            Headline(current.result, Modifier.padding(horizontal = SIDE_SPACE))
                        }
                    }
                ) {
                    PrimaryButton(stringResource(R.string.button_add_a_transaction), {
                        onAddTransaction(shownMonth(current.result))
                    })
                }
            } else {
                ClearOfFloatingBar {
                    Comparison(current, viewModel::selectMonth) {
                        if (scrollsAway) periods(Modifier.padding(horizontal = SIDE_SPACE))
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun Comparison(
    state: AnalyticsUiState.Success,
    onMonthChange: (YearMonth) -> Unit,
    header: @Composable () -> Unit
) {
    val result = state.result
    LazyVerticalStaggeredGrid(
        // Two columns on a large screen, under a headline that goes across both
        columns = StaggeredGridCells.Fixed(integerResource(R.integer.card_columns)),
        // The month control takes the rest of the width, as on the Dashboard, so its name has room
        modifier = Modifier.padding(horizontal = SIDE_SPACE),
        contentPadding = floatingBarPadding(),
        verticalItemSpacing = 14.dp
    ) {
        // Scrolls away with the rest, which leaves room when text is large
        item(key = "headline", span = StaggeredGridItemSpan.FullLine) {
            Column {
                header()
                MonthChoice(result, onMonthChange)
                Headline(result, Modifier.padding(horizontal = SIDE_SPACE))
            }
        }
        item(key = "running") { Inset { RunningTotalCard(result) } }
        if (result.categoryChanges.isNotEmpty()) {
            item(key = "categories") { Inset { CategoryChangesCard(result) } }
        }
        // One month would be a single point
        if (result.period != AnalyticsPeriod.MONTH) {
            item(key = "trend") { Inset { MoneyTrendCard(result) } }
        }
    }
}

@Composable
private fun AnalyticsPeriod.label(otherMonth: String?): String = when (this) {
    AnalyticsPeriod.MONTH -> otherMonth ?: stringResource(R.string.label_month)
    AnalyticsPeriod.CALENDAR_YEAR -> stringResource(R.string.label_calendar_year)
    AnalyticsPeriod.FINANCIAL_YEAR -> stringResource(R.string.label_financial_year)
}

@Composable
private fun Inset(content: @Composable () -> Unit) = Box(Modifier.padding(horizontal = SIDE_SPACE)) { content() }

/** The control for moving between months. Years have none. */
@Composable
private fun MonthChoice(result: AnalyticsStateResult, onChange: (YearMonth) -> Unit) {
    val month = shownMonth(result) ?: return
    MonthBar(month, onChange, latest = AppClock.thisMonth())
}

/** The month on screen, or null when a whole year is. */
private fun shownMonth(result: AnalyticsStateResult): YearMonth? =
    if (result.period == AnalyticsPeriod.MONTH) YearMonth.from(result.days.start) else null

@Composable
private fun emptyTitle(result: AnalyticsStateResult): String =
    if (result.period == AnalyticsPeriod.MONTH && result.isFinished) {
        stringResource(R.string.msg_no_data_in_month, formatMonthYear(YearMonth.from(result.days.start)))
    } else {
        stringResource(R.string.msg_no_data_available)
    }

/** What was spent in the period, then how that compares with the one before. */
@Composable
private fun Headline(result: AnalyticsStateResult, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = total(result),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        if (result.previousSpent > 0) {
            Text(
                // Only months can be over: years are always the current ones
                text = if (result.isFinished) finishedComparison(result) else comparison(result),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun total(result: AnalyticsStateResult): String {
    val amount = formatRupees(result.total)
    return when (result.period) {
        AnalyticsPeriod.MONTH -> if (result.isFinished) {
            stringResource(R.string.total_spent_in, amount, formatMonthYear(YearMonth.from(result.days.start)))
        } else {
            stringResource(R.string.total_spent_month, amount)
        }

        AnalyticsPeriod.CALENDAR_YEAR -> stringResource(R.string.total_spent_year, amount)
        AnalyticsPeriod.FINANCIAL_YEAR -> stringResource(R.string.total_spent_financial_year, amount)
    }
}

/** How a month that is over compares with the whole month before it. */
@Composable
private fun finishedComparison(result: AnalyticsStateResult): String {
    val before = formatMonthName(YearMonth.from(result.previousDays.start))
    val difference = result.spent - result.previousSpent
    return when {
        difference == 0L -> stringResource(R.string.compare_same_as_in, before)
        difference < 0 -> stringResource(R.string.compare_less_than_in, formatRupees(-difference), before)
        else -> stringResource(R.string.compare_more_than_in, formatRupees(difference), before)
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
