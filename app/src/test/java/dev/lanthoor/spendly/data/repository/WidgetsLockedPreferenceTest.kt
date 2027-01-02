package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.local.settingsDataStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WidgetsLockedPreferenceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val preferences by lazy {
        PreferencesRepositoryImpl(settingsDataStore(scope) { File(folder.root, "test.preferences_pb") })
    }

    @After
    fun stop() = scope.cancel()

    private fun isLocked() = runBlocking { preferences.getWidgetsLocked().first() }

    @Test
    fun widgetsLocked_notChosen_followsTheAppLock() = runBlocking {
        assertFalse(isLocked())

        preferences.setAppLockEnabled(true)
        assertTrue(isLocked())

        preferences.setAppLockEnabled(false)
        assertFalse(isLocked())
    }

    @Test
    fun widgetsLocked_chosen_staysAsChosen() = runBlocking {
        preferences.setAppLockEnabled(true)

        preferences.setWidgetsLocked(false)
        assertFalse(isLocked())

        preferences.setWidgetsLocked(true)
        preferences.setAppLockEnabled(false)
        assertTrue(isLocked())
    }

    @Test
    fun widgetsLocked_appLockTurnedOnAgain_locksThemAgain() = runBlocking {
        preferences.setWidgetsLocked(false)

        preferences.setAppLockEnabled(true)

        assertTrue(isLocked())
    }
}
