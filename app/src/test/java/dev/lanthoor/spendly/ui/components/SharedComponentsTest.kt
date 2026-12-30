package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.core.model.finance.RecurringFrequency
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatDayMonth
import dev.lanthoor.spendly.core.ui.format.formatLongDay
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.testing.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

private const val SHORT_TOAST = 4_000L
private const val TOAST_WITH_BUTTON = 8_000L
private const val FADING = 1_000L

class SharedComponentsTest : ScreenTest() {
    private val isSpoken = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)

    /** With the clock stopped, a change is only noticed once the phone's own queue has run. */
    private fun noticeChange() = compose.waitForIdle()

    @Test
    fun theNavigationBar_marksTheCurrentScreenAndLeadsToTheOthers() {
        var current by mutableStateOf(MainDestination.DASHBOARD)
        var added = 0
        show { FloatingNavigationBar(current, { current = it }, { added++ }) }

        MainDestination.entries.forEach { destination ->
            tap(text(destination.label))
            assertEquals(destination, current)
            button(text(destination.label)).assertIsSelected()
        }
        button(text(R.string.nav_dashboard)).assertIsNotSelected()
        tap(text(R.string.cd_add_transaction))
        assertEquals(1, added)
    }

    @Test
    fun aSlowLoad_isSpoken_andAQuickOneIsNot() {
        compose.mainClock.autoAdvance = false
        show { LoadingIndicator(message = "Loading your dashboard") }
        compose.mainClock.advanceTimeByFrame()
        compose.onNode(isSpoken).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(SPOKEN_AFTER_MILLIS + FADING)
        compose.onNode(isSpoken).assert(hasContentDescription("Loading your dashboard"))
    }

    @Test
    fun aFailureToLoad_isSpoken_andSpokenAgainAfterTryingAgain() {
        var tries = 0
        show { LoadFailedState("Couldn't load", { tries++ }) }
        compose.onNode(isSpoken).assert(hasText("Couldn't load"))
        val first = compose.onNode(isSpoken).fetchSemanticsNode().id

        compose.mainClock.autoAdvance = false
        tap(text(R.string.button_try_again))
        compose.mainClock.advanceTimeBy(SPOKEN_AFTER_MILLIS + FADING)
        assertEquals(1, tries)
        // A screen reader speaks a live region that is new
        assertNotEquals(first, compose.onNode(isSpoken).fetchSemanticsNode().id)
    }

    @Test
    fun whatTryingAgainBringsBack_isSpokenOnce() {
        var failed by mutableStateOf(false)
        var loaded by mutableStateOf(true)
        show { SpokenRecovery(hasFailed = failed, hasLoaded = loaded) }
        compose.onNode(isSpoken).assertDoesNotExist()

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            failed = true
            loaded = false
        }
        noticeChange()
        compose.mainClock.advanceTimeBy(FADING)
        compose.runOnUiThread {
            failed = false
            loaded = true
        }
        noticeChange()
        compose.mainClock.advanceTimeBy(FADING)
        compose.onNode(isSpoken).assert(hasContentDescription(text(R.string.msg_loaded)))

        compose.mainClock.advanceTimeBy(SHORT_TOAST)
        compose.onNode(isSpoken).assertDoesNotExist()
    }

    @Test
    fun aToast_goesAwayByItself() {
        show { }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { toaster.success("Saved") }
        noticeChange()
        compose.mainClock.advanceTimeBy(FADING)
        compose.onNodeWithText("Saved").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(SHORT_TOAST)
        compose.onNodeWithText("Saved").assertDoesNotExist()
    }

    @Test
    fun aToastWithAButton_staysLongerAndClosesWhenUsed() {
        var retries = 0
        show { }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { toaster.failure("Not saved", "Try again") { retries++ } }
        noticeChange()
        compose.mainClock.advanceTimeBy(SHORT_TOAST + FADING)
        compose.onNodeWithText("Not saved").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(TOAST_WITH_BUTTON - SHORT_TOAST)
        compose.onNodeWithText("Not saved").assertDoesNotExist()

        compose.mainClock.autoAdvance = true
        compose.runOnIdle { toaster.failure("Not saved", "Try again") { retries++ } }
        tap("Try again")
        doesNotSee("Not saved")
        assertEquals(1, retries)
    }

    @Test
    fun aToast_isShownInTheOpenSheet() {
        var isOpen by mutableStateOf(true)
        show {
            if (isOpen) SpendlySheet("Sheet", onDismiss = { isOpen = false }) { Text("Inside") }
        }
        sees("Inside")
        compose.runOnIdle { toaster.info("Heads up") }
        sees("Heads up")
        assertEquals(1, toaster.sheetHosts)
        isOpen = false
        doesNotSee("Inside")
        assertEquals(0, toaster.sheetHosts)
    }

    @Test
    fun aRangeOfDays_isPickedInTheSheet() {
        var applied: Pair<LocalDate, LocalDate>? = null
        show { DateRangeSheet(null, null, { from, to -> applied = from to to }, {}, {}) }
        button(text(R.string.button_apply)).assertIsNotEnabled()

        val first = LocalDate.now().withDayOfMonth(5)
        val last = first.plusDays(3)
        tap(formatLongDay(first))
        tap(formatLongDay(last))
        sees(formatDate(first), formatDate(last))
        val spoken = listOf(
            text(R.string.cd_day_start, formatLongDay(first)),
            formatLongDay(first.plusDays(1)),
            text(R.string.cd_day_end, formatLongDay(last))
        )
        spoken.forEach { button(it).assertIsSelected() }
        button(formatLongDay(last.plusDays(1))).assertIsNotSelected()
        assertNull(applied)
        tap(text(R.string.button_apply))
        assertEquals(first to last, applied)
    }

    @Test
    fun theAmountField_takesAmountsOnly() {
        var value by mutableStateOf("12")
        show { AmountField("Amount", value, { value = it }) }
        type("Amount", "12a")
        assertEquals("12", value)
        type("Amount", "1234567.5")
        assertEquals("1234567.5", value)
        seesPart("12,34,567.5")
        // What was copied from an amount can be pasted back
        type("Amount", "₹3,00,456")
        assertEquals("300456", value)
        // A number too long for the usual size still fits on the card
        type("Amount", "123456789012")
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun textFields_speakTheirNameAlongWithWhatWasTyped() {
        show {
            Column {
                AmountField("Amount", "1250", {})
                InputField("Name", "Savings", {}, placeholder = "Type here")
            }
        }
        assertFieldSpeaks("Amount", "₹1,250")
        assertFieldSpeaks("Name", "Savings")
    }

    @Test
    fun fieldsWithAMistake_sayWhatIsWrong() {
        var error by mutableStateOf<String?>("Choose one")
        show {
            Column {
                PickerField("Picker", "None", {}, errorText = error, isPlaceholder = true)
                InputField("Name", "", {}, placeholder = "Type here", errorText = error, singleLine = false)
            }
        }
        sees("Choose one", "Type here")
        val hasError = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)
        button("Picker").assert(hasError)
        compose.onNode(hasSetTextAction() and hasText("Name")).assert(hasError)
        error = null
        doesNotSee("Choose one")
        button("Picker").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
    }

    @Test
    fun aBusyButton_cannotBePressedAgain() {
        show { PrimaryButton("Save", {}, isBusy = true) }
        sees("Save")
        compose.onNode(hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun aTransactionThatCannotBeOpened_isNoButton() {
        show { TransactionRow("Lunch", "Today", 500, isIncome = false, category = null) }
        sees("Lunch", "₹5")
        compose.onNode(hasContentDescription(text(R.string.cd_from_sms))).assertDoesNotExist()
        compose.onNodeWithText("Lunch").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
    }

    @Test
    fun aBudgetRow_showsWhatIsLeftOrOver() {
        val food = Category.PREDEFINED.first()
        show {
            Column {
                listOf(20f to 8_000L, 80f to 2_000L, 95f to 500L, 120f to -2_000L).forEach { (used, left) ->
                    BudgetMeterRow("Used $used", food, left, used)
                }
            }
        }
        sees(text(R.string.budget_left, "₹80"), text(R.string.budget_left, "₹20"), text(R.string.budget_left, "₹5"))
        sees(text(R.string.budget_over, "₹20"))
    }

    @Test
    fun days_areNamedByHowNearTheyAre() {
        val today = LocalDate.of(2026, 12, 23)
        val older = LocalDate.of(2026, 12, 20)
        show {
            Column {
                listOf(today, today.minusDays(1), older).forEach {
                    Text("long " + dayHeading(it, today))
                    Text("short " + shortDay(it, today))
                }
            }
        }
        listOf("long", "short").forEach {
            sees("$it ${text(R.string.label_today)}", "$it ${text(R.string.label_yesterday)}")
        }
        sees("long ${formatLongDay(older, today)}", "short ${formatDayMonth(older)}")
    }

    @Test
    fun everyChoice_hasANameOfItsOwn() {
        lateinit var names: List<List<String>>
        show {
            names = listOf(
                AccountType.entries.map { it.label() },
                AccountType.entries.map { it.groupLabel() },
                RecurringFrequency.entries.map { it.label() },
                AppTheme.entries.map { it.label() },
                AppColorScheme.entries.map { it.label() },
                LockTimeout.entries.map { it.label() }
            )
        }
        compose.waitForIdle()
        names.forEach { assertEquals(it.size, it.filter(String::isNotBlank).distinct().size) }
        assertEquals(text(R.string.account_type_investment), names[0].last())
        assertEquals(text(R.string.account_group_investment), names[1].last())
        assertEquals(text(R.string.frequency_daily), names[2].first())
        assertEquals(text(R.string.lock_fifteen_minutes), names[5].last())
    }
}
