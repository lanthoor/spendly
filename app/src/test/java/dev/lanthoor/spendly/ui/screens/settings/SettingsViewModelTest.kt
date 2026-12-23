package dev.lanthoor.spendly.ui.screens.settings

import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.recurring
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class SettingsViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private class FakePreferences : PreferencesRepository by unused() {
        val appTheme = MutableStateFlow(AppTheme.SYSTEM)
        val scheme = MutableStateFlow(AppColorScheme.INDIGO)
        val readsSms = MutableStateFlow(false)
        val isLockOn = MutableStateFlow(false)
        val timeout = MutableStateFlow(LockTimeout.IMMEDIATELY)
        override fun getTheme() = appTheme
        override suspend fun setTheme(theme: AppTheme) { appTheme.value = theme }
        override fun getColorScheme() = scheme
        override suspend fun setColorScheme(scheme: AppColorScheme) { this.scheme.value = scheme }
        override fun getSmsAutoDetectionEnabled() = readsSms
        override suspend fun setSmsAutoDetectionEnabled(enabled: Boolean) { readsSms.value = enabled }
        override fun getAppLockEnabled() = isLockOn
        override suspend fun setAppLockEnabled(enabled: Boolean) { isLockOn.value = enabled }
        override fun getLockTimeout() = timeout
        override suspend fun setLockTimeout(timeout: LockTimeout) { this.timeout.value = timeout }
    }

    private val today = LocalDate.now()
    private val accounts = FakeAccounts()
    private val viewModel by lazy {
        SettingsViewModel(
            FakePreferences(),
            accounts,
            FakeBudgets(
                Budget(1, null, 100_000, today.monthValue, today.year),
                Budget(2, 1, 50_000, today.monthValue, today.year)
            ),
            FakeExpenses(expense(1, 300)),
            FakeRecurring(recurring(1)),
            BuildBudgetListStateUseCase()
        )
    }

    @Test
    fun `the rows sum up the money settings`() {
        val expected = MoneySummary(accounts.table.all.size, budgetCount = 2, budgetLeft = 70_000, recurringCount = 1)
        assertEquals(expected, viewModel.money.await { it != null })
    }

    @Test
    fun `each choice is stored on its own`() {
        viewModel.setTheme(AppTheme.DARK)
        viewModel.setColorScheme(AppColorScheme.PLUM)
        viewModel.setReadsSms(true)
        viewModel.setLockOn(true)
        viewModel.theme.await { it == AppTheme.DARK }
        viewModel.colorScheme.await { it == AppColorScheme.PLUM }
        viewModel.readsSms.await { it }
        viewModel.isLockOn.await { it }
        assertEquals(LockTimeout.IMMEDIATELY, viewModel.lockTimeout.await())
    }
}
