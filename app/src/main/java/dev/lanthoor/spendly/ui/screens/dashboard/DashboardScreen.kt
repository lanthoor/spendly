package dev.lanthoor.spendly.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.MonthPickerDialog
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.floatingBarPadding
import dev.lanthoor.spendly.ui.screens.dashboard.components.BudgetsCard
import dev.lanthoor.spendly.ui.screens.dashboard.components.HeroCarousel
import dev.lanthoor.spendly.ui.screens.dashboard.components.RecentCard
import dev.lanthoor.spendly.ui.screens.dashboard.components.TopSpendingCard
import java.time.YearMonth

private const val RECENT_SHOWN = 5

/** Balance, budgets and the latest transactions of one month. */
@Composable
fun DashboardScreen(
    onNavigateToBudgets: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (RecentTransaction) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val month = YearMonth.of(selectedYear, selectedMonth)

    Column(modifier.fillMaxSize()) {
        MonthBar(month, onChange = { viewModel.selectMonth(it.year, it.monthValue) })
        when (val current = state) {
            is DashboardUiState.Loading -> LoadingIndicator(message = stringResource(R.string.msg_loading_dashboard))

            is DashboardUiState.Error -> LoadFailedState(
                title = stringResource(R.string.error_load_dashboard),
                onRetry = viewModel::refresh
            )

            is DashboardUiState.Success -> DashboardContent(
                state = current,
                month = month,
                onNavigateToBudgets = onNavigateToBudgets,
                onNavigateToTransactions = onNavigateToTransactions,
                onAddTransaction = onAddTransaction,
                onOpenTransaction = onOpenTransaction
            )
        }
    }
}

@Composable
private fun DashboardContent(
    state: DashboardUiState.Success,
    month: YearMonth,
    onNavigateToBudgets: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (RecentTransaction) -> Unit
) {
    val sidePadding = Modifier.padding(horizontal = 16.dp)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = floatingBarPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "hero") { HeroCarousel(state.overview, month) }
        item(key = "budgets") {
            if (state.budgets.isEmpty()) {
                TopSpendingCard(state.overview.categoryChanges, month, onNavigateToBudgets, sidePadding)
            } else {
                BudgetsCard(state.budgets, state.overview.overallPace, onNavigateToBudgets, sidePadding)
            }
        }
        item(key = "recent") {
            RecentCard(
                transactions = state.recentTransactions.take(RECENT_SHOWN),
                categories = state.allCategories,
                accounts = state.allAccounts,
                month = month,
                onSeeAll = onNavigateToTransactions,
                onAdd = onAddTransaction,
                onOpen = onOpenTransaction,
                modifier = sidePadding
            )
        }
    }
}

/** The shown month as an outlined button, with arrows to the months beside it. */
@Composable
private fun MonthBar(month: YearMonth, onChange: (YearMonth) -> Unit) {
    var isPickerOpen by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val name = formatMonthYear(month)
    val spoken = stringResource(R.string.cd_choose_month, name)
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpendlyIconButton(
            SpendlyIcons.Previous,
            stringResource(R.string.cd_previous_month),
            { onChange(month.minusMonths(1)) }
        )
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(shape)
                .clickable(role = Role.Button) { isPickerOpen = true }
                .semantics(mergeDescendants = true) { contentDescription = spoken }
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .background(scheme.surface, shape)
                    .border(1.5.dp, scheme.outline, shape)
                    .padding(start = 14.dp, end = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(SpendlyIcons.Calendar, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                // With large text the year goes on a second line
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        SpendlyIconButton(
            SpendlyIcons.Next,
            stringResource(R.string.cd_next_month),
            { onChange(month.plusMonths(1)) }
        )
    }

    if (isPickerOpen) {
        MonthPickerDialog(
            selectedYear = month.year,
            selectedMonth = month.monthValue,
            onMonthSelected = { year, value -> onChange(YearMonth.of(year, value)) },
            onDismiss = { isPickerOpen = false }
        )
    }
}
