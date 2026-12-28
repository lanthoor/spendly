package dev.lanthoor.spendly.ui.screens.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.wholeRupees
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.usecase.dashboard.BudgetPace
import dev.lanthoor.spendly.ui.components.CategoryTile
import dev.lanthoor.spendly.ui.components.EmptyState
import dev.lanthoor.spendly.ui.components.FittedText
import dev.lanthoor.spendly.ui.components.FormEventToasts
import dev.lanthoor.spendly.ui.components.FormMessages
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.MeterBar
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SpendlyCard
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar
import dev.lanthoor.spendly.ui.components.SpokenRecovery
import dev.lanthoor.spendly.ui.components.budgetColor
import dev.lanthoor.spendly.ui.components.budgetWarning
import dev.lanthoor.spendly.ui.components.heroBudgetColor
import dev.lanthoor.spendly.ui.components.leftOrOver
import dev.lanthoor.spendly.ui.components.wordsAndAmount
import dev.lanthoor.spendly.ui.theme.spendlyColors
import java.time.YearMonth

private const val PERCENT = 100f
private const val TRACK_ON_HERO = 0.25f

private val messages = FormMessages(
    added = R.string.msg_budget_added,
    saved = R.string.msg_budget_updated,
    deleted = R.string.msg_budget_deleted,
    deleteFailed = R.string.error_delete_budget
)

@Composable
fun BudgetListScreen(onBack: () -> Unit, viewModel: BudgetViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FormEventToasts(viewModel.events, messages, viewModel::save)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SpendlyTopAppBar(
            title = stringResource(R.string.title_budgets),
            onBack = onBack,
            actions = {
                SpendlyIconButton(
                    icon = SpendlyIcons.Add,
                    contentDescription = stringResource(R.string.title_add_budget),
                    onClick = viewModel::openNew,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )
        val current = state
        SpokenRecovery(
            hasFailed = current == BudgetListState.Error,
            hasLoaded = current is BudgetListState.Success
        )
        when (current) {
            BudgetListState.Loading -> LoadingIndicator()
            BudgetListState.Error -> LoadFailedState(stringResource(R.string.error_load_budgets), viewModel::retry)
            is BudgetListState.Success -> if (current.budgets.isEmpty()) {
                EmptyState(
                    icon = SpendlyIcons.Budgets,
                    title = stringResource(R.string.label_no_budgets_configured),
                    description = stringResource(R.string.msg_no_budgets_yet)
                ) {
                    PrimaryButton(stringResource(R.string.button_add_a_budget), viewModel::openNew)
                }
            } else {
                Budgets(current, viewModel::open)
            }
        }
    }
    (state as? BudgetListState.Success)?.let { BudgetEditor(viewModel, it) }
}

@Composable
private fun Budgets(state: BudgetListState.Success, onOpen: (Budget) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        state.overall?.let { overall ->
            item(key = "overall") {
                OverallCard(overall, state.pace, state.month) { onOpen(overall.budget) }
            }
        }
        items(state.byCategory, key = { it.budget.id }) { budget ->
            CategoryBudgetCard(budget) { onOpen(budget.budget) }
        }
    }
}

@Composable
private fun OverallCard(overall: BudgetWithProgress, pace: BudgetPace?, month: YearMonth, onClick: () -> Unit) {
    val colors = MaterialTheme.spendlyColors
    val small = MaterialTheme.typography.bodyMedium
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.hero)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.all_spending_in, formatMonthName(month)),
                style = small,
                color = colors.heroSecondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.percent, overall.progress.toInt()),
                style = small,
                color = colors.heroSecondary
            )
        }
        FittedText(
            text = leftOrOver(overall.budget.amount - overall.currentSpent),
            style = MaterialTheme.typography.displaySmall,
            color = Color.White,
            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
        )
        MeterBar(
            fraction = overall.progress / PERCENT,
            color = heroBudgetColor(overall.progress),
            height = 10.dp,
            track = Color.Black.copy(alpha = TRACK_ON_HERO)
        )
        budgetWarning(overall.progress)?.let {
            // White, as not every warning colour is readable as text on every scheme's card
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(spentOf(overall), style = small, color = colors.heroTertiary)
            pace?.perDay?.let {
                Text(
                    text = stringResource(R.string.amount_a_day, formatRupees(wholeRupees(it))),
                    style = small,
                    color = colors.heroTertiary
                )
            }
        }
    }
}

@Composable
private fun CategoryBudgetCard(budget: BudgetWithProgress, onClick: () -> Unit) {
    val color = budgetColor(budget.progress)
    SpendlyCard(onClick = onClick) {
        BudgetHeading(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            CategoryTile(budget.category)
            Column {
                Text(
                    text = budget.category?.name ?: stringResource(R.string.label_unknown_category),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = spentOf(budget),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            FittedText(
                text = leftOrOver(budget.budget.amount - budget.currentSpent),
                style = MaterialTheme.typography.titleSmall,
                color = color
            )
        }
        MeterBar(budget.progress / PERCENT, color)
        budgetWarning(budget.progress)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall,
                color = color,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/**
 * The tile, the words and the amount of a category budget, in a row where they fit. With large text
 * the amount goes under the words, and the words under the tile, so that no word or amount is broken.
 */
@Composable
private fun BudgetHeading(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { (tile, words, amount), constraints ->
        val width = constraints.maxWidth
        val gap = 12.dp.roundToPx()
        val icon = tile.measure(Constraints())
        val longestWord = words.minIntrinsicWidth(Constraints.Infinity)
        val indent = icon.width + gap
        val isBesideTile = longestWord <= width - indent
        val room = if (isBesideTile) width - indent else width
        val sum = amount.measure(Constraints(maxWidth = room))
        val block = wordsAndAmount(words, sum, room, longestWord)
        val height = if (isBesideTile) maxOf(icon.height, block.height) else icon.height + gap + block.height
        layout(width, height) {
            if (isBesideTile) {
                icon.placeRelative(0, (height - icon.height) / 2)
                block.place(this, indent, (height - block.height) / 2)
            } else {
                icon.placeRelative(0, 0)
                block.place(this, 0, icon.height + gap)
            }
        }
    }
}

@Composable
private fun spentOf(budget: BudgetWithProgress): String =
    stringResource(R.string.spent_of, formatRupees(budget.currentSpent), formatRupees(budget.budget.amount))
