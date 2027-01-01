package dev.lanthoor.spendly.ui.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.CategoryTile
import dev.lanthoor.spendly.ui.components.FormEventToasts
import dev.lanthoor.spendly.ui.components.FormMessages
import dev.lanthoor.spendly.ui.components.GroupCard
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.SectionLabel
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar
import dev.lanthoor.spendly.ui.components.SpokenRecovery

private val messages = FormMessages(
    added = R.string.msg_category_added,
    saved = R.string.msg_category_updated,
    deleted = R.string.msg_category_deleted,
    deleteFailed = R.string.error_delete_category
)

@Composable
fun CategoryListScreen(onBack: () -> Unit, viewModel: CategoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FormEventToasts(viewModel.events, messages, viewModel::save)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SpendlyTopAppBar(
            title = stringResource(R.string.title_categories),
            onBack = onBack,
            actions = {
                SpendlyIconButton(
                    icon = SpendlyIcons.Add,
                    contentDescription = stringResource(R.string.cd_add_category),
                    onClick = { viewModel.open() },
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )
        val current = state
        SpokenRecovery(
            hasFailed = current == CategoryListState.Error,
            hasLoaded = current is CategoryListState.Success
        )
        when (current) {
            CategoryListState.Loading -> LoadingIndicator()
            CategoryListState.Error ->
                LoadFailedState(stringResource(R.string.error_load_categories), viewModel::retry)

            is CategoryListState.Success -> Categories(current, viewModel::open)
        }
    }
    CategoryEditor(viewModel, (state as? CategoryListState.Success)?.own.orEmpty())
}

@Composable
private fun Categories(state: CategoryListState.Success, onOpen: (Category) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        )
    ) {
        item(key = "own") {
            SectionLabel(stringResource(R.string.section_your_categories))
            if (state.own.isEmpty()) {
                Text(
                    text = stringResource(R.string.msg_no_own_categories),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            } else {
                GroupCard { state.own.forEach { OwnRow(it, onOpen) } }
            }
        }
        item(key = "builtIn") {
            SectionLabel(stringResource(R.string.section_built_in_categories))
            GroupCard {
                state.builtIn.forEach { category ->
                    ListRow(title = category.name, leading = { CategoryTile(category) })
                }
            }
        }
    }
}

@Composable
private fun OwnRow(summary: CategorySummary, onOpen: (Category) -> Unit) {
    val count = summary.transactionCount
    ListRow(
        title = summary.category.name,
        subtitle = pluralStringResource(R.plurals.transaction_count, count, count),
        leading = { CategoryTile(summary.category) },
        onClick = { onOpen(summary.category) }
    )
}
