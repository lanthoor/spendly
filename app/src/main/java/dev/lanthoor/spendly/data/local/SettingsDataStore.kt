package dev.lanthoor.spendly.data.local

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

val APP_LOCK_ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")

/**
 * The settings to go on with when the saved ones are lost. Nobody can tell whether the app lock was on,
 * so it is turned on: the phone's own screen lock opens the app, and it can be turned off again.
 * Everything else takes its usual default, which leaves bank SMS unread.
 */
val SETTINGS_AFTER_DAMAGE: Preferences = preferencesOf(APP_LOCK_ENABLED_KEY to true)

/** The settings file, which is replaced with [SETTINGS_AFTER_DAMAGE] when it can no longer be read. */
fun settingsDataStore(
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    file: () -> File
): DataStore<Preferences> = PreferenceDataStoreFactory.create(
    corruptionHandler = ReplaceFileCorruptionHandler { SETTINGS_AFTER_DAMAGE },
    migrations = listOf(RestoreLostSettings(file)),
    scope = scope,
    produceFile = file
)

/**
 * A damaged file can also read as holding nothing at all, for example when it has been emptied.
 * The app never saves an empty file, so one that is there and holds nothing has lost its settings.
 */
private class RestoreLostSettings(private val file: () -> File) : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = currentData.asMap().isEmpty() && file().exists()
    override suspend fun migrate(currentData: Preferences) = SETTINGS_AFTER_DAMAGE
    override suspend fun cleanUp() = Unit
}
