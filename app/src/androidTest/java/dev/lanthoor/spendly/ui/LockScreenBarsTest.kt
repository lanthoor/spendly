package dev.lanthoor.spendly.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.ui.components.LockScreen
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.utils.BiometricAuthManager
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Stays on the emulator, as it looks at the status bar Android really draws. */
@RunWith(AndroidJUnit4::class)
class LockScreenBarsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theLockScreen_hasSystemIconsThatShowOnALightPage() = assertStatusBarShows(AppTheme.LIGHT) { it < 0.2f }

    @Test
    fun theLockScreen_hasSystemIconsThatShowOnADarkPage() = assertStatusBarShows(AppTheme.DARK) { it > 0.7f }

    /** The clock and the other icons must stand out from the lock screen. */
    private fun assertStatusBarShows(theme: AppTheme, isAnIcon: (luminance: Float) -> Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val resources = context.resources
        val height = resources.getDimensionPixelSize(resources.getIdentifier("status_bar_height", "dimen", "android"))
        compose.setContent { SpendlyTheme(theme) { LockScreen({}, BiometricAuthManager(context)) } }
        compose.onNodeWithText(context.getString(R.string.title_locked)).assertIsDisplayed()

        compose.waitUntil("The status bar icons show", 5_000) {
            val screen = instrumentation.uiAutomation.takeScreenshot()
            (0 until screen.width step 2).any { x ->
                (0 until height step 2).any { y -> isAnIcon(Color(screen.getPixel(x, y)).luminance()) }
            }
        }
    }
}
