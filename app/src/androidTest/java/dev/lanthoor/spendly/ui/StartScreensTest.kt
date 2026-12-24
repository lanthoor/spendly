package dev.lanthoor.spendly.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.InitializationRepository
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.ui.components.LockScreen
import dev.lanthoor.spendly.ui.screens.IntegrityBlockScreen
import dev.lanthoor.spendly.ui.screens.SplashScreen
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.ui.viewmodels.InitializationViewModel
import dev.lanthoor.spendly.utils.BiometricAuthManager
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
            starts, RecurringTransactionProcessor(FakeRecurring(), FakeExpenses(), FakeIncomes())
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
}
