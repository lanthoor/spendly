package dev.lanthoor.spendly.ui.screens.dashboard.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.formatShortMonth
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.core.ui.format.wholeRupees
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.usecase.dashboard.BudgetPace
import dev.lanthoor.spendly.domain.usecase.spending.CategoryChange
import dev.lanthoor.spendly.ui.components.BudgetMeterRow
import dev.lanthoor.spendly.ui.components.CardHeader
import dev.lanthoor.spendly.ui.components.CategoryChangeRow
import dev.lanthoor.spendly.ui.components.FittedText
import dev.lanthoor.spendly.ui.components.MeterBar
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlyCard
import dev.lanthoor.spendly.ui.components.TransactionRow
import dev.lanthoor.spendly.ui.components.budgetColor
import dev.lanthoor.spendly.ui.components.budgetWarning
import dev.lanthoor.spendly.ui.components.leftOrOver
import dev.lanthoor.spendly.ui.components.shortDay
import java.time.YearMonth

private const val CATEGORY_BUDGETS_SHOWN = 3
private const val TOP_CATEGORIES_SHOWN = 3
private const val PERCENT = 100f
private val CardPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
private val RowGap = Arrangement.spacedBy(13.dp)

/** What's left of the overall budget and of the category budgets closest to their limit. */
@Composable
fun BudgetsCard(
    budgets: List<BudgetWithProgress>,
    pace: BudgetPace?,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpendlyCard(modifier, contentPadding = CardPadding) {
        CardHeader(
            title = stringResource(R.string.title_budgets),
            actionLabel = stringResource(R.string.button_see_all),
            onAction = onSeeAll
        )
        Column(verticalArrangement = RowGap) {
            budgets.firstOrNull { it.budget.isOverallBudget() }?.let { OverallBudget(it, pace) }
            budgets.filterNot { it.budget.isOverallBudget() }
                .take(CATEGORY_BUDGETS_SHOWN)
                .forEach {
                    BudgetMeterRow(
                        name = it.category?.name ?: stringResource(R.string.label_unknown_category),
                        category = it.category,
                        left = it.budget.amount - it.currentSpent,
                        percentUsed = it.progress
                    )
                }
        }
    }
}

@Composable
private fun OverallBudget(overall: BudgetWithProgress, pace: BudgetPace?) {
    val scheme = MaterialTheme.colorScheme
    val left = overall.budget.amount - overall.currentSpent
    val color = budgetColor(overall.progress)
    Column(Modifier.semantics(mergeDescendants = true) { }) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.label_all_spending),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = MaterialTheme.typography.bodyMedium.fontSize
                ),
                modifier = Modifier.padding(end = 8.dp)
            )
            FittedText(text = leftOrOver(left), style = MaterialTheme.typography.titleSmall, color = color)
        }
        MeterBar(overall.progress / PERCENT, color)
        budgetWarning(overall.progress)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall,
                color = color,
                modifier = Modifier.padding(top = 5.dp)
            )
        }
        val perDay = pace?.perDay
        if (pace != null && perDay != null) {
            Text(
                text = pluralStringResource(
                    R.plurals.budget_per_day, pace.daysLeft, formatRupees(wholeRupees(perDay)), pace.daysLeft
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 5.dp)
            )
        }
    }
}

/** Shown instead of budgets when none is set. */
@Composable
fun TopSpendingCard(
    changes: List<CategoryChange>,
    month: YearMonth,
    onSetBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpendlyCard(modifier, contentPadding = CardPadding) {
        CardHeader(
            title = stringResource(R.string.title_top_spending),
            actionLabel = stringResource(R.string.button_set_budget),
            onAction = onSetBudget
        )
        Column(verticalArrangement = RowGap) {
            if (changes.isEmpty()) {
                Text(
                    text = if (month == AppClock.thisMonth()) {
                        stringResource(R.string.msg_nothing_spent)
                    } else {
                        stringResource(R.string.msg_nothing_spent_in, formatMonthYear(month))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val same = stringResource(R.string.same_as_month, formatShortMonth(month.minusMonths(1)))
            changes.take(TOP_CATEGORIES_SHOWN).forEach {
                CategoryChangeRow(it, largestAmount = changes.first().amount, sameText = same)
            }
        }
    }
}

@Composable
fun RecentCard(
    transactions: List<RecentTransaction>,
    categories: List<Category>,
    accounts: List<Account>,
    month: YearMonth,
    onSeeAll: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (RecentTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    SpendlyCard(modifier, contentPadding = PaddingValues(top = 4.dp, bottom = 6.dp)) {
        if (transactions.isEmpty()) {
            Text(
                text = stringResource(R.string.msg_no_data_in_month, formatMonthYear(month)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)
                    .semantics { heading() }
            )
            SecondaryButton(
                text = stringResource(R.string.button_add_a_transaction),
                onClick = onAdd,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            )
        } else {
            CardHeader(
                title = stringResource(R.string.title_recent),
                actionLabel = stringResource(R.string.button_see_all),
                onAction = onSeeAll,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        transactions.forEach { transaction ->
            when (transaction) {
                is RecentTransaction.ExpenseTransaction -> with(transaction.expense) {
                    TransactionRow(
                        title = description,
                        subtitle = recentSubtitle(date, accountId, accounts),
                        amount = amount,
                        isIncome = false,
                        category = categories.find { it.id == categoryId },
                        isFromSms = isFromSms,
                        horizontalPadding = 16.dp,
                        onClick = { onOpen(transaction) }
                    )
                }

                is RecentTransaction.IncomeTransaction -> with(transaction.income) {
                    TransactionRow(
                        title = description,
                        subtitle = recentSubtitle(date, accountId, accounts),
                        amount = amount,
                        isIncome = true,
                        category = categories.find { it.id == categoryId },
                        isFromSms = isFromSms,
                        horizontalPadding = 16.dp,
                        onClick = { onOpen(transaction) }
                    )
                }
            }
        }
    }
}

@Composable
private fun recentSubtitle(date: Long, accountId: Long, accounts: List<Account>): String {
    val day = shortDay(date.toLocalDate())
    val account = accounts.find { it.id == accountId }?.name ?: return day
    return stringResource(R.string.two_details, day, account)
}
