package dev.lanthoor.spendly.ui.screenshots

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.isRoot
import androidx.lifecycle.SavedStateHandle
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.usecase.analytics.BuildAnalyticsStateUseCase
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.domain.usecase.dashboard.BuildDashboardSummaryUseCase
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.fakeEnrichment
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeAi
import dev.lanthoor.spendly.testing.FakeAiDetails
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.FakeReceipts
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.FakeScreenLock
import dev.lanthoor.spendly.testing.FakeSmsScanner
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.ui.screens.SplashScreen
import dev.lanthoor.spendly.ui.screens.analytics.AnalyticsScreen
import dev.lanthoor.spendly.ui.screens.analytics.AnalyticsViewModel
import dev.lanthoor.spendly.ui.screens.categories.CATEGORY_COLORS
import dev.lanthoor.spendly.ui.screens.categories.CategoryListScreen
import dev.lanthoor.spendly.ui.screens.categories.CategoryViewModel
import dev.lanthoor.spendly.ui.screens.dashboard.DashboardScreen
import dev.lanthoor.spendly.ui.screens.dashboard.DashboardViewModel
import dev.lanthoor.spendly.ui.screens.editor.AddTransactionScreen
import dev.lanthoor.spendly.ui.screens.editor.EditTransactionScreen
import dev.lanthoor.spendly.ui.screens.editor.TransactionEditorViewModel
import dev.lanthoor.spendly.ui.screens.settings.SettingsLinks
import dev.lanthoor.spendly.ui.screens.settings.SettingsScreen
import dev.lanthoor.spendly.ui.screens.settings.SettingsViewModel
import dev.lanthoor.spendly.ui.screens.transactions.TransactionListScreen
import dev.lanthoor.spendly.ui.screens.transactions.TransactionListViewModel
import dev.lanthoor.spendly.utils.BudgetNotificationService
import dev.lanthoor.spendly.utils.ReceiptStore
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val ZONE = ZoneId.of("Asia/Kolkata")
private val TODAY = LocalDate.of(2026, 3, 18)

// In ZONE, not the machine's own: the rows are made before the test sets the time zone
private fun day(daysAgo: Long) = TODAY.minusDays(daysAgo).atStartOfDay(ZONE).toInstant().toEpochMilli()

private fun spent(id: Long, rupees: Long, name: String, category: Long, daysAgo: Long): Expense =
    expense(id, rupees, categoryId = category, date = day(daysAgo)).copy(description = name)

private fun received(id: Long, rupees: Long, name: String, daysAgo: Long): Income =
    income(id, rupees, date = day(daysAgo)).copy(description = name)

