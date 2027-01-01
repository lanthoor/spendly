package dev.lanthoor.spendly.ui.screens.transactions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.AiEnrichmentStatus
import dev.lanthoor.spendly.core.model.finance.CounterpartyIdentifierType
import dev.lanthoor.spendly.core.model.finance.CounterpartyRole
import dev.lanthoor.spendly.core.model.finance.CounterpartyType
import dev.lanthoor.spendly.core.model.finance.PaymentRail
import dev.lanthoor.spendly.core.model.finance.TransactionType as MoneyDirection
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.isRateLimited
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatLongDay
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.TransactionAiEnrichment
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeAi
import dev.lanthoor.spendly.testing.FakeAiDetails
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import dev.lanthoor.spendly.testing.today
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.screens.transactions.components.SmsReviewRow
import dev.lanthoor.spendly.ui.screens.transactions.components.rememberTapGuard
import java.time.LocalDate
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DAY = 86_400_000L
private const val A_MOMENT = 1_000L

class TransactionListScreenTest : ScreenTest() {
    private val dinner = expense(1, 420).copy(description = "Dinner")
    private val metro = expense(2, 60, categoryId = 2, date = today - DAY).copy(description = "Metro")
    private val salary = income(3, 50_000, date = today - 40 * DAY).copy(description = "Salary")
    private val ai = FakeAi()
    private val preferences = FakePreferences()
    private val details = FakeAiDetails()
    private val opened = mutableListOf<Long>()
    private var added = 0

    private fun viewModel(expenses: ExpenseRepository, incomes: FakeIncomes): TransactionListViewModel {
        return TransactionListViewModel(
            SavedStateHandle(),
            expenses, incomes, FakeCategories(), FakeAccounts(), preferences, details,
            EnrichSmsTransactionsUseCase(
                FakeCategories(), expenses, incomes, preferences, details, ai, AiEnrichmentEngine()
            )
        )
    }

    private fun open(expenses: ExpenseRepository, incomes: FakeIncomes = FakeIncomes()): TransactionListViewModel {
        val viewModel = viewModel(expenses, incomes)
        show {
            TransactionListScreen(
                onAddTransaction = { added++ },
                onOpenTransaction = { opened += it.id },
                viewModel = viewModel
            )
        }
        return viewModel
    }

    private fun openUsual() = open(FakeExpenses(dinner, metro), FakeIncomes(salary))

