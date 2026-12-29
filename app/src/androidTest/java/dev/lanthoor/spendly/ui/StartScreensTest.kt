package dev.lanthoor.spendly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.domain.repository.InitializationRepository
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.unused
import dev.lanthoor.spendly.ui.components.HiddenWhile
import dev.lanthoor.spendly.ui.components.LockScreen
import dev.lanthoor.spendly.ui.screens.IntegrityBlockScreen
import dev.lanthoor.spendly.ui.screens.SplashScreen
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.ui.viewmodels.InitializationViewModel
import dev.lanthoor.spendly.utils.BiometricAuthManager
import dev.lanthoor.spendly.utils.LeftoverReceiptCleaner
import dev.lanthoor.spendly.utils.RecurringTransactionProcessor
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private var retries = 0

    private fun text(id: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    @Test
    fun starting_showsProgress() {
        compose.mainClock.autoAdvance = false
        compose.setContent { SpendlyTheme { SplashScreen(InitializationState.Loading) { retries++ } } }

        compose.onNodeWithText(text(R.string.app_name)).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.label_loading)).assertIsDisplayed()
    }

    @Test
    fun failedStart_canBeRetried() {
        compose.setContent { SpendlyTheme { SplashScreen(InitializationState.Error("boom")) { retries++ } } }

        compose.onNodeWithText(text(R.string.msg_initialization_failed)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.button_try_again)).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun aFailedStart_opensTheAppOnceTryingAgainWorks() {
        val starts = object : InitializationRepository {
            var count = 0
            override fun initialize() = flow {
                emit(InitializationState.Loading)
                emit(if (++count < 3) InitializationState.Error("boom") else InitializationState.Success(true, true))
            }

            override suspend fun isInitialized() = false
        }
        val viewModel = InitializationViewModel(
            starts,
            RecurringTransactionProcessor(FakeRecurring(), FakeExpenses(), FakeIncomes()),
            LeftoverReceiptCleaner(ApplicationProvider.getApplicationContext(), unused())
        )
        compose.setContent {
            val state by viewModel.initializationState.collectAsState()
            SpendlyTheme {
                if (state is InitializationState.Success) Text("The app") else SplashScreen(state, viewModel::retry)
            }
        }

        compose.onNodeWithText(text(R.string.button_try_again)).performClick()
        compose.onNodeWithText(text(R.string.msg_initialization_failed)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.button_try_again)).performClick()
        compose.onNodeWithText("The app").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.msg_initialization_failed)).assertDoesNotExist()
    }

    @Test
    fun blockedPhone_saysWhyAndCanBeRetried() {
        compose.setContent { SpendlyTheme { IntegrityBlockScreen("MEETS_NOTHING") { retries++ } } }

        compose.onNodeWithText(text(R.string.integrity_block_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.integrity_block_error, "MEETS_NOTHING")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.button_try_again)).performScrollTo().performClick()
        assertEquals(1, retries)
    }

    @Test
    fun lockedApp_withoutAScreenLockToAsk_saysSo() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { SpendlyTheme { LockScreen({ retries++ }, BiometricAuthManager(context)) } }

        compose.onNodeWithText(text(R.string.title_locked)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.msg_auth_not_available)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.button_authenticate)).assertDoesNotExist()
        assertEquals(0, retries)
    }

    @Test
    fun theLockScreen_hasSystemIconsThatShowOnALightPage() = assertStatusBarShows(AppTheme.LIGHT) { it < 0.2f }

    @Test
    fun theLockScreen_hasSystemIconsThatShowOnADarkPage() = assertStatusBarShows(AppTheme.DARK) { it > 0.7f }

    /** Looks at the real screen: the clock and the other icons must stand out from the lock screen. */
    private fun assertStatusBarShows(theme: AppTheme, isAnIcon: (luminance: Float) -> Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val resources = instrumentation.targetContext.resources
        val height = resources.getDimensionPixelSize(resources.getIdentifier("status_bar_height", "dimen", "android"))
        compose.setContent { SpendlyTheme(theme) { LockScreen({}, BiometricAuthManager(instrumentation.targetContext)) } }
        compose.onNodeWithText(text(R.string.title_locked)).assertIsDisplayed()

        compose.waitUntil("The status bar icons show", 5_000) {
            val screen = instrumentation.uiAutomation.takeScreenshot()
            (0 until screen.width step 2).any { x ->
                (0 until height step 2).any { y -> isAnIcon(Color(screen.getPixel(x, y)).luminance()) }
            }
        }
    }

    @Test
    fun aLockedApp_isNotDrawnBehindTheLockScreen() {
        var isLocked by mutableStateOf(true)
        var background = Color.Unspecified
        compose.setContent {
            SpendlyTheme {
                background = MaterialTheme.colorScheme.background
                Box(Modifier.size(100.dp).testTag("app")) {
                    HiddenWhile(isLocked) {
                        Box(Modifier.fillMaxSize().background(Color.Red)) { Text("The app") }
                    }
                }
            }
        }
        fun corner() = compose.onNodeWithTag("app").captureToImage().toPixelMap().let { it[it.width - 5, it.height - 5] }

        assertEquals(background, corner())
        isLocked = false
        assertEquals(Color.Red, corner())
        isLocked = true
        assertEquals(background, corner())
        compose.onNodeWithText("The app").assertExists("It stays in place for when it is unlocked")
    }
}
