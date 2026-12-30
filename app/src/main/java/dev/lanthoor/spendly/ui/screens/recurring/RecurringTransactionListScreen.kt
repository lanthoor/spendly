package dev.lanthoor.spendly.ui.screens.recurring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.RecurringFrequency
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatWeekdayDate
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import dev.lanthoor.spendly.ui.components.EmptyState
import dev.lanthoor.spendly.ui.components.FormEventToasts
import dev.lanthoor.spendly.ui.components.FormMessages
import dev.lanthoor.spendly.ui.components.GroupCard
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SectionLabel
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar
import dev.lanthoor.spendly.ui.components.SpokenRecovery
import dev.lanthoor.spendly.ui.components.TransactionRow
import java.time.YearMonth

private const val MONTHS_NAMED_WITHOUT_YEAR = 11L

private val messages = FormMessages(
    added = R.string.msg_recurring_added_success,
    saved = R.string.msg_recurring_updated_success,
    deleted = R.string.msg_recurring_deleted_success,
    deleteFailed = R.string.msg_recurring_delete_failed
)

@Composable
fun RecurringTransactionListScreen(
    onBack: () -> Unit,
    viewModel: RecurringTransactionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FormEventToasts(viewModel.events, messages, viewModel::save)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SpendlyTopAppBar(
            title = stringResource(R.string.settings_recurring_transactions),
            onBack = onBack,
            actions = {
                SpendlyIconButton(
                    icon = SpendlyIcons.Add,
                    contentDescription = stringResource(R.string.cd_add_recurring_transaction),
                    onClick = viewModel::openNew,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )
        val current = state
        SpokenRecovery(
            hasFailed = current == RecurringListState.Error,
            hasLoaded = current is RecurringListState.Success
        )
        when (current) {
            RecurringListState.Loading -> LoadingIndicator()
            RecurringListState.Error ->
                LoadFailedState(stringResource(R.string.error_load_recurring), viewModel::retry)

            is RecurringListState.Success -> if (current.recurring.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.title_no_recurring),
                    description = stringResource(R.string.msg_no_recurring)
                ) {
                    PrimaryButton(stringResource(R.string.button_add_a_recurring), viewModel::openNew)
                }
            } else {
                Months(current, viewModel::open)
            }
        }
    }
    (state as? RecurringListState.Success)?.let { RecurringEditor(viewModel, it) }
}

@Composable
private fun Months(state: RecurringListState.Success, onOpen: (RecurringTransaction) -> Unit) {
    val thisMonth = AppClock.thisMonth()
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        )
    ) {
        state.recurring.byMonth().forEach { (month, group) ->
            item(key = month.toString()) {
                SectionLabel(
                    when {
                        month == thisMonth -> stringResource(R.string.label_this_month)
                        month in thisMonth..thisMonth.plusMonths(MONTHS_NAMED_WITHOUT_YEAR) -> formatMonthName(month)
                        else -> formatMonthYear(month)
                    }
                )
                GroupCard {
                    group.forEach { recurring ->
                        TransactionRow(
                            title = recurring.description,
                            subtitle = schedule(recurring),
                            amount = recurring.amount,
                            isIncome = recurring.transactionType == TransactionType.INCOME.name,
                            category = state.categories.find { it.id == recurring.categoryId },
                            horizontalPadding = 14.dp,
                            onClick = { onOpen(recurring) }
                        )
                    }
                }
            }
        }
    }
}

/** "Every week, next Sat 26 Dec" */
@Composable
private fun schedule(recurring: RecurringTransaction): String = stringResource(
    when (RecurringFrequency.fromStringOrDefault(recurring.frequency)) {
        RecurringFrequency.DAILY -> R.string.every_day_next
        RecurringFrequency.WEEKLY -> R.string.every_week_next
        RecurringFrequency.MONTHLY -> R.string.every_month_next
    },
    formatWeekdayDate(recurring.nextDate.toLocalDate())
)
