package dev.lanthoor.spendly.data.repository

import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.core.model.preferences.TimePeriod
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.data.local.settingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DamagedSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings.preferences_pb") }

    private fun TestScope.store() = settingsDataStore(backgroundScope) { file }

    @Test
    fun `a new install has no lock and reads no SMS`() = runTest {
        val preferences = PreferencesRepositoryImpl(store())
        assertFalse(preferences.getAppLockEnabled().first())
        assertFalse(preferences.getSmsAutoDetectionEnabled().first())
        assertFalse(file.exists())
    }

    @Test
    fun `a file that cannot be parsed locks the app and can be saved to again`() = runTest {
        file.writeBytes(ByteArray(6) { -1 })
        checkRecovery(PreferencesRepositoryImpl(store()))
    }

    @Test
    fun `an emptied file locks the app`() = runTest {
        file.writeBytes(ByteArray(0))
        checkRecovery(PreferencesRepositoryImpl(store()))
    }

    @Test
    fun `saved settings are left as they are`() = runTest {
        val store = store()
        store.edit { it[stringPreferencesKey("app_theme")] = "DARK" }
        val preferences = PreferencesRepositoryImpl(store)
        assertEquals(AppTheme.DARK, preferences.getTheme().first())
        assertFalse(preferences.getAppLockEnabled().first())
    }

    @Test
    fun `a file that cannot be opened locks the app, and saving to it does nothing`() = runTest {
        file.mkdirs()
        val preferences = PreferencesRepositoryImpl(store())
        assertTrue(preferences.getAppLockEnabled().first())
        assertFalse(preferences.getSmsAutoDetectionEnabled().first())
        preferences.setTheme(AppTheme.DARK)
        assertEquals(AppTheme.SYSTEM, preferences.getTheme().first())
    }

    @Test
    fun `every choice is saved after the settings were lost`() = runTest {
        file.writeBytes(ByteArray(0))
        val preferences = PreferencesRepositoryImpl(settingsDataStore { file })
        preferences.setTheme(AppTheme.DARK)
        preferences.setColorScheme(AppColorScheme.PLUM)
        preferences.setSmsAutoDetectionEnabled(true)
        preferences.setYearType(YearType.FINANCIAL)
        preferences.setLockTimeout(LockTimeout.FIVE_MINUTES)
        preferences.setAnalyticsTimePeriod(TimePeriod.LastMonth)
        preferences.setAiEnrichmentEnabled(false)
        preferences.setAiModelAvailability(AiModelAvailability.AVAILABLE, 5, "model", "error")
        preferences.setAiEnrichmentBatchSize(7)
        preferences.setAiPromptVersion(3)

        assertEquals(AppTheme.DARK, preferences.getTheme().first())
        assertEquals(AppColorScheme.PLUM, preferences.getColorScheme().first())
        assertTrue(preferences.getSmsAutoDetectionEnabled().first())
        assertEquals(YearType.FINANCIAL, preferences.getYearType().first())
        assertEquals(LockTimeout.FIVE_MINUTES, preferences.getLockTimeout().first())
        val ai = preferences.getAiEnrichmentSettings().first()
        assertEquals(
            listOf(false, AiModelAvailability.AVAILABLE, 5L, "model", "error", 7, 3),
            listOf(
                ai.enabled, ai.availability, ai.lastAvailabilityCheckAt, ai.baseModelName, ai.lastErrorCode,
                ai.batchSize, ai.promptVersion
            )
        )
        preferences.setAiModelAvailability(AiModelAvailability.UNKNOWN, 6, null, null)
        assertEquals(null, preferences.getAiEnrichmentSettings().first().baseModelName)
    }

    private suspend fun checkRecovery(preferences: PreferencesRepositoryImpl) {
        assertTrue(preferences.getAppLockEnabled().first())
        assertFalse(preferences.getSmsAutoDetectionEnabled().first())
        assertEquals(AppTheme.SYSTEM, preferences.getTheme().first())
        preferences.setAppLockEnabled(false)
        assertFalse(preferences.getAppLockEnabled().first())
    }
}
