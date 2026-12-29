package dev.lanthoor.spendly.ui.screens.dashboard.race

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.ui.theme.spendlyColors
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val SCENE = "scene"

class RaceSceneTest {
    @get:Rule
    val compose = createComposeRule()

    private var income by mutableStateOf(0L)
    private var expenses by mutableStateOf(0L)

    /**
     * The scene stands still while animations are off, and Gradle turns them off to run these tests
     * (`animationsDisabled`), so the tests that watch it set the phone's animator speed themselves.
     */
    private fun withAnimatorScale(scale: String, test: () -> Unit) {
        val before = shell("settings get global animator_duration_scale").trim()
        shell("settings put global animator_duration_scale $scale")
        try {
            test()
        } finally {
            val restore = if (before == "null") "delete global animator_duration_scale" else
                "put global animator_duration_scale $before"
            shell("settings $restore")
        }
    }

    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
    }

    private fun text(id: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    private fun show(isActive: Boolean) {
        // Endless animations only run while the test moves the clock itself
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SpendlyTheme {
                Box(Modifier.testTag(SCENE).background(MaterialTheme.spendlyColors.hero)) {
                    RaceScene(income, expenses, isActive)
                }
            }
        }
    }

    private fun change(newIncome: Long, newExpenses: Long) {
        income = newIncome
        expenses = newExpenses
        compose.mainClock.advanceTimeBy(100)
    }

    private fun picture(): Bitmap = compose.onNodeWithTag(SCENE).captureToImage().asAndroidBitmap()

    private fun pictureAfter(millis: Long): Bitmap {
        compose.mainClock.advanceTimeBy(millis)
        return picture()
    }

    private val moods = listOf(
        Triple(0L, 0L, text(R.string.cd_race_friends)),
        Triple(100_000L, 40_000L, text(R.string.cd_race_comfortable, "₹1,000", "₹400")),
        Triple(100_000L, 95_000L, text(R.string.cd_race_close, "₹1,000", "₹950")),
        Triple(40_000L, 100_000L, text(R.string.cd_race_expenses_ahead, "₹400", "₹1,000"))
    )

    @Test
    fun everyMood_isSpokenAndLooksDifferent() {
        show(isActive = false)
        val pictures = moods.map { (newIncome, newExpenses, spoken) ->
            change(newIncome, newExpenses)
            compose.onNodeWithContentDescription(spoken).assertIsDisplayed()
            picture()
        }
        pictures.forEachIndexed { index, picture ->
            pictures.drop(index + 1).forEach { assertFalse(picture.sameAs(it)) }
        }
    }

    @Test
    fun theShownCard_moves() = withAnimatorScale("1") {
        show(isActive = true)
        moods.forEach { (newIncome, newExpenses, spoken) ->
            change(newIncome, newExpenses)
            assertFalse(spoken, picture().sameAs(pictureAfter(millis = 330)))
        }
    }

    @Test
    fun withAnimationsRemoved_theShownCardStandsStill() = withAnimatorScale("0") {
        show(isActive = true)
        moods.forEach { (newIncome, newExpenses, spoken) ->
            change(newIncome, newExpenses)
            assertTrue(spoken, picture().sameAs(pictureAfter(millis = 330)))
        }
    }

    @Test
    fun cardsBesideIt_standStill() {
        show(isActive = false)
        moods.forEach { (newIncome, newExpenses, spoken) ->
            change(newIncome, newExpenses)
            assertTrue(spoken, picture().sameAs(pictureAfter(millis = 330)))
        }
    }

    @Test
    fun hugeAmounts_fitTheCard() {
        show(isActive = false)
        change(999_999_999_999L, 999_999_999_998L)
        val spoken = text(R.string.cd_race_close, "₹9,99,99,99,999.99", "₹9,99,99,99,999.98")
        compose.onNodeWithContentDescription(spoken).assertIsDisplayed()
    }
}
