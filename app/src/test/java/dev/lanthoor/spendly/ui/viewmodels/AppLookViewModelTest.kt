package dev.lanthoor.spendly.ui.viewmodels

import android.app.UiModeManager
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.MainThreadRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppLookViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val saved = FakePreferences().apply {
        appTheme.value = AppTheme.DARK
        scheme.value = AppColorScheme.PLUM
    }
    private val savedLook = AppLook(AppTheme.DARK, AppColorScheme.PLUM)
    private val isRead = CompletableDeferred<Unit>()

    /** Gives the saved theme only once [isRead] is done, or fails with it. */
    private val slow = object : PreferencesRepository by saved {
        override fun getTheme() = flow {
            isRead.await()
            emit(AppTheme.DARK)
        }
    }

    @Test
    fun `nothing is drawn with a guess before the saved look is known`() = runTest {
        val viewModel = AppLookViewModel(slow)
        assertNull(viewModel.look.value)
        advanceTimeBy(MAX_LOOK_WAIT_MILLIS - 1)
        assertNull(viewModel.look.value)
        isRead.complete(Unit)
        assertEquals(savedLook, viewModel.look.value)
        advanceTimeBy(MAX_LOOK_WAIT_MILLIS)
        assertEquals(savedLook, viewModel.look.value)
    }

    @Test
    fun `a slow read doesn't hold up the start, and still counts when it is done`() = runTest {
        val viewModel = AppLookViewModel(slow)
        advanceTimeBy(MAX_LOOK_WAIT_MILLIS + 1)
        assertEquals(AppLook(), viewModel.look.value)
        isRead.complete(Unit)
        assertEquals(savedLook, viewModel.look.value)
    }

    @Test
    fun `a failed read gives the default look at once`() = runTest {
        val viewModel = AppLookViewModel(slow)
        isRead.completeExceptionally(IOException("The disk is broken"))
        assertEquals(AppLook(), viewModel.look.value)
    }

    @Test
    fun `a change in the settings shows straight away`() = runTest {
        val viewModel = AppLookViewModel(saved)
        assertEquals(savedLook, viewModel.look.value)
        saved.setTheme(AppTheme.LIGHT)
        saved.setColorScheme(AppColorScheme.TEAL)
        assertEquals(AppLook(AppTheme.LIGHT, AppColorScheme.TEAL), viewModel.look.value)
    }

    @Test
    fun `Android is told about light and dark, and otherwise follows the phone`() {
        assertEquals(
            listOf(UiModeManager.MODE_NIGHT_NO, UiModeManager.MODE_NIGHT_YES, UiModeManager.MODE_NIGHT_AUTO),
            listOf(AppTheme.LIGHT, AppTheme.DARK, AppTheme.SYSTEM).map { it.toNightMode() }
        )
    }
}
