package dev.lanthoor.spendly.ui.screens.datamanagement

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.workers.BackupRunner
import javax.inject.Inject

/** What the screens see of [BackupRunner], which does the work and outlives them. */
@HiltViewModel
class DataManagementViewModel @Inject constructor(
    private val runner: BackupRunner
) : ViewModel() {
    val exportProgress = runner.exportProgress
    val importProgress = runner.importProgress

    fun exportData(uri: String) = runner.export(uri)

    val restoreToConfirm = runner.restoreToConfirm

    fun askToImport(uri: String) = runner.askToImport(uri)

    fun confirmImport() = runner.confirmImport()

    fun dismissImport() = runner.dismissImport()

    fun cancel() = runner.cancel()

    /** Closes the popup that shows how it went. */
    fun close() = runner.close()
}
