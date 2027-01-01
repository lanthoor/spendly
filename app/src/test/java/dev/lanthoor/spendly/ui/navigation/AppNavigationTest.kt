package dev.lanthoor.spendly.ui.navigation

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.MainActivity
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.SpendlyApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The whole app, moved around the way a person moves around it. */
@RunWith(AndroidJUnit4::class)
@Config(application = SpendlyApplication::class)
class AppNavigationTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun text(id: Int) = app.getString(id)

    private fun reads(words: String) = hasText(words) or hasContentDescription(words)

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil("Shows ${matcher.description}", 60_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun sees(id: Int) = waitFor(reads(text(id)))

    private fun waitUntilGone(words: String) = compose.waitUntil("No longer shows $words", 60_000) {
        compose.onAllNodes(reads(words)).fetchSemanticsNodes().isEmpty()
    }

    private fun tap(words: String) {
        val matcher = reads(words) and hasClickAction()
        waitFor(matcher)
        // The action itself, so that a row below the fold needs no scrolling first
        compose.onAllNodes(matcher).onLast().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun tap(id: Int) = tap(text(id))

    private fun ActivityScenario<MainActivity>.back() {
        onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun everyScreenOpensAndBackReturns() {
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            tap(R.string.nav_settings)
            listOf(
                R.string.title_accounts, R.string.title_budgets, R.string.settings_recurring_transactions,
                R.string.screen_data_management_title, R.string.settings_about_spendly
            ).forEach { row ->
                tap(row)
                activity.back()
                sees(R.string.title_settings)
            }

            // Turning the phone keeps the screen
            tap(R.string.settings_about_spendly)
            activity.recreate()
            sees(R.string.title_about)
            activity.back()

            tap(R.string.nav_analytics)
            tap(R.string.nav_transactions)
            activity.back()
            sees(R.string.nav_dashboard)
        }
    }

    @Test
    fun anExpenseIsAddedAndOpenedAgain() {
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            tap("Set a budget")
            sees(R.string.title_budgets)
            activity.back()

            tap(R.string.cd_add_transaction)
            tap("7")
            tap("Save ₹7")
            // The editor also shows "Others", and can still be on screen while it closes
            waitUntilGone("Save ₹7")

            // The saved row, on both screens that list it
            tap("Others")
            sees(R.string.screen_edit_expense_title)
            activity.back()

            tap(R.string.nav_transactions)
            tap("Others")
            sees(R.string.screen_edit_expense_title)
        }
    }

    @Test
    fun aBudgetAlertOpensBudgets() {
        val intent = Intent(app, MainActivity::class.java).putExtra("navigate_to", "budgets")

        ActivityScenario.launch<MainActivity>(intent).use { activity ->
            sees(R.string.title_budgets)
            activity.back()
            sees(R.string.nav_dashboard)
        }
    }
}
