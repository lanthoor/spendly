package dev.lanthoor.spendly.ui

import android.content.res.Configuration
import android.view.ViewTreeObserver
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.core.graphics.Insets
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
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

private const val CUTOUT = 100
private const val BUTTONS = 120

@RunWith(AndroidJUnit4::class)
class SpendlyWindowTest {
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

    private fun hasDarkBarIcons() = compose.runOnUiThread {
        val window = compose.activity.window
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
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

    @Test
    fun theApp_staysClearOfWhatIsBesideTheScreen() {
        // As on a phone on its side, with the camera cut out of one side and the system's buttons on the other
        val beside = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(CUTOUT, 0, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, BUTTONS, 0))
            .build()
        look = AppLook()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(beside)) {
                SpendlyWindow(look, onTheme = {}) { Box(Modifier.fillMaxSize().testTag("screen")) }
            }
        }
        val screen = compose.onNodeWithTag("screen").fetchSemanticsNode()
        assertEquals(CUTOUT.toFloat(), screen.boundsInRoot.left)
        assertEquals((compose.activity.window.decorView.width - BUTTONS).toFloat(), screen.boundsInRoot.right)
    }

    @Test
    fun theStatusBar_followsTheThemeSetInTheApp() {
        look = AppLook(AppTheme.DARK)
        show()
        compose.onNodeWithText("The app").assertIsDisplayed()
        assertEquals(false, hasDarkBarIcons())
        look = AppLook(AppTheme.LIGHT)
        compose.waitForIdle()
        assertEquals(true, hasDarkBarIcons())
        assertEquals(listOf(AppTheme.DARK, AppTheme.LIGHT), themes)
    }
}

/** Notes what it is told instead of passing it on, as Android has no way to ask for it. */
private class RecordingActivity : ComponentActivity() {
    val showsInRecentApps = mutableListOf<Boolean>()
    override fun setRecentsScreenshotEnabled(enabled: Boolean) {
        showsInRecentApps += enabled
    }
}

@RunWith(AndroidJUnit4::class)
class HideFromRecentAppsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun recentApps_showTheContentOnlyWhenAllowed() {
        val activity = compose.runOnUiThread { RecordingActivity() }
        var isHidden by mutableStateOf(true)
        compose.setContent {
            CompositionLocalProvider(LocalActivity provides activity) { HideFromRecentApps(isHidden) }
        }
        compose.waitForIdle()
        isHidden = false
        compose.waitForIdle()
        assertEquals(listOf(false, true), activity.showsInRecentApps)
    }

    @Test
    @SdkSuppress(maxSdkVersion = 32)
    fun beforeAndroid13_theWindowIsSecureWhileHidden() {
        var isHidden by mutableStateOf(true)
        compose.setContent { HideFromRecentApps(isHidden) }
        fun isSecure() = compose.runOnIdle { compose.activity.window.attributes.flags and FLAG_SECURE != 0 }
        assertEquals(true, isSecure())
        isHidden = false
        assertEquals(false, isSecure())
    }
}

/** Without an open screen, as Android restarts those that don't expect the change. */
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
