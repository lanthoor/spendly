package dev.lanthoor.spendly.ui.viewmodels

import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.FakeScreenLock
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.utils.BootClock
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val LEFT_AT = 1_000_000L
private const val MINUTE = 60_000L

class AppLockViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val preferences = FakePreferences().apply { isLockOn.value = true }
    private val screenLock = FakeScreenLock()
    private var now = 0L
    private val clock = object : BootClock() {
        override fun millis() = now
    }

    private fun AppLockViewModel.at(millis: Long) = apply { now = millis }
    private val viewModel by lazy { AppLockViewModel(preferences, screenLock, clock) }

    private fun comeBackAfter(millis: Long): Boolean {
        viewModel.unlock()
        viewModel.at(LEFT_AT).onBackground()
        viewModel.at(LEFT_AT + millis).onForeground()
        return viewModel.isLocked.value
    }

    @Test
    fun `the app starts locked and opens once unlocked`() {
        assertTrue(viewModel.isLocked.value)
        viewModel.at(LEFT_AT).onForeground()
        assertTrue(viewModel.isLocked.value)
        viewModel.unlock()
        assertFalse(viewModel.isLocked.value)
    }

    @Test
    fun `coming back locks the app once the chosen time is over`() {
        preferences.timeout.value = LockTimeout.ONE_MINUTE
        assertFalse(comeBackAfter(MINUTE - 1))
        assertTrue(comeBackAfter(MINUTE))

        preferences.timeout.value = LockTimeout.IMMEDIATELY
        assertTrue(comeBackAfter(0))
    }

    @Test
    fun `a time before the app was left, as after a restart of the phone, locks it`() {
        preferences.timeout.value = LockTimeout.FIFTEEN_MINUTES
        assertTrue(comeBackAfter(-LEFT_AT + 1))
    }

    @Test
    fun `without the lock the app is never locked`() {
        preferences.isLockOn.value = false
        assertFalse(viewModel.isLocked.value)
        assertFalse(comeBackAfter(60 * MINUTE))
    }

    @Test
    fun `until the setting is known the app stays locked`() {
        val slow = object : PreferencesRepository by preferences {
            override fun getAppLockEnabled(): Flow<Boolean> = flow { awaitCancellation() }
        }
        val waiting = AppLockViewModel(slow, screenLock, clock)
        waiting.at(LEFT_AT).onBackground()
        waiting.at(LEFT_AT + 1).onForeground()
        assertTrue(waiting.isLocked.value)
    }

    @Test
    fun `without a screen lock on the phone the app opens and keeps the setting`() {
        screenLock.isSet = false
        assertFalse(viewModel.isLocked.value)
        viewModel.at(LEFT_AT).onForeground()
        assertFalse(viewModel.isLocked.value)
        assertFalse(comeBackAfter(60 * MINUTE))
        assertTrue(preferences.isLockOn.value)
    }

    @Test
    fun `without a screen lock the lock screen doesn't show while the setting is read`() {
        screenLock.isSet = false
        val slow = object : PreferencesRepository by preferences {
            override fun getAppLockEnabled(): Flow<Boolean> = flow { awaitCancellation() }
        }
        assertFalse(AppLockViewModel(slow, screenLock, clock).isLocked.value)
    }

    @Test
    fun `removing the screen lock while away opens a locked app`() {
        assertTrue(viewModel.isLocked.value)
        viewModel.at(LEFT_AT).onBackground()
        screenLock.isSet = false
        viewModel.at(LEFT_AT + MINUTE).onForeground()
        assertFalse(viewModel.isLocked.value)
    }

    @Test
    fun `adding the screen lock again brings the app lock back`() {
        screenLock.isSet = false
        viewModel.at(LEFT_AT).onForeground()
        viewModel.at(LEFT_AT).onBackground()
        screenLock.isSet = true
        viewModel.at(LEFT_AT + MINUTE).onForeground()
        assertTrue(viewModel.isLocked.value)
    }

    @Test
    fun `with the lock off a screen lock on the phone changes nothing`() {
        preferences.isLockOn.value = false
        screenLock.isSet = false
        assertFalse(comeBackAfter(MINUTE))
        screenLock.isSet = true
        assertFalse(comeBackAfter(MINUTE))
    }

    @Test
    fun `leaving a locked app and coming back in time doesn't open it`() {
        preferences.timeout.value = LockTimeout.FIVE_MINUTES
        viewModel.at(LEFT_AT).onForeground()
        viewModel.at(LEFT_AT).onBackground()
        viewModel.at(LEFT_AT + 1).onForeground()
        assertTrue("never unlocked since the start", viewModel.isLocked.value)

        assertTrue(comeBackAfter(5 * MINUTE))
        viewModel.at(LEFT_AT + 5 * MINUTE).onBackground()
        viewModel.at(LEFT_AT + 5 * MINUTE + 1).onForeground()
        assertTrue("locked again while away", viewModel.isLocked.value)
        viewModel.unlock()
        assertFalse(viewModel.isLocked.value)
    }

    @Test
    fun `recent apps show the content only while the app can't lock`() {
        assertTrue("on, and the phone has a screen lock", viewModel.hidesContent.value)
        viewModel.unlock()
        assertTrue("also after unlocking", viewModel.hidesContent.value)

        preferences.isLockOn.value = false
        assertFalse("turned off", viewModel.hidesContent.value)
        preferences.isLockOn.value = true
        assertTrue("turned on again", viewModel.hidesContent.value)

        screenLock.isSet = false
        viewModel.at(LEFT_AT).onForeground()
        assertFalse("no screen lock on the phone", viewModel.hidesContent.value)
        screenLock.isSet = true
        viewModel.at(LEFT_AT).onForeground()
        assertTrue("screen lock added again", viewModel.hidesContent.value)
    }

    @Test
    fun `until the setting is known recent apps don't show the content`() {
        val slow = object : PreferencesRepository by preferences {
            override fun getAppLockEnabled(): Flow<Boolean> = flow { awaitCancellation() }
        }
        assertTrue(AppLockViewModel(slow, screenLock, clock).hidesContent.value)
        screenLock.isSet = false
        assertFalse(AppLockViewModel(slow, screenLock, clock).hidesContent.value)
    }
}
