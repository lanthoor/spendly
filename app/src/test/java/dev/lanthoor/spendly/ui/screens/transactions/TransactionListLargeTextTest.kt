package dev.lanthoor.spendly.ui.screens.transactions

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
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
import dev.lanthoor.spendly.testing.today
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CRORES_IN_RUPEES = 12_34_56_789L
private const val DAY = 86_400_000L

/** The narrowest phone the app is made for, with the largest text. */
class TransactionListLargeTextTest : ScreenTest() {
    private fun open(width: Int) {
        val expenses = FakeExpenses(expense(1, CRORES_IN_RUPEES, date = today - DAY))
        val incomes = FakeIncomes()
        val preferences = FakePreferences()
        val details = FakeAiDetails()
        val viewModel = TransactionListViewModel(
            SavedStateHandle(),
            expenses, incomes, FakeCategories(), FakeAccounts(), preferences, details,
            EnrichSmsTransactionsUseCase(
                FakeCategories(), expenses, incomes, preferences, details, FakeAi(), AiEnrichmentEngine()
            )
        )
        show {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 640.dp)) then
                    DeviceConfigurationOverride.FontScale(2f)
            ) {
                TransactionListScreen(onAddTransaction = {}, onOpenTransaction = {}, viewModel = viewModel)
            }
        }
        sees(text(R.string.label_yesterday))
    }

    private fun assertWordsWhole(words: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(words), useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val layout = layouts.first()
        repeat(layout.lineCount - 1) { line ->
            val end = layout.getLineEnd(line)
            assertTrue(
                "$words is broken in the middle",
                words[end - 1].isWhitespace() || words[end].isWhitespace()
            )
        }
        repeat(layout.lineCount) { line ->
            assertTrue("$words is cut off", layout.getLineRight(line) <= layout.size.width + 1f)
        }
    }

    private fun assertNothingBroken() {
        assertWordsWhole(text(R.string.nav_transactions))
        assertWordsWhole(text(R.string.label_yesterday))
        assertWordsWhole(text(R.string.day_spent, formatRupees(CRORES_IN_RUPEES * 100)))
    }

    @Test
    fun theTitleAndDayHeader_keepTheirWordsWhole() {
        open(360)
        assertNothingBroken()
    }

    @Test
    fun atTheLargestDisplaySizeToo() {
        open(320)
        assertNothingBroken()
    }
}
