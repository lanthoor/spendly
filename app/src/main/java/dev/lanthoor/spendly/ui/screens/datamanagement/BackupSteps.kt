package dev.lanthoor.spendly.ui.screens.datamanagement

import androidx.annotation.StringRes
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ImportProgress

/** How far along the work is, and what is being done. */
internal data class BackupStep(val percent: Int, @param:StringRes val text: Int)

internal fun ExportProgress.step(): BackupStep? = when (this) {
    is ExportProgress.QueryingData -> BackupStep(progress, R.string.status_querying_data)
    is ExportProgress.ProcessingReceipts -> BackupStep(progress, R.string.status_processing_receipts)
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
    BackupProblem.NOT_ENOUGH_MEMORY -> R.string.error_export_memory
    BackupProblem.INTERRUPTED -> R.string.error_export_interrupted
    else -> R.string.error_export_other
}

@StringRes
internal fun BackupProblem.importText(): Int = when (this) {
    BackupProblem.NOT_A_BACKUP -> R.string.error_import_not_a_backup
    BackupProblem.TOO_LARGE -> R.string.error_import_too_large
    BackupProblem.NOT_ENOUGH_MEMORY -> R.string.error_import_memory
    BackupProblem.CANNOT_OPEN -> R.string.error_import_cannot_open
    BackupProblem.INTERRUPTED -> R.string.error_import_interrupted
    BackupProblem.WRONG_PASSWORD -> R.string.error_import_wrong_password
    BackupProblem.NO_SPACE, BackupProblem.OTHER -> R.string.error_import_other
}
