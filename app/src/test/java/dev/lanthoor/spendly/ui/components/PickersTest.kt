package dev.lanthoor.spendly.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.testing.ScreenTest
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The date and month pickers on a small phone, with large text and on its side. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PickersTest : ScreenTest() {

    private val day = LocalDate.of(2026, 9, 15)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun theMonthArrows_keepTheirSize_besideALongMonth() {
        show { DatePickerPopup(day, {}, {}) }

        listOf(R.string.cd_previous_month, R.string.cd_next_month).forEach { arrow ->
            val bounds = button(text(arrow)).getUnclippedBoundsInRoot()
            assertTrue("${bounds.width} x ${bounds.height}", bounds.width.value >= 48f && bounds.height.value >= 48f)
        }
    }

    @Test
    fun monthsPastTheNewest_cannotBePicked() {
        var picked: YearMonth? = null
        val latest = YearMonth.now().minusMonths(1)
        show { MonthPickerDialog(latest.year, latest.monthValue, { y, m -> picked = YearMonth.of(y, m) }, {}, latest = latest) }

        button(text(R.string.label_this_month)).assertIsNotEnabled()
        tap(formatMonthYear(latest))
        assertEquals(latest, picked)
        // In the newest month's year, unless that is December, the month after it is there and off
        if (latest.monthValue < 12) button(formatMonthYear(latest.plusMonths(1))).assertIsNotEnabled()
    }

    @Test
    fun thisMonth_canBePicked_whenItIsTheNewest() {
        var picked: YearMonth? = null
        val now = YearMonth.now()
        show { MonthPickerDialog(2020, 3, { y, m -> picked = YearMonth.of(y, m) }, {}, latest = now) }

        tap(text(R.string.label_this_month))
        assertEquals(now, picked)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi", fontScale = 2f)
    fun onItsSide_theWholeYearIsOnScreen() {
        show { MonthPickerDialog(2026, 9, { _, _ -> }, {}) }

        // Six to a row, so July starts the second
        val january = button("January 2026").getUnclippedBoundsInRoot()
        val june = button("June 2026").getUnclippedBoundsInRoot()
        val july = button("July 2026").getUnclippedBoundsInRoot()
        assertEquals(january.top, june.top)
        assertTrue(july.top >= january.bottom)
        button("December 2026").assertExists()
    }

    @Test
    fun theMarkOfMoreBelow_fadesTheFootOverALine() {
        // Drawn straight onto a bitmap: a capture of the screen did not always have it
        val image = ImageBitmap(100, 100)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(100f, 100f)) {
            drawRect(Color.White)
            drawMoreBelow(Color.Red, Color.Blue)
        }
        val column = image.toPixelMap()

        assertEquals(Color.White, column[50, 50])
        assertTrue(column[50, 95].green < 0.5f)
        assertTrue(column[50, 99].blue > column[50, 99].red)
    }
}
