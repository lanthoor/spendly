package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import dev.lanthoor.spendly.R
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsDisplayed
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
    private fun showNarrow(
        textScale: Float = LARGEST_TEXT,
        content: @androidx.compose.runtime.Composable () -> Unit
    ) = show {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, textScale)) {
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

    /** Every line but the last ends between words, and none is cut short. */
    private fun assertNameWhole(name: String) {
        val layout = layoutOf(name)
        assertTrue("$name is cut off", !layout.isLineEllipsized(layout.lineCount - 1) && !layout.hasVisualOverflow)
        repeat(layout.lineCount - 1) { line ->
            val end = layout.getLineEnd(line)
            assertTrue("$name is broken in the middle", name[end - 1] == ' ' || name[end] == ' ')
        }
    }

    private fun assertCategoryNameWhole(name: String, textScale: Float, amount: Long) {
        val category = Category(id = 1, name = name, icon = "build", color = 0, isCustom = true, sortOrder = 1)
        showNarrow(textScale) {
            CategoryChangeRow(CategoryChange(category, amount, 0), largestAmount = amount, sameText = "same")
        }
        assertNameWhole(name)
        assertWhole(formatRupees(amount))
    }

    @Test
    fun aLongCategoryName_staysWholeWithLargerText() = assertCategoryNameWhole("Groceries and household", 1.3f, 508_800)

    @Test
    fun aLongCategoryName_staysWholeBesideCrores() =
        assertCategoryNameWhole("Home services and repairs", LARGEST_TEXT, CRORES)

    private fun showBar(textScale: Float, width: Int) = show {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, textScale)) {
            Column(Modifier.width(width.dp)) { FloatingNavigationBar(MainDestination.TRANSACTIONS, {}, {}) }
        }
    }

    @Test
    fun theBarLabel_isLeftOutWhereItCannotFit_andTheTabIsStillNamed() {
        showBar(LARGEST_TEXT, width = 320)

        compose.onNode(hasText(text(R.string.nav_transactions)), useUnmergedTree = true).assertIsNotDisplayed()
        compose.onNodeWithContentDescription(text(R.string.nav_transactions)).assertIsDisplayed()
    }

    @Test
    fun theBarLabel_isShownWholeWhereItFits() {
        showBar(1f, width = 380)

        compose.onNode(hasText(text(R.string.nav_transactions)), useUnmergedTree = true).assertIsDisplayed()
        assertWhole(text(R.string.nav_transactions))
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
