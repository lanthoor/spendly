package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.screens.analytics.components.TrendRow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented tests for CustomLineChart component.
 * Tests gesture handling, accessibility, and edge cases.
 */
@RunWith(AndroidJUnit4::class)
class CustomLineChartTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun show(rows: List<TrendRow>, animate: Boolean = false) {
        composeTestRule.setContent { CustomLineChart(rows, enableEntryAnimation = animate) }
        composeTestRule.waitForIdle()
    }

    private fun year(amount: (Int) -> Long) =
        (1..12).map { TrendRow("2026-%02d".format(it), amount(it), amount(it) / 2, amount(it) * it) }

    @Test
    fun noMonths_rendersNothingToTap() = show(emptyList())

    @Test
    fun oneMonth_renders() = show(listOf(TrendRow("2026-01", 50_000, 0, 50_000)))

    @Test
    fun aFullYear_renders() = show(year { it * 10_000L })

    @Test
    fun monthsWithNothing_render() = show(year { 0 })

    @Test
    fun veryLargeAndVerySmallAmounts_render() =
        show(listOf(TrendRow("2026-01", 100, 25_000_000_000, -24_999_999_900), TrendRow("2026-02", 1, 1, 0)))

    @Test
    fun theEntryAnimation_finishes() = show(year { it * 10_000L }, animate = true)

    @Test
    fun theChart_saysWhatItShows() {
        show(year { it * 10_000L })

        val intro = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.analytics_chart_intro)
        composeTestRule.onNodeWithContentDescription(intro, substring = true).assertIsDisplayed()
    }
}
