package dev.lanthoor.spendly.ui.screens.settings

import dev.lanthoor.spendly.testing.FakeIncomes
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import dev.lanthoor.spendly.BuildConfig
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.YearType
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
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.recurring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SettingsScreensTest : ScreenTest() {
    private val today = LocalDate.now()
    private val preferences = FakePreferences()
    private val screenLock = FakeScreenLock()
    private val scanner = FakeSmsScanner()
    private val ai = FakeAi()
    private val visited = mutableListOf<String>()

    private fun budget(id: Long, categoryId: Long?, rupees: Long) =
        Budget(id, categoryId, rupees * 100, today.monthValue, today.year)

    private fun open(budgets: FakeBudgets = FakeBudgets(), recurring: FakeRecurring = FakeRecurring()) {
        val viewModel = SettingsViewModel(
            preferences, FakeAccounts(), budgets, FakeExpenses(expense(1, 300)), FakeIncomes(), recurring, FakeCategories(),
            BuildBudgetListStateUseCase(), screenLock, scanner, fakeEnrichment(preferences, ai)
        )
        val links = SettingsLinks(
            onAccounts = { visited += "accounts" },
            onCategories = { visited += "categories" },
            onBudgets = { visited += "budgets" },
            onRecurring = { visited += "recurring" },
            onImportExport = { visited += "backup" },
            onAbout = { visited += "about" }
        )
        show { SettingsScreen(links, viewModel) }
    }

    @Test
    fun aiDetails_canBeTurnedOffAndOn_onAPhoneThatHasTheAi() {
        ai.availability = AiModelAvailability.AVAILABLE
        open()
        sees(text(R.string.settings_ai_details))

        tap(text(R.string.settings_ai_details))
        compose.waitUntil { !preferences.ai.value.enabled }
        tap(text(R.string.settings_ai_details))
        compose.waitUntil { preferences.ai.value.enabled }
    }

    @Test
    fun aPhoneWithoutAi_isNotAskedAboutAiDetails() {
        open()
        sees(text(R.string.title_accounts))
        doesNotSee(text(R.string.settings_ai_details))
    }

    @Test
    fun theFinancialYear_canBeChosen() {
        open()
        sees(text(R.string.year_april_to_march))

        tap(text(R.string.label_financial_year))
        tap(text(R.string.year_january_to_december))
        compose.waitUntil { preferences.year.value == YearType.CALENDAR }
        sees(text(R.string.year_january_to_december))
    }

    @Test
    fun everyRowLeadsToItsScreen() {
        open(FakeBudgets(budget(1, null, 1_000)), FakeRecurring(recurring(1)))
        sees(plural(R.plurals.account_count, 1, 1), text(R.string.budget_left_this_month, "₹700"))
        sees(text(R.string.active_count, 1))
        tap(text(R.string.title_accounts))
        tap(text(R.string.title_budgets))
        tap(text(R.string.settings_recurring_transactions))
        tap(text(R.string.screen_data_management_title))
        tap(text(R.string.settings_about_spendly))
        assertEquals(listOf("accounts", "budgets", "recurring", "backup", "about"), visited)
    }

    @Test
    fun theBudgetRow_saysWhenItIsOverspent() {
        open(FakeBudgets(budget(1, null, 100)))
        sees(text(R.string.budget_over_this_month, "₹200"), text(R.string.none_yet))
    }

    @Test
    fun theBudgetRow_countsCategoryBudgets() {
        open(FakeBudgets(budget(1, 1, 100), budget(2, 2, 100)))
        sees(plural(R.plurals.category_budget_count, 2, 2))
    }

    @Test
    fun themeAndColours_areStoredWhenPicked() {
        open()
        tap(text(R.string.theme_dark))
        button(text(R.string.theme_dark)).assertIsSelected()
        tap(text(R.string.scheme_teal))
        assertEquals(AppTheme.DARK to AppColorScheme.TEAL, preferences.appTheme.value to preferences.scheme.value)
    }

    @Test
    fun readingSms_startsOnceItIsAllowed_andCanBeTurnedOff() {
        phone.isAllowed = true
        open()
        val row = text(R.string.settings_enable_sms_auto_detection)
        button(row).assertIsOff()
        tap(row)
        button(row).assertIsOn()
        tap(row)
        button(row).assertIsOff()
        assertEquals("Asked only when turning it on", 1, phone.asked.size)
    }

    @Test
    fun withoutSmsAccess_itLeadsToThePhonesSettings() {
        open()
        tap(text(R.string.settings_enable_sms_auto_detection))
        sees(text(R.string.title_sms_permission_required))
        tap(text(R.string.button_not_now))
        assertFalse(preferences.readsSms.value)

        // Turned on earlier, with the access taken away since
        preferences.readsSms.value = true
        sees(text(R.string.settings_scan_needs_access))
        tap(text(R.string.button_scan))
        phone.hasAppsForLinks = false
        tap(text(R.string.button_open_settings))
        doesNotSee(text(R.string.title_sms_permission_required))
        assertEquals(
            listOf(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Settings.ACTION_SETTINGS),
            phone.opened.map { it.action }
        )
    }

    @Test
    fun scanning_isOffAndSaysWhy_whileBankSmsIsNotRead() {
        phone.isAllowed = true
        open()
        sees(text(R.string.settings_scan_needs_reading_on))
        // One thing to TalkBack: what it is and why it is off
        compose.onNode(
            hasText(text(R.string.settings_scan_historical_sms)) and hasText(text(R.string.settings_scan_needs_reading_on))
        ).assertExists()
        button(text(R.string.button_scan)).assertIsNotEnabled()

        tap(text(R.string.settings_enable_sms_auto_detection))
        sees(text(R.string.settings_scan_historical_sms_desc))
        button(text(R.string.button_scan)).assertIsEnabled()
    }

    @Test
    fun scan_isOffWhileOneRuns_andComesBackWhenItEnds() {
        phone.isAllowed = true
        preferences.readsSms.value = true
        open()
        tap(text(R.string.button_scan))
        sees(text(R.string.settings_scan_running))
        button(text(R.string.button_scan)).assertIsNotEnabled()
        assertEquals(1, scanner.started)

        scanner.isScanning.value = false
        sees(text(R.string.settings_scan_historical_sms_desc))
        button(text(R.string.button_scan)).assertIsEnabled()
    }

    @Test
    fun widgets_areLockedByTheAppLock_andCanBeUnlocked() {
        open()
        val row = text(R.string.settings_lock_widgets)
        button(row).assertIsOff()
        tap(text(R.string.settings_app_lock))
        button(row).assertIsOn()
        tap(row)
        button(row).assertIsOff()
        assertEquals(false, preferences.widgetsLocked.value)
    }

    @Test
    fun theLockTimeout_canBeChosenWhileTheLockIsOn() {
        preferences.isLockOn.value = true
        open()
        tap(text(R.string.label_lock_timeout))
        sees(text(R.string.msg_app_lock_timeout_desc))
        tap(text(R.string.lock_five_minutes))
        doesNotSee(text(R.string.msg_app_lock_timeout_desc))
        assertEquals(LockTimeout.FIVE_MINUTES, preferences.timeout.value)

        tap(text(R.string.settings_app_lock))
        doesNotSee(text(R.string.label_lock_timeout))
    }

    @Test
    fun theLock_needsAScreenLockOnThePhone() {
        screenLock.isSet = false
        preferences.isLockOn.value = true
        open()
        val row = text(R.string.settings_app_lock)
        button(row).assertIsOff()
        sees(text(R.string.settings_app_lock_unavailable))
        doesNotSee(text(R.string.label_lock_timeout))
        tap(row)
        sees(text(R.string.title_device_security_required))
        tap(text(R.string.button_open_settings))
        assertEquals(listOf(Settings.ACTION_SECURITY_SETTINGS), phone.opened.map { it.action })
        assertTrue("The choice is kept", preferences.isLockOn.value)
    }

    @Test
    fun theLock_canBeTurnedOnWithAScreenLockOnThePhone() {
        open()
        val row = text(R.string.settings_app_lock)
        sees(text(R.string.settings_app_lock_desc))
        button(row).assertIsOff()
        tap(row)
        button(row).assertIsOn()
        sees(text(R.string.label_lock_timeout))
        assertTrue(preferences.isLockOn.value)
    }

    @Test
    fun about_showsTheVersionAndOpensLinks() {
        var closed = 0
        show { AboutScreen { closed++ } }
        sees(text(R.string.label_version, BuildConfig.VERSION_NAME), "lanthoor.dev/spendly")
        tap(text(R.string.title_visit_website))
        tap(text(R.string.title_contact_us))
        assertEquals(
            listOf(
                Intent.ACTION_VIEW to text(R.string.subtitle_website),
                Intent.ACTION_SENDTO to "mailto:" + text(R.string.subtitle_contact_email)
            ),
            phone.opened.map { it.action to it.dataString }
        )
        phone.hasAppsForLinks = false
        tap(text(R.string.title_visit_website))
        sees(text(R.string.error_no_app_for_link))
        tap(text(R.string.cd_navigate_back))
        assertEquals(1, closed)
    }
}
