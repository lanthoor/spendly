package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.testing.ScreenTest
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun aScrollingArea_isMarkedAtItsFoot_untilTheEndIsReached() {
        val scroll = ScrollState(0)
        show {
            Column(
                Modifier
                    .size(100.dp)
                    .testTag("area")
                    // Red where the app fades to the popup's colour, to tell it from the white content
                    .moreBelowHint(scroll, Color.Red)
                    .verticalScroll(scroll)
            ) {
                Box(
                    Modifier
                        .size(100.dp, 300.dp)
                        .background(Color.White)
                )
            }
        }
        // A little above the foot, clear of the line and well into the fade
        fun isMarked(): Boolean {
            compose.waitForIdle()
            val pixels = compose.onNodeWithTag("area").captureToImage().toPixelMap()
            return pixels[pixels.width / 2, pixels.height * 95 / 100].green < 0.5f
        }
        assertTrue(isMarked())

        compose.runOnIdle { runBlocking { scroll.scrollTo(scroll.maxValue) } }
        assertFalse(isMarked())
    }
}
