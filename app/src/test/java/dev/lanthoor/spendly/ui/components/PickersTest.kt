package dev.lanthoor.spendly.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.testing.ScreenTest
import java.time.LocalDate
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
