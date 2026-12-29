package dev.lanthoor.spendly.ui

import android.content.res.Configuration
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.ui.viewmodels.AppLook
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Stays on the emulator: Robolectric never settles while a window holds back its first frame. */
@RunWith(AndroidJUnit4::class)
class FirstFrameTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var look by mutableStateOf<AppLook?>(null)
    private val themes = mutableListOf<AppTheme>()
    private val backgrounds = mutableListOf<Color>()
    private var frames = 0

    private fun show() = compose.setContent {
        SpendlyWindow(look, onTheme = { themes += it }) {
            backgrounds += MaterialTheme.colorScheme.background
            Text("The app")
        }
    }

    @Test
    fun nothingIsDrawn_untilTheSavedLookIsKnown() {
        show()
        compose.runOnUiThread {
            val content = compose.activity.window.decorView
            content.viewTreeObserver.addOnDrawListener(ViewTreeObserver.OnDrawListener { frames++ })
            content.invalidate()
        }
        Thread.sleep(500)
        assertEquals(0, frames)
        assertEquals(emptyList<AppTheme>(), themes)

        look = AppLook(AppTheme.DARK, AppColorScheme.TEAL)
        compose.onNodeWithText("The app").assertIsDisplayed()
        compose.waitUntil { frames > 0 }
        assertEquals(listOf(AppTheme.DARK), themes)
        assertEquals("no other look before it", listOf(Color(0xFF0B1A18)), backgrounds.distinct())
    }
}

/**
 * Without an open screen, as Android restarts those that don't expect the change. Stays on the
 * emulator, as Robolectric does not apply a theme set for the app.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class LaunchWindowTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext

    private fun night() = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

    private fun waitForNight(expected: Int) {
        repeat(50) { if (night() != expected) Thread.sleep(100) }
        assertEquals(expected, night())
    }

    @Test
    fun androidRemembersTheTheme_andFollowsThePhoneAgain() {
        app.matchLaunchWindow(AppTheme.SYSTEM)
        Thread.sleep(500)
        val phone = night()
        app.matchLaunchWindow(AppTheme.DARK)
        waitForNight(Configuration.UI_MODE_NIGHT_YES)
        app.matchLaunchWindow(AppTheme.LIGHT)
        waitForNight(Configuration.UI_MODE_NIGHT_NO)
        app.matchLaunchWindow(AppTheme.SYSTEM)
        waitForNight(phone)
    }
}
