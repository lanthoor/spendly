package dev.lanthoor.spendly.ui.screens.datamanagement

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.ui.components.MeterBar
import dev.lanthoor.spendly.ui.components.PasswordField
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SpendlyDialog
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.theme.spendlyColors
import dev.lanthoor.spendly.workers.PendingRestore

private const val PERCENT = 100f

/** The progress and result of a backup or restore, over whatever is on screen. */
@Composable
fun BackupDialogHost(viewModel: DataManagementViewModel) {
    val exporting by viewModel.exportProgress.collectAsStateWithLifecycle()
    val importing by viewModel.importProgress.collectAsStateWithLifecycle()
    val toConfirm by viewModel.restoreToConfirm.collectAsStateWithLifecycle()
    val pickers = rememberBackupPickers(viewModel)

    // Nothing typed stays behind once the question is gone, whichever screen asked for the file
    LaunchedEffect(toConfirm == null) { if (toConfirm == null) viewModel.importPassword.clearText() }

    toConfirm?.let {
        ConfirmRestoreDialog(it, viewModel.importPassword, viewModel::confirmImport, viewModel::dismissImport)
    }

    ExportDialogs(exporting, pickers.export, viewModel::cancel, viewModel::close)
    ImportDialogs(importing, pickers.import, viewModel::cancel, viewModel::close)
}

/** Asks before a backup replaces what is on the phone. Back and Cancel leave everything as it is. */
@Composable
private fun ConfirmRestoreDialog(
    restore: PendingRestore,
    password: TextFieldState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    SpendlyDialog(
        title = stringResource(R.string.title_confirm_restore),
        message = stringResource(
            R.string.msg_confirm_restore,
            restore.fileName ?: stringResource(R.string.label_chosen_file)
        ),
        icon = SpendlyIcons.Warning,
        iconTint = scheme.error,
        iconBackground = MaterialTheme.spendlyColors.dangerTile,
        onDismiss = onDismiss,
        avoidsKeyboard = restore.isProtected,
        buttons = {
            QuietButton(stringResource(R.string.button_cancel), onDismiss)
            PrimaryButton(
                text = stringResource(R.string.button_replace),
                onClick = onConfirm,
                enabled = !restore.isProtected || (password.text.isNotEmpty() && !restore.isChecking),
                color = scheme.error,
                contentColor = scheme.onError
            )
        }
    ) {
        if (restore.isProtected) {
            PasswordField(
                label = stringResource(R.string.label_backup_password),
                state = password,
                errorText = if (restore.isWrongPassword) stringResource(R.string.error_wrong_password) else null,
                onDone = onConfirm,
                modifier = Modifier.padding(top = 14.dp)
            )
        }
    }
}

@Composable
internal fun ExportDialogs(state: ExportProgress, onRetry: () -> Unit, onCancel: () -> Unit, onClose: () -> Unit) {
    state.step()?.let { ProgressDialog(stringResource(R.string.title_exporting_data), it, onCancel) }
    if (state is ExportProgress.Success) {
        val size = Formatter.formatShortFileSize(LocalContext.current, state.fileSizeBytes)
        DoneDialog(
            title = stringResource(R.string.title_export_success),
            message = pluralStringResource(R.plurals.msg_export_finished, state.recordCount, state.recordCount, size),
            onClose = onClose
        )
    }
    if (state is ExportProgress.Error) {
        val interrupted = state.problem == BackupProblem.INTERRUPTED
        val title = if (interrupted) R.string.title_export_interrupted else R.string.title_export_failed
        FailedDialog(stringResource(title), stringResource(state.problem.exportText()), onRetry, onClose)
    }
}

@Composable
internal fun ImportDialogs(state: ImportProgress, onRetry: () -> Unit, onCancel: () -> Unit, onClose: () -> Unit) {
    state.step()?.let { ProgressDialog(stringResource(R.string.title_importing_data), it, onCancel) }
    if (state is ImportProgress.Success) {
        ImportedDialog(state, onClose)
    }
    if (state is ImportProgress.Error) {
        val interrupted = state.problem == BackupProblem.INTERRUPTED
        val title = if (interrupted) R.string.title_import_interrupted else R.string.title_import_failed
        FailedDialog(stringResource(title), stringResource(state.problem.importText()), onRetry, onClose)
    }
}

/** What came back, and what did not. */
@Composable
private fun ImportedDialog(state: ImportProgress.Success, onClose: () -> Unit) {
    val title = stringResource(R.string.title_import_success)
    val missing = state.receiptsNotRestored
    if (missing == 0) {
        DoneDialog(title, restored(state.recordCounts), onClose)
    } else {
        val warning = pluralStringResource(R.plurals.msg_receipts_not_restored, missing, missing)
        SpendlyDialog(
            title = title,
            message = restored(state.recordCounts) + "\n\n" + warning,
            icon = SpendlyIcons.Warning,
            iconTint = MaterialTheme.colorScheme.error,
            iconBackground = MaterialTheme.spendlyColors.dangerTile,
            onDismiss = onClose,
            buttons = { PrimaryButton(stringResource(R.string.button_ok), onClose) }
        )
    }
}

/** "Restored 318 expenses, 42 income entries, 47 receipts and 5 budgets." */
@Composable
private fun restored(counts: Map<String, Int>): String {
    @Composable
    fun count(plural: Int, key: String): String = (counts[key] ?: 0).let { pluralStringResource(plural, it, it) }
    return stringResource(
        R.string.msg_import_finished,
        count(R.plurals.expense_count, "expenses"),
        count(R.plurals.income_entry_count, "income"),
        count(R.plurals.receipt_count, "receipts"),
        count(R.plurals.budget_count, "budgets")
    )
}

@Composable
private fun ProgressDialog(title: String, step: BackupStep, onCancel: () -> Unit) {
    SpendlyDialog(
        title = title,
        onDismiss = {},
        isDismissible = false,
        buttons = { QuietButton(stringResource(R.string.button_cancel), onCancel) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(step.text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.percent, step.percent),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        MeterBar(step.percent / PERCENT, MaterialTheme.colorScheme.primary, height = 10.dp)
    }
}

@Composable
private fun DoneDialog(title: String, message: String, onClose: () -> Unit) {
    SpendlyDialog(
        title = title,
        message = message,
        icon = SpendlyIcons.Check,
        iconTint = MaterialTheme.spendlyColors.positive,
        iconBackground = MaterialTheme.spendlyColors.successTile,
        onDismiss = onClose,
        buttons = { PrimaryButton(stringResource(R.string.button_ok), onClose) }
    )
}

@Composable
private fun FailedDialog(title: String, message: String, onRetry: () -> Unit, onClose: () -> Unit) {
    SpendlyDialog(
        title = title,
        message = message,
        icon = SpendlyIcons.Warning,
        iconTint = MaterialTheme.colorScheme.error,
        iconBackground = MaterialTheme.spendlyColors.dangerTile,
        onDismiss = onClose,
        buttons = {
            QuietButton(stringResource(R.string.button_close), onClose)
            PrimaryButton(
                text = stringResource(R.string.button_try_again),
                onClick = {
                    onClose()
                    onRetry()
                }
            )
        }
    )
}
