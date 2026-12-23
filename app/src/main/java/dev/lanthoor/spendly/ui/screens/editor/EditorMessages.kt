package dev.lanthoor.spendly.ui.screens.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.ui.components.LocalToaster

/** Says how saving and deleting went, and leaves the screen once the work is done. */
@Composable
internal fun EditorEvents(viewModel: TransactionEditorViewModel, isNew: Boolean, onClose: () -> Unit) {
    val toaster = LocalToaster.current
    val resources = LocalResources.current
    val close by rememberUpdatedState(onClose)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val isExpense = viewModel.form.value.type == TransactionType.EXPENSE
            val tryAgain = resources.getString(R.string.button_try_again)
            val receiptFailed = resources.getString(R.string.error_add_receipt)
            when (event) {
                EditorEvent.SAVED -> toaster.success(resources.getString(savedMessage(isExpense, isNew)))
                EditorEvent.SAVED_WITHOUT_RECEIPT, EditorEvent.RECEIPT_FAILED -> toaster.failure(receiptFailed)
                EditorEvent.SAVE_FAILED ->
                    toaster.failure(resources.getString(R.string.error_save_changes), tryAgain, viewModel::save)

                EditorEvent.DELETED -> toaster.success(
                    resources.getString(if (isExpense) R.string.msg_expense_deleted else R.string.msg_income_deleted)
                )

                EditorEvent.DELETE_FAILED -> toaster.failure(
                    resources.getString(if (isExpense) R.string.error_delete_expense else R.string.error_delete_income),
                    tryAgain,
                    viewModel::delete
                )

                EditorEvent.RECEIPT_DELETE_FAILED ->
                    toaster.failure(resources.getString(R.string.error_delete_receipt))
            }
            if (event.isDone) close()
        }
    }
}

private val EditorEvent.isDone: Boolean
    get() = this == EditorEvent.SAVED || this == EditorEvent.SAVED_WITHOUT_RECEIPT || this == EditorEvent.DELETED

private fun savedMessage(isExpense: Boolean, isNew: Boolean): Int = when {
    isNew && isExpense -> R.string.notification_expense_added
    isNew -> R.string.notification_income_added
    isExpense -> R.string.msg_expense_updated
    else -> R.string.msg_income_updated
}
