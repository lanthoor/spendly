package dev.lanthoor.spendly.ui.components

import androidx.lifecycle.SavedStateHandle

/*
 * What a half-filled form keeps in Android's saved state, which survives Android closing the app. Only what
 * differs from how the form opened is kept, so the rest comes back as it is saved now.
 */

/** Keeps [value] under [key] if it is not what the form started with. */
fun SavedStateHandle.keep(key: String, value: Any?, start: Any?) {
    if (value == start) remove<Any>(key) else set(key, value)
}

/** What was kept under [key], which may be null, or [start] if the field was never changed. */
inline fun <reified T> SavedStateHandle.kept(key: String, start: T): T =
    if (contains(key)) get<Any?>(key) as T else start

fun SavedStateHandle.forget(keys: List<String>) = keys.forEach { remove<Any>(it) }

/** The names a sheet's form is kept under: that it is open, on which row, and its fields. */
class SavedSheet(private val openKey: String, private val idKey: String, private val fieldKeys: List<String>) {
    fun isOpen(state: SavedStateHandle): Boolean = state.get<Boolean>(openKey) == true

    /** The row being changed, or null for one being added. */
    fun id(state: SavedStateHandle): Long? = state[idKey]

    fun forget(state: SavedStateHandle) = state.forget(fieldKeys + openKey + idKey)
}
