package dev.lanthoor.spendly.ui.components

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import dev.lanthoor.spendly.core.ui.format.formatLongDay
import dev.lanthoor.spendly.testing.ScreenTest
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Things that were too small or cut off on a 5-inch phone. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class NarrowPhoneTest : ScreenTest() {

    @Test
    fun theLongestTabName_staysReadable() {
        show { FloatingNavigationBar(MainDestination.TRANSACTIONS, {}, {}) }
        sees(text(MainDestination.TRANSACTIONS.label))

        val layout = layoutOf(text(MainDestination.TRANSACTIONS.label))
        // It was about 7sp
        val size = layout.layoutInput.style.fontSize.value
        assertTrue("$size", size >= 12f)
        assertTrue(layout.size.width > 0 && !layout.didOverflowWidth)
    }

    @Test
    fun aDayInTheCalendar_isAtLeast48dpEachWay() {
        val day = LocalDate.now().withDayOfMonth(15)
        show { DateRangeSheet(day, day, { _, _ -> }, {}, {}) }
        seesPart(formatLongDay(day))

        val bounds = compose.onNodeWithContentDescription(formatLongDay(day), substring = true)
            .getUnclippedBoundsInRoot()
        assertTrue("${bounds.width} x ${bounds.height}", bounds.width.value >= 48f && bounds.height.value >= 48f)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2f)
    fun aLongName_isShownWholeWithLargeText() {
        val name = "Dinner with the whole family at the restaurant on the corner of the old market"
        show { TransactionRow(name, "Food, My Account", 42_000, false, null) }
        sees(name)

        assertTrue(!layoutOf(name).hasVisualOverflow)
    }

    @Test
    fun choicesTooLongToSitSideBySide_areStackedInsteadOfShrunk() {
        val names = listOf("Everything received", "Everything spent", "Everything left")
        show { SegmentedControl(names, names.first(), {}, { it }) }

        val first = compose.onNodeWithText(names[0]).getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText(names[1]).getUnclippedBoundsInRoot()
        assertTrue("$first $second", second.top >= first.bottom)
        assertTrue(layoutOf(names[0]).layoutInput.style.fontSize.value >= 14f)
    }

    private fun layoutOf(words: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(words, useUnmergedTree = true).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.single()
    }
}
