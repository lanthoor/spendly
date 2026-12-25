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

    fun importData(uri: String) = runner.import(uri)

    fun cancel() = runner.cancel()

    /** Closes the popup that shows how it went. */
    fun close() = runner.close()
}
