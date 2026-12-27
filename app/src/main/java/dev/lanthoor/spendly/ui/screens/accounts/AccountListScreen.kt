package dev.lanthoor.spendly.ui.screens.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.ui.components.AccountTile
import dev.lanthoor.spendly.ui.components.EmptyState
import dev.lanthoor.spendly.ui.components.FormEventToasts
import dev.lanthoor.spendly.ui.components.FormMessages
import dev.lanthoor.spendly.ui.components.GroupCard
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SectionLabel
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar
import dev.lanthoor.spendly.ui.components.SpokenRecovery
import dev.lanthoor.spendly.ui.components.groupLabel

private val messages = FormMessages(
    added = R.string.msg_account_added,
    saved = R.string.msg_account_updated,
    deleted = R.string.msg_account_deleted,
    deleteFailed = R.string.error_delete_account
)

@Composable
fun AccountListScreen(onBack: () -> Unit, viewModel: AccountViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FormEventToasts(viewModel.events, messages, viewModel::save)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SpendlyTopAppBar(
            title = stringResource(R.string.title_accounts),
            onBack = onBack,
            actions = {
                SpendlyIconButton(
                    icon = SpendlyIcons.Add,
                    contentDescription = stringResource(R.string.cd_add_account),
                    onClick = { viewModel.open() },
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )
        val current = state
        SpokenRecovery(
            hasFailed = current == AccountListState.Error,
            hasLoaded = current is AccountListState.Success
        )
        when (current) {
            AccountListState.Loading -> LoadingIndicator()
            AccountListState.Error ->
                LoadFailedState(stringResource(R.string.error_load_accounts), viewModel::retry)

            is AccountListState.Success -> if (current.accounts.isEmpty()) {
                EmptyState(
                    icon = SpendlyIcons.Bank,
                    title = stringResource(R.string.label_no_accounts_yet),
                    description = stringResource(R.string.msg_no_accounts_yet)
                ) {
                    PrimaryButton(stringResource(R.string.button_add_an_account), { viewModel.open() })
                }
            } else {
                AccountGroups(current.accounts, viewModel::open)
            }
        }
    }
    AccountEditor(viewModel, (state as? AccountListState.Success)?.accounts.orEmpty())
}

@Composable
private fun AccountGroups(accounts: List<AccountSummary>, onOpen: (Account) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        )
    ) {
        accounts.byType().forEach { (type, group) ->
            item(key = type) {
                SectionLabel(type.groupLabel())
                GroupCard { group.forEach { AccountRow(it, onOpen) } }
            }
        }
    }
}

@Composable
private fun AccountRow(summary: AccountSummary, onOpen: (Account) -> Unit) {
    val account = summary.account
    val count = pluralStringResource(
        R.plurals.transaction_count, summary.transactionCount, summary.transactionCount
    )
    if (account.id == Account.DEFAULT_ACCOUNT_ID) {
        ListRow(
            title = account.name,
            subtitle = stringResource(R.string.label_your_default_account),
            leading = { AccountTile(account) },
            onClick = { onOpen(account) },
            trailing = { DefaultBadge() }
        )
    } else {
        ListRow(
            title = account.name,
            subtitle = count,
            leading = { AccountTile(account) },
            onClick = { onOpen(account) }
        )
    }
}

@Composable
private fun DefaultBadge() {
    Text(
        text = stringResource(R.string.label_default),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}
