package dev.lanthoor.spendly.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.core.model.finance.RecurringFrequency
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout

@Composable
fun AccountType.label(): String = stringResource(
    when (this) {
        AccountType.BANK -> R.string.account_type_bank
        AccountType.CARD -> R.string.account_type_card
        AccountType.WALLET -> R.string.account_type_wallet
        AccountType.CASH -> R.string.account_type_cash
        AccountType.LOAN -> R.string.account_type_loan
        AccountType.INVESTMENT -> R.string.account_type_investment
    }
)

@Composable
fun AccountType.groupLabel(): String = stringResource(
    when (this) {
        AccountType.BANK -> R.string.account_group_bank
        AccountType.CARD -> R.string.account_group_card
        AccountType.WALLET -> R.string.account_group_wallet
        AccountType.CASH -> R.string.account_type_cash
        AccountType.LOAN -> R.string.account_group_loan
        AccountType.INVESTMENT -> R.string.account_group_investment
    }
)

@Composable
fun RecurringFrequency.label(): String = stringResource(
    when (this) {
        RecurringFrequency.DAILY -> R.string.frequency_daily
        RecurringFrequency.WEEKLY -> R.string.frequency_weekly
        RecurringFrequency.MONTHLY -> R.string.frequency_monthly
    }
)

@Composable
fun TransactionType.label(): String = stringResource(
    when (this) {
        TransactionType.EXPENSE -> R.string.label_spent
        TransactionType.INCOME -> R.string.label_received
    }
)

@Composable
fun AppTheme.label(): String = stringResource(
    when (this) {
        AppTheme.SYSTEM -> R.string.theme_system
        AppTheme.LIGHT -> R.string.theme_light
        AppTheme.DARK -> R.string.theme_dark
    }
)

@Composable
fun AppColorScheme.label(): String = stringResource(
    when (this) {
        AppColorScheme.INDIGO -> R.string.scheme_indigo
        AppColorScheme.TEAL -> R.string.scheme_teal
        AppColorScheme.PLUM -> R.string.scheme_plum
        AppColorScheme.LIME -> R.string.scheme_lime
    }
)

@Composable
fun LockTimeout.label(): String = stringResource(
    when (this) {
        LockTimeout.IMMEDIATELY -> R.string.lock_immediately
        LockTimeout.ONE_MINUTE -> R.string.lock_one_minute
        LockTimeout.FIVE_MINUTES -> R.string.lock_five_minutes
        LockTimeout.FIFTEEN_MINUTES -> R.string.lock_fifteen_minutes
    }
)
