package dev.lanthoor.spendly.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import dev.lanthoor.spendly.R
import kotlinx.coroutines.flow.Flow

/** What happened to something edited in a sheet, told once. */
enum class FormEvent { ADDED, SAVED, DELETED, SAVE_FAILED, DELETE_FAILED }

data class FormMessages(
    @param:StringRes val added: Int,
    @param:StringRes val saved: Int,
    @param:StringRes val deleted: Int,
    @param:StringRes val deleteFailed: Int
)

/** Says how adding, saving and deleting went. */
@Composable
fun FormEventToasts(events: Flow<FormEvent>, messages: FormMessages, onSaveAgain: () -> Unit) {
    val toaster = LocalToaster.current
    val resources = LocalResources.current
    val saveAgain by rememberUpdatedState(onSaveAgain)
    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                FormEvent.ADDED -> toaster.success(resources.getString(messages.added))
                FormEvent.SAVED -> toaster.success(resources.getString(messages.saved))
                FormEvent.DELETED -> toaster.success(resources.getString(messages.deleted))
                FormEvent.DELETE_FAILED -> toaster.failure(resources.getString(messages.deleteFailed))
                FormEvent.SAVE_FAILED -> toaster.failure(
                    resources.getString(R.string.error_save_changes),
                    resources.getString(R.string.button_try_again)
                ) { saveAgain() }
            }
        }
    }
}
