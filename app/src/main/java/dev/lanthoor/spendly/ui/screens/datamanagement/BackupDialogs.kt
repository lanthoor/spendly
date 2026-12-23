package dev.lanthoor.spendly.ui.screens.datamanagement

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.ui.components.MeterBar
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SpendlyDialog
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.theme.spendlyColors

private const val PERCENT = 100f

/** How far along the work is, and what is being done. */
internal data class BackupStep(val percent: Int, @param:StringRes val text: Int)

internal fun ExportProgress.step(): BackupStep? = when (this) {
    is ExportProgress.QueryingData -> BackupStep(progress, R.string.status_querying_data)
    is ExportProgress.ProcessingReceipts -> BackupStep(progress, R.string.status_processing_receipts)
    is ExportProgress.Building -> BackupStep(progress, R.string.status_building_export)
    is ExportProgress.Serializing -> BackupStep(progress, R.string.status_building_export)
    is ExportProgress.Writing -> BackupStep(progress, R.string.status_writing_file)
    is ExportProgress.Success, is ExportProgress.Error, ExportProgress.Idle, ExportProgress.Cancelled -> null
}

internal fun ImportProgress.step(): BackupStep? = when (this) {
    is ImportProgress.Parsing -> BackupStep(progress, R.string.status_parsing_json)
    is ImportProgress.Validating -> BackupStep(progress, R.string.status_validating_data)
    is ImportProgress.ClearingData -> BackupStep(progress, R.string.status_clearing_old_data)
    is ImportProgress.ImportingMasterData -> BackupStep(progress, R.string.status_importing_master_data)
    is ImportProgress.ImportingExpenses -> BackupStep(progress, R.string.status_importing_expenses)
    is ImportProgress.ImportingReceipts -> BackupStep(progress, R.string.status_importing_receipts)
    is ImportProgress.ImportingIncome -> BackupStep(progress, R.string.status_importing_income)
    is ImportProgress.ImportingBudgets -> BackupStep(progress, R.string.status_importing_budgets)
    is ImportProgress.ImportingRecurring -> BackupStep(progress, R.string.status_importing_recurring)
    is ImportProgress.Finalizing -> BackupStep(progress, R.string.status_finalizing)
    is ImportProgress.Success, is ImportProgress.Error, ImportProgress.Idle, ImportProgress.Cancelled -> null
}

@StringRes
internal fun BackupProblem.exportText(): Int = when (this) {
    BackupProblem.NO_SPACE -> R.string.error_export_no_space
    BackupProblem.TOO_LARGE -> R.string.error_export_too_large
    else -> R.string.error_export_other
}

@StringRes
internal fun BackupProblem.importText(): Int = when (this) {
    BackupProblem.NOT_A_BACKUP -> R.string.error_import_not_a_backup
    BackupProblem.TOO_LARGE -> R.string.error_import_too_large
    BackupProblem.NOT_ENOUGH_MEMORY -> R.string.error_import_memory
    BackupProblem.CANNOT_OPEN -> R.string.error_import_cannot_open
    BackupProblem.NO_SPACE, BackupProblem.OTHER -> R.string.error_import_other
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
        FailedDialog(
            stringResource(R.string.title_export_failed), stringResource(state.problem.exportText()), onRetry, onClose
        )
    }
}

@Composable
internal fun ImportDialogs(state: ImportProgress, onRetry: () -> Unit, onCancel: () -> Unit, onClose: () -> Unit) {
    state.step()?.let { ProgressDialog(stringResource(R.string.title_importing_data), it, onCancel) }
    if (state is ImportProgress.Success) {
        DoneDialog(stringResource(R.string.title_import_success), restored(state.recordCounts), onClose)
    }
    if (state is ImportProgress.Error) {
        FailedDialog(
            stringResource(R.string.title_import_failed), stringResource(state.problem.importText()), onRetry, onClose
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