/**
 * The main screens as pictures, compared with the ones in src/test/screenshots, so that a change in
 * how a screen looks does not pass unnoticed. When the change is wanted, take the pictures again and
 * commit them:
 *
 *     ./gradlew testDebugUnitTest --tests '*ScreenshotTest*' -PrecordScreenshots
 *
 * When they differ, build/outputs/roborazzi shows each old picture beside the new one.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenshotTest(private val size: String) : ScreenTest() {
    private val expenses = FakeExpenses(
        spent(1, 420, "Dinner at the corner restaurant", 1, 0),
        spent(2, 60, "Metro", 2, 1),
        spent(3, 18_000, "Rent", 3, 17),
        spent(4, 2_350, "Groceries", 4, 3),
        spent(5, 16_000, "Last month", 3, 40)
    )
    private val incomes = FakeIncomes(received(6, 82_000, "Salary", 17), received(7, 80_000, "Salary", 45))
    private val budgets = FakeBudgets(
        Budget(1, null, 4_000_000, TODAY.monthValue, TODAY.year),
        Budget(2, 1, 50_000, TODAY.monthValue, TODAY.year)
    )
    private val categories = FakeCategories()
    private val accounts = FakeAccounts()
    private val preferences = FakePreferences()

    private lateinit var zone: TimeZone
    private lateinit var locale: Locale

    @Before
    fun stopTheWorld() {
        zone = TimeZone.getDefault()
        locale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(ZONE))
        Locale.setDefault(Locale.forLanguageTag("en-IN"))
        AppClock.stopped = Clock.fixed(TODAY.atTime(10, 30).atZone(ZONE).toInstant(), ZONE)
        // As with "Remove animations", so nothing is caught half way
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun startItAgain() {
        AppClock.stopped = null
        TimeZone.setDefault(zone)
        Locale.setDefault(locale)
    }

    /**
     * Takes the picture once everything in [ready] is on the screen. Name something from each thing
     * the screen loads, or the picture can be taken before it is all there.
     */
    private fun picture(
        name: String,
        vararg ready: String,
        arrived: () -> Boolean = { true },
        theme: AppTheme = AppTheme.LIGHT,
        screen: @Composable () -> Unit
    ) {
        show(theme = theme) { screen() }
        ready.forEach { seesPart(it) }
        compose.waitUntil(timeoutMillis = 30_000) { arrived() }
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("src/test/screenshots/${name}_$size.png")
    }

    @Test
    fun dashboard() {
        val viewModel = DashboardViewModel(
            expenses, incomes, categories, accounts, budgets, preferences, BuildDashboardSummaryUseCase()
        )
        picture("dashboard", "₹") { DashboardScreen({}, {}, {}, {}, viewModel = viewModel) }
    }

    @Test
    fun transactions() {
        val details = FakeAiDetails()
        val viewModel = TransactionListViewModel(
            SavedStateHandle(),
            expenses, incomes, categories, accounts, preferences, details,
            EnrichSmsTransactionsUseCase(
                categories, expenses, incomes, preferences, details, FakeAi(), AiEnrichmentEngine()
            )
        )
        // Whether the phone has its own AI arrives later, and changes the button for it
        val arrived = { viewModel.aiSettings.value.availability != AiModelAvailability.UNKNOWN }
        picture("transactions", "Metro", arrived = arrived) {
            TransactionListScreen(onAddTransaction = {}, onOpenTransaction = {}, viewModel = viewModel)
        }
    }

    @Test
    fun analytics() {
        val viewModel = AnalyticsViewModel(expenses, incomes, categories, budgets, preferences, BuildAnalyticsStateUseCase())
        picture("analytics", "₹") { AnalyticsScreen({}, viewModel) }
    }

    private fun editorViewModel(vararg route: Pair<String, Any>): TransactionEditorViewModel {
        val receipts = FakeReceipts()
        return TransactionEditorViewModel(
            savedState = SavedStateHandle(route.toMap()),
            expenseRepository = expenses,
            incomeRepository = incomes,
            receiptRepository = receipts,
            receiptStore = ReceiptStore(phone, receipts),
            budgetNotificationService = BudgetNotificationService(phone, FakeBudgets(), expenses, FakeIncomes(), categories),
            appScope = CoroutineScope(Dispatchers.Unconfined),
            categoryRepository = categories,
            accountRepository = accounts,
            budgetRepository = budgets
        )
    }

    @Test
    fun add() {
        val viewModel = editorViewModel()
        picture("add", "Travel", "My Account") { AddTransactionScreen({}, viewModel) }
    }

    @Test
    fun addRefund() {
        val viewModel = editorViewModel()
        show { AddTransactionScreen({}, viewModel) }
        seesPart("Travel")
        tap(text(R.string.label_received))
        tap("Refund")
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("src/test/screenshots/add_refund_$size.png")
    }

    @Test
    fun refundedExpense() {
        incomes.table.add(received(8, 150, "Money back", 2).copy(categoryId = 108, linkedExpenseId = 1))
        val viewModel = editorViewModel(TransactionEditorViewModel.ARG_EXPENSE_ID to 1L)
        picture("refunded_expense", "Dinner", "My Account") {
            EditTransactionScreen(TransactionType.EXPENSE, {}, viewModel)
        }
    }

    @Test
    fun splash() = picture("splash", "Spendly") { SplashScreen(InitializationState.Loading) {} }

    @Test
    fun settings() {
        val viewModel = SettingsViewModel(
            preferences, accounts, budgets, expenses, FakeIncomes(), FakeRecurring(), FakeCategories(), BuildBudgetListStateUseCase(),
            FakeScreenLock(), FakeSmsScanner(), fakeEnrichment(FakePreferences())
        )
        picture(
            "settings",
            plural(R.plurals.account_count, 1, 1),
            text(R.string.budget_left_this_month, "₹19,170"),
            text(R.string.none_yet)
        ) {
            SettingsScreen(SettingsLinks({}, {}, {}, {}, {}, {}), viewModel)
        }
    }

    private fun categoryViewModel(): CategoryViewModel {
        categories.table.add(Category(200, "Pets", "pets", CATEGORY_COLORS[4], isCustom = true, sortOrder = 20))
        budgets.table.add(Budget(3, 200, 200_000, TODAY.monthValue, TODAY.year))
        categories.table.add(Category(201, "Commute", "car", CATEGORY_COLORS[1], isCustom = true, sortOrder = 21))
        return CategoryViewModel(SavedStateHandle(), categories, expenses, incomes, FakeRecurring(), budgets)
    }

    @Test
    fun categories() {
        val viewModel = categoryViewModel()
        picture("categories", "Pets", "Commute", "Food") { CategoryListScreen({}, viewModel) }
    }

    @Test
    fun categoriesInTheDark() {
        val viewModel = categoryViewModel()
        picture("categories_dark", "Pets", "Commute", "Food", theme = AppTheme.DARK) {
            CategoryListScreen({}, viewModel)
        }
    }

    @Test
    fun categoryEditor() {
        val viewModel = categoryViewModel()
        show { CategoryListScreen({}, viewModel) }
        tap("Pets")
        popupPicture("category_editor")
    }

    @Test
    fun categoryDelete() {
        val viewModel = categoryViewModel()
        show { CategoryListScreen({}, viewModel) }
        tap("Pets")
        tap(text(R.string.cd_delete_category))
        popupPicture("category_delete")
    }

    /** A sheet or dialog is a window of its own, so the whole screen is taken. */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun popupPicture(name: String) {
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/${name}_$size.png")
    }
}

/** A 5-inch phone. */
@Config(qualifiers = "w360dp-h640dp-hdpi")
class SmallPhoneScreenshotTest : ScreenshotTest("phone")

/** The same phone with the largest text. */
@Config(qualifiers = "w360dp-h640dp-hdpi", fontScale = 2f)
class LargeTextScreenshotTest : ScreenshotTest("large_text")

/** An unfolded phone held upright. */
@Config(qualifiers = "sw700dp-w700dp-h841dp-mdpi")
class UnfoldedScreenshotTest : ScreenshotTest("unfolded")

/** A tablet on its side. */
@Config(qualifiers = "sw800dp-w1280dp-h800dp-mdpi")
class TabletScreenshotTest : ScreenshotTest("tablet")
