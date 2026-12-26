package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.usecase.spending.CategoryChange
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.ui.screens.dashboard.race.RaceScene
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CRORES = 98_765_432_175L
private const val MORE_CRORES = 123_456_789_050L
private const val LARGEST_TEXT = 2f

/** Amounts in crores with paise, on a narrow screen with the largest text. */
class LargeAmountsTest : ScreenTest() {
    private fun showNarrow(content: @androidx.compose.runtime.Composable () -> Unit) = show {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, LARGEST_TEXT)) {
            Column(Modifier.width(300.dp)) { content() }
        }
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(text), useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        return layouts.first()
    }

    private fun assertWhole(text: String) {
        val layout = layoutOf(text)
        assertTrue("$text is cut off", layout.getLineRight(0) <= layout.size.width + 1f)
    }

    @Test
    fun aTransactionRow_showsTheWholeAmount() {
        showNarrow {
            TransactionRow("Car wash", "Today, Cash", CRORES, isIncome = false, category = null)
        }
        assertWhole(formatRupees(CRORES))
        compose.onNode(hasText("Car wash"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun aCategoryRow_showsBothAmountsWhole() {
        val category = Category(id = 1, name = "Services", icon = "build", color = 0, isCustom = false, sortOrder = 1)
        showNarrow {
            CategoryChangeRow(CategoryChange(category, CRORES, CRORES), largestAmount = CRORES, sameText = "same")
        }
        assertWhole(formatRupees(CRORES))
    }

    @Test
    fun theRaceAmounts_stackInsteadOfBeingCut() {
        showNarrow { RaceScene(income = MORE_CRORES, expenses = CRORES, isActive = false) }

        assertWhole(formatRupees(MORE_CRORES))
        assertWhole(formatRupees(CRORES))
        val income = compose.onNode(hasText(formatRupees(MORE_CRORES)), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val expenses = compose.onNode(hasText(formatRupees(CRORES)), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(expenses.top >= income.bottom)
    }
}