    @Test
    fun aShortWindow_putsTheSearchFieldBesideTheTitle_andKeepsTheFilters() {
        val viewModel = viewModel(FakeExpenses(dinner, metro), FakeIncomes(salary))
        show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(640.dp, 360.dp))) {
                TransactionListScreen(onAddTransaction = {}, onOpenTransaction = {}, viewModel = viewModel)
            }
        }

        // The list loads off the main thread, so wait for it before measuring
        sees("Dinner")
        val title = compose.onNodeWithText(text(R.string.nav_transactions)).getUnclippedBoundsInRoot()
        val search = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        assertTrue(search.left >= title.right && search.top < title.bottom && title.top < search.bottom)
        sees(text(R.string.label_received), "Dinner")
        tap(text(R.string.label_received))
        sees("Salary")
        doesNotSee("Dinner")
    }

    @Test
    fun aHalfMadeFilter_isStillThereAfterTheScreenIsRebuilt() {
        val restoration = StateRestorationTester(compose)
        val viewModel = viewModel(FakeExpenses(dinner, metro), FakeIncomes(salary))
        show(setContent = restoration::setContent) {
            TransactionListScreen(onAddTransaction = {}, onOpenTransaction = {}, viewModel = viewModel)
        }
        sees("Dinner")
        tap(text(R.string.label_filter))
        tap(text(R.string.label_any_date))
        val day = formatLongDay(LocalDate.now())
        tap(day)

        restoration.emulateSavedInstanceStateRestore()

        // The day sheet is still in front, with the day that was picked
        sees(text(R.string.cd_day_start, day))
        tap(text(R.string.button_apply))
        sees(text(R.string.date_span, formatDate(LocalDate.now()), formatDate(LocalDate.now())))
        restoration.emulateSavedInstanceStateRestore()
        sees(text(R.string.date_span, formatDate(LocalDate.now()), formatDate(LocalDate.now())))
    }

    @Test
    fun search_findsTheCategoryAndTheAccount() {
        openUsual()
        sees("Dinner", "Metro")
        val account = Account.PREDEFINED.first().name
        val search = compose.onNode(hasSetTextAction())
        search.performTextInput("food")
        sees("Dinner")
        doesNotSee("Metro")
        search.performTextReplacement(account)
        sees("Dinner", "Metro")
    }

    @Test
    fun transactionsAreGroupedByDay_andOpenWhenTapped() {
        openUsual()

        sees(text(R.string.label_today), text(R.string.day_spent, "₹420"), text(R.string.label_yesterday), "₹60")
        sees(text(R.string.two_details, "Food", "My Account"))
        scrollTo("Salary")
        sees(formatLongDay(LocalDate.now().minusDays(40)), text(R.string.day_received, "₹50,000"))
        sees(text(R.string.amount_received, "₹50,000"))
        tap("Salary")
        tap("Dinner")
        assertEquals(listOf(3L, 1L), opened)
    }

    @Test
    fun aRowNamedByAi_stillSaysItsCategory() {
        details.rows.value = listOf(
            TransactionAiEnrichment(
                transactionType = MoneyDirection.EXPENSE, transactionId = 1, status = AiEnrichmentStatus.ENRICHED,
                displayDescription = "Corner shop", counterpartyName = null,
                counterpartyRole = CounterpartyRole.entries.first(), counterpartyType = CounterpartyType.entries.first(),
                identifierType = CounterpartyIdentifierType.entries.first(), identifierValue = null,
                paymentRail = PaymentRail.entries.first(), confidence = null, reason = null, modelName = null,
                promptVersion = 1, enrichedAt = null, createdAt = 1, modifiedAt = 1
            )
        )
        open(FakeExpenses(expense(1, 420).copy(description = "Food")))

        sees("Corner shop")
        sees(text(R.string.two_details, "Food", "My Account"))
    }

    @Test
    fun aRowTitledByItsCategory_doesNotSayItTwice() {
        open(FakeExpenses(expense(1, 420).copy(description = "Food")))

        sees("Food", "My Account")
        doesNotSee(text(R.string.two_details, "Food", "My Account"))
    }

    @Test
    fun withoutTransactions_oneCanBeAdded() {
        open(FakeExpenses())

        sees(text(R.string.empty_no_transactions_title))
        tap(text(R.string.button_add_a_transaction))
        assertEquals(1, added)
    }

    @Test
    fun aFailureToLoad_canBeTriedAgain() {
        val expenses = FakeExpenses(dinner)
        expenses.table.isBroken = true
        open(expenses)

        sees(text(R.string.error_loading_transactions), text(R.string.msg_still_saved))
        expenses.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees("Dinner")
    }

    @Test
    fun whileLoading_itSaysSo() {
        open(object : ExpenseRepository by FakeExpenses() {
            override fun getAllExpenses(): Flow<List<Expense>> = flow { awaitCancellation() }
        })

        sees(text(R.string.msg_loading_transactions))
    }

    @Test
    fun searching_showsMatchesOnly_andCanBeCleared() {
        openUsual()
        type(text(R.string.cd_search_transactions), "metro")
        assertFieldSpeaks(text(R.string.cd_search_transactions), "metro")
        doesNotSee("Dinner")
        sees("Metro")
        sees(plural(R.plurals.transactions_found, 1, 1))
        compose.onNodeWithContentDescription(plural(R.plurals.transactions_found, 1, 1)).assertIsDisplayed()

        tap(text(R.string.cd_clear_search))
        sees("Dinner")

        type(text(R.string.cd_search_transactions), "nothing like this")
        sees(text(R.string.empty_no_matching_transactions_title), text(R.string.empty_no_matching_search_desc))
        tap(text(R.string.cd_clear_search))
        sees("Dinner")
    }

    @Test
    fun noMatches_saysWhatToChange() {
        openUsual()
        tap(text(R.string.label_received))
        type(text(R.string.cd_search_transactions), "nothing like this")
        sees(text(R.string.empty_no_matching_search_and_filters_desc))
        tap(text(R.string.button_clear_filters))
        sees("Dinner", "Salary")
    }

    @Test
    fun theChips_filterByTypeAndCategory() {
        openUsual()
        tap(text(R.string.label_received))
        doesNotSee("Dinner")
        button(text(R.string.label_received)).assertIsSelected()
        sees("Salary")

        tap(text(R.string.label_all))
        tap(text(R.string.label_category))
        tap("Travel")
        tap(text(R.string.button_apply))
        doesNotSee("Dinner")
        sees("Metro")

        tap(text(R.string.label_categories_count, 1))
        tap(text(R.string.button_clear))
        sees("Dinner")
    }

    @Test
    fun theTypeChips_areOneChoiceOutOfThree() {
        openUsual()
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        listOf(R.string.label_all, R.string.label_spent, R.string.label_received).forEach {
            button(text(it)).assert(radio)
        }
        val group = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)
        compose.onAllNodes(radio and hasAnyAncestor(group)).assertCountEquals(3)
    }

    @Test
    fun theCategoryChip_isAButtonThatSaysWhatIsChosen() {
        openUsual()
        val asButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        fun says(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)
        button(text(R.string.label_category)).assert(asButton and says(text(R.string.state_all_categories)))
        tap(text(R.string.label_category))
        tap("Travel")
        tap(text(R.string.button_apply))
        button(text(R.string.label_categories_count, 1)).assert(asButton and says("Travel"))
    }

    @Test
    fun theDateRange_saysWhichDaysStartAndEndIt() {
        openUsual()
        tap(text(R.string.label_filter))
        tap(text(R.string.label_any_date))
        val today = formatLongDay(LocalDate.now())
        tap(today)
        sees(text(R.string.cd_day_start, today))
        tap(text(R.string.cd_day_start, today))
        sees(text(R.string.cd_day_start_and_end, today))
    }

    @Test
    fun theFilterSheet_countsMatchesBeforeItIsApplied() {
        openUsual()
        tap(text(R.string.label_filter))
        sees(text(R.string.label_any_date), plural(R.plurals.show_transactions, 3, 3))

        tap("Food")
        sees(plural(R.plurals.show_transactions, 1, 1))
        tap("Food")
        tap(text(R.string.label_any_date))
        tap(formatLongDay(LocalDate.now()))
        tap(text(R.string.button_apply))
        tap(plural(R.plurals.show_transactions, 1, 1))
        doesNotSee("Metro")
        sees("Dinner")

        tap(text(R.string.cd_filter_on))
        tap(text(R.string.button_clear_all))
        sees("Metro", text(R.string.label_filter))
    }

    @Test
    fun datesPickedByMistake_canBeClearedInTheSheet() {
        openUsual()
        tap(text(R.string.label_filter))
        tap(text(R.string.label_any_date))
        tap(formatLongDay(LocalDate.now()))
        tap(text(R.string.button_apply))
        doesNotSee(text(R.string.label_any_date))
        seesPart(text(R.string.label_dates))
        val today = formatDate(LocalDate.now())
        tap(text(R.string.date_span, today, today))
        tap(text(R.string.button_clear))
        sees(text(R.string.label_any_date))
    }

    private fun smsOnTwoDays() = FakeExpenses(
        smsExpense(4, date = today + 1).copy(description = "Swiggy"),
        smsExpense(5).copy(description = "Zomato")
    )

    private fun choiceOf(button: Int, title: String) =
        hasContentDescription(text(R.string.cd_sms_row, title, "₹10")) and hasText(text(button))

    private fun toCheck(count: Int) = plural(R.plurals.sms_to_check, count, count)

    private fun skipped(count: Int) = plural(R.plurals.sms_skipped, count, count)

    private fun next(title: String, left: Int) = text(R.string.sms_next_to_check, title, "₹10", toCheck(left))

    // A tap right after the list changed does not count, so a test waits as a person does
    private fun choose(words: String) {
        compose.mainClock.advanceTimeBy(A_MOMENT)
        tap(words)
    }

    private fun choose(button: Int, title: String) {
        compose.mainClock.advanceTimeBy(A_MOMENT)
        scrollTo(text(button))
        compose.onNode(choiceOf(button, title)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun smsTransactions_areListed_andTheNextIsSaidAfterEachChoice() {
        val expenses = smsOnTwoDays()
        open(expenses)
        sees(text(R.string.title_new_from_sms), toCheck(2))
        compose.onNode(choiceOf(R.string.button_looks_right, "Swiggy")).assertExists()
        compose.onNode(choiceOf(R.string.button_looks_right, "Zomato")).assertExists()
        choose(R.string.button_change, "Zomato")
        assertEquals(listOf(5L), opened)

        choose(R.string.button_looks_right, "Swiggy")
        sees(next("Zomato", 1), toCheck(1))
        choose(R.string.button_looks_right, "Zomato")
        sees(text(R.string.msg_all_sms_checked))
        assertTrue(expenses.table.all.all { it.smsReviewed })

        tap(text(R.string.button_undo))
        sees(toCheck(1), next("Zomato", 1))
        compose.onNode(choiceOf(R.string.button_looks_right, "Zomato")).assertExists()
        assertFalse(expenses.table.all.first { it.id == 5L }.smsReviewed)
    }

    @Test
    fun allSmsTransactions_canBeCheckedAtOnce() {
        val expenses = smsOnTwoDays()
        open(expenses)
        choose(text(R.string.button_all_look_right))

        sees(text(R.string.msg_all_sms_checked))
        assertTrue(expenses.table.all.all { it.smsReviewed })
        tap(text(R.string.button_undo))
        sees(toCheck(2))
    }

    @Test
    fun aSkippedSmsTransaction_staysUncheckedAndCanBeBroughtBack() {
        val expenses = smsOnTwoDays()
        open(expenses)

        choose(R.string.button_skip, "Zomato")
        sees(next("Swiggy", 1))
        choose(R.string.button_skip, "Swiggy")
        sees(skipped(2))
        assertFalse(expenses.table.all.any { it.smsReviewed })

        tap(text(R.string.button_review_skipped))
        sees(toCheck(2), next("Swiggy", 2))
        choose(R.string.button_skip, "Swiggy")
        sees(next("Zomato", 1))
        choose(text(R.string.button_looks_right))
        sees(skipped(1))
    }

    @Test
    fun checkingAllAfterASkip_saysWhatIsStillSkipped() {
        val expenses = FakeExpenses(smsExpense(4), smsExpense(5), smsExpense(6))
        open(expenses)
        choose(R.string.button_skip, "Expense 4")
        sees(toCheck(2))

        choose(text(R.string.button_all_look_right))

        sees(skipped(1))
        assertEquals(2, expenses.table.all.count { it.smsReviewed })
    }

    @Test
    fun aSecondQuickTap_doesNotReachTheRowThatMovesUp() {
        var rows by mutableStateOf(listOf(1, 2))
        var counted = 0
        show {
            val mayTap = rememberTapGuard(rows)
            PrimaryButton("Row ${rows.first()}", { if (mayTap()) counted++ })
        }
        tap("Row 1")

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { rows = listOf(2) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        tap("Row 2")
        assertEquals(1, counted)

        compose.mainClock.advanceTimeBy(A_MOMENT)
        compose.mainClock.autoAdvance = true
        tap("Row 2")
        assertEquals(2, counted)
    }

    @Test
    fun anSmsIncome_isShownAsReceived() {
        show {
            SmsReviewRow(
                title = "Refund", amount = 799_00, isIncome = true, details = "Refund, My Account",
                onConfirm = {}, onChange = {}, onSkip = {}
            )
        }
        sees(text(R.string.amount_received, "₹799"), "Refund, My Account")
    }

    @Test
    fun theAiButton_saysWhyItCannotHelp() {
        val reasons = mapOf(
            AiModelAvailability.DOWNLOADABLE to R.string.msg_ai_enrichment_model_downloadable,
            AiModelAvailability.DOWNLOADING to R.string.msg_ai_enrichment_model_downloading
        )
        val viewModel = openUsual()
        sees("Dinner")

        reasons.forEach { (availability, reason) ->
            preferences.ai.value = preferences.ai.value.copy(availability = availability)
            compose.waitUntil { viewModel.aiSettings.value.availability == availability }
            tap(text(R.string.cd_ai_enrich_transactions))
            sees(text(reason))
        }
        preferences.ai.value =
            preferences.ai.value.copy(availability = AiModelAvailability.AVAILABLE, lastErrorCode = "QUOTA_EXCEEDED")
        compose.waitUntil { viewModel.aiSettings.value.isRateLimited() }
        tap(text(R.string.cd_ai_enrich_transactions))
        sees(text(R.string.msg_ai_enrichment_rate_limited))
    }

    @Test
    fun aPhoneWithoutAi_hasNoAiButton() {
        val viewModel = openUsual()
        sees("Dinner")
        doesNotSee(text(R.string.cd_ai_enrich_transactions))

        preferences.ai.value = preferences.ai.value.copy(availability = AiModelAvailability.AVAILABLE)
        compose.waitUntil { viewModel.aiSettings.value.availability == AiModelAvailability.AVAILABLE }
        sees(text(R.string.cd_ai_enrich_transactions))

        preferences.ai.value = preferences.ai.value.copy(availability = AiModelAvailability.UNAVAILABLE)
        compose.waitUntil { viewModel.aiSettings.value.availability == AiModelAvailability.UNAVAILABLE }
        doesNotSee(text(R.string.cd_ai_enrich_transactions))
    }

    @Test
    fun aiDetailsTurnedOff_takeTheAiButtonAway() {
        ai.availability = AiModelAvailability.AVAILABLE
        val viewModel = openUsual()
        sees(text(R.string.cd_ai_enrich_transactions))

        preferences.ai.value = preferences.ai.value.copy(enabled = false)
        compose.waitUntil { !viewModel.aiSettings.value.enabled }
        doesNotSee(text(R.string.cd_ai_enrich_transactions))
    }

    @Test
    fun askingForAiDetails_tellsHowItWent() {
        ai.availability = AiModelAvailability.AVAILABLE
        val viewModel = openUsual()
        sees("Dinner")
        compose.waitUntil { viewModel.aiSettings.value.availability == AiModelAvailability.AVAILABLE }

        tap(text(R.string.cd_ai_enrich_transactions))

        sees(text(R.string.msg_ai_enrichment_no_eligible_rows))
    }
}
