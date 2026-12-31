package dev.lanthoor.spendly.ui

import androidx.lifecycle.SavedStateHandle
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
import androidx.core.view.WindowCompat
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
import dev.lanthoor.spendly.ui.components.MatchDialogSystemBars
import dev.lanthoor.spendly.ui.screens.IntegrityBlockScreen
import dev.lanthoor.spendly.ui.screens.SplashScreen
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.ui.viewmodels.InitializationViewModel
import dev.lanthoor.spendly.utils.BiometricAuthManager
import dev.lanthoor.spendly.utils.LeftoverReceiptCleaner
import dev.lanthoor.spendly.domain.usecase.recurring.RecurringTransactionProcessor
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog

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
            LeftoverReceiptCleaner(ApplicationProvider.getApplicationContext(), unused()),
            SavedStateHandle()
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
    fun theLockScreen_asksForDarkSystemIconsOnALightPage() = assertSystemIcons(AppTheme.LIGHT, areDark = true)

    @Test
    fun theLockScreen_asksForLightSystemIconsOnADarkPage() = assertSystemIcons(AppTheme.DARK, areDark = false)

    @Test
    fun theLockScreen_changesItsSystemIconsWithThePage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var theme by mutableStateOf(AppTheme.LIGHT)
        compose.setContent { SpendlyTheme(theme) { LockScreen({}, BiometricAuthManager(context)) } }
        theme = AppTheme.DARK
        compose.waitForIdle()

        val window = checkNotNull(ShadowDialog.getLatestDialog().window)
        assertEquals(false, WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
    }

    @Test
    fun matchingDialogBars_outsideADialog_doesNothing() {
        compose.setContent {
            SpendlyTheme {
                MatchDialogSystemBars()
                Text("No dialog")
            }
        }

        compose.onNodeWithText("No dialog").assertIsDisplayed()
    }

    // What the phone then draws is checked on the emulator, in LockScreenBarsTest
    private fun assertSystemIcons(theme: AppTheme, areDark: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { SpendlyTheme(theme) { LockScreen({}, BiometricAuthManager(context)) } }
        compose.onNodeWithText(text(R.string.title_locked)).assertIsDisplayed()

        val window = checkNotNull(ShadowDialog.getLatestDialog().window)
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertEquals(areDark, bars.isAppearanceLightStatusBars)
        assertEquals(areDark, bars.isAppearanceLightNavigationBars)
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
