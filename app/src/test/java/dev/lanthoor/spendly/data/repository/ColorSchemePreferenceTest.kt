package dev.lanthoor.spendly.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ColorSchemePreferenceTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `indigo comes first and is used until another is chosen`() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "test.preferences_pb")
        }
        val preferences = PreferencesRepositoryImpl(store)
        assertEquals(listOf("INDIGO", "TEAL", "PLUM", "LIME"), AppColorScheme.entries.map { it.name })
        assertEquals(AppColorScheme.INDIGO, preferences.getColorScheme().first())

        AppColorScheme.entries.reversed().forEach {
            preferences.setColorScheme(it)
            assertEquals(it, preferences.getColorScheme().first())
        }

        store.edit { it[stringPreferencesKey("color_scheme")] = "MAUVE" }
        assertEquals(AppColorScheme.INDIGO, preferences.getColorScheme().first())
    }
}
