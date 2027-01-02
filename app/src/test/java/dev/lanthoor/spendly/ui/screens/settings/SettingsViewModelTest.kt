package dev.lanthoor.spendly.ui.screens.settings

import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.testing.FakeAi
import dev.lanthoor.spendly.testing.fakeEnrichment
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.FakeScreenLock
import dev.lanthoor.spendly.testing.FakeSmsScanner
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.recurring
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class SettingsViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val today = LocalDate.now()
    private val accounts = FakeAccounts()
    private val expenses = FakeExpenses(expense(1, 300))
    private val preferences = FakePreferences()
    private val screenLock = FakeScreenLock()
    private val scanner = FakeSmsScanner()
    private val ai = FakeAi()
    private val viewModel by lazy {
        SettingsViewModel(
            preferences,
            accounts,
            FakeBudgets(
                Budget(1, null, 100_000, today.monthValue, today.year),
                Budget(2, 1, 50_000, today.monthValue, today.year)
            ),
            expenses,
            FakeIncomes(),
            FakeRecurring(recurring(1)),
            FakeCategories(),
            BuildBudgetListStateUseCase(),
            screenLock,
            scanner,
            fakeEnrichment(preferences, ai)
        )
    }

    @Test
    fun `a phone without AI has no AI details to turn on`() {
        assertNull(runBlocking { withTimeoutOrNull(500) { viewModel.aiDetails.first { it != null } } })
    }

    @Test
    fun `turning AI details off fetches nothing, and turning them on may`() {
        ai.availability = AiModelAvailability.DOWNLOADABLE
        assertEquals(true, viewModel.aiDetails.await { it != null })

        viewModel.setAiDetails(false)
        assertEquals(false, viewModel.aiDetails.await { it == false })
        runBlocking { fakeEnrichment(preferences, ai).refreshModelAvailability() }
        assertEquals(false, ai.askedToDownload.last())

        viewModel.setAiDetails(true)
        viewModel.aiDetails.await { it == true }
        assertEquals(true, ai.askedToDownload.last())
    }

    @Test
    fun `the rows sum up the money settings`() {
        val expected = MoneySummary(accounts.table.all.size, budgetCount = 2, budgetLeft = 70_000, recurringCount = 1, categoryCount = 19)
        assertEquals(expected, viewModel.money.await { it != null })
    }

    @Test
    fun `the rows say less when the money cannot be loaded`() {
        expenses.table.isBroken = true
        assertNull(runBlocking { withTimeoutOrNull(500) { viewModel.money.first { it != null } } })
    }

    @Test
    fun `asking for a scan twice starts one, and shows it until it ends`() {
        viewModel.startScan()
        viewModel.startScan()
        viewModel.isScanning.await { it }
        assertEquals(1, scanner.started)

        scanner.isScanning.value = false
        viewModel.isScanning.await { !it }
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
        viewModel.setLockTimeout(LockTimeout.FIVE_MINUTES)
        viewModel.lockTimeout.await { it == LockTimeout.FIVE_MINUTES }
    }

    @Test
    fun `the app lock shows as off while the phone has no screen lock`() {
        preferences.isLockOn.value = true
        viewModel.isLockOn.await { it }
        screenLock.isSet = false
        viewModel.checkScreenLock()
        viewModel.isLockOn.await { !it }
        viewModel.hasScreenLock.await { !it }
        assertTrue("the choice is kept", preferences.isLockOn.value)
        screenLock.isSet = true
        viewModel.checkScreenLock()
        viewModel.isLockOn.await { it }
    }
}
