package dev.lanthoor.spendly.ui.components

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Opens the sheet again if Android closed the app while it was open. [open] gets the row that was being
 * changed, as it is saved now, or null for a new one. A row that has since gone stays closed.
 */
fun <T : Any> CoroutineScope.restoreSheet(
    sheet: SavedSheet,
    state: SavedStateHandle,
    find: (Long) -> Flow<T?>,
    open: (T?) -> Unit
) {
    if (!sheet.isOpen(state)) return
    val id = sheet.id(state) ?: return open(null)
    launch {
        try {
            val row = find(id).first()
            if (row == null) sheet.forget(state) else open(row)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            Log.e("KeptSheet", "Couldn't open the sheet again", e)
        }
    }
}
