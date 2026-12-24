package dev.lanthoor.spendly.ui.screens.datamanagement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

/** Saves everything to a file and restores it, one at a time. */
@HiltViewModel
class DataManagementViewModel @Inject constructor(
    private val repository: ExportImportRepository,
    private val enrichSmsTransactionsUseCase: EnrichSmsTransactionsUseCase
) : ViewModel() {
    private val _exportProgress = MutableStateFlow<ExportProgress>(ExportProgress.Idle)
    val exportProgress: StateFlow<ExportProgress> = _exportProgress.asStateFlow()

    private val _importProgress = MutableStateFlow<ImportProgress>(ImportProgress.Idle)
    val importProgress: StateFlow<ImportProgress> = _importProgress.asStateFlow()

    private var job: Job? = null

    /** Writes all data to a file. [openStream] is called on a background thread. */
    fun exportData(openStream: () -> OutputStream?) = start(
        onError = { _exportProgress.value = ExportProgress.Error(it.message.orEmpty(), BackupProblem.CANNOT_OPEN) }
    ) {
        _exportProgress.value = ExportProgress.QueryingData()
        val stream = openStream()
        if (stream == null) {
            _exportProgress.value = ExportProgress.Error("No file to write to", BackupProblem.CANNOT_OPEN)
            return@start
        }
        val result = repository.exportAllData(stream) { if (isActive) _exportProgress.value = it }
        if (result is ExportResult.Failure) {
            _exportProgress.value = ExportProgress.Error(result.message, result.problem)
        }
    }

    /** Replaces all data with what is in a file. [openStream] is called on a background thread. */
    fun importData(openStream: () -> InputStream?) = start(
        onError = { _importProgress.value = ImportProgress.Error(it.message.orEmpty(), BackupProblem.CANNOT_OPEN) }
    ) {
        _importProgress.value = ImportProgress.Parsing()
        val stream = openStream()
        if (stream == null) {
            _importProgress.value =
                ImportProgress.Error("Could not open the backup file", BackupProblem.CANNOT_OPEN)
            return@start
        }
        val result = repository.importAllData(
            inputStream = stream,
            onProgress = { if (isActive) _importProgress.value = it },
            onAfterImport = {
                enrichSmsTransactionsUseCase.markImportedPendingIfMissing()
                enrichSmsTransactionsUseCase.runForAllSmsTransactions()
            }
        )
        if (result is ImportResult.Failure) {
            _importProgress.value = ImportProgress.Error(result.message, result.problem)
        }
    }

    private fun start(onError: (Exception) -> Unit, work: suspend CoroutineScope.() -> Unit) {
        job?.cancel()
        job = viewModelScope.launch(Dispatchers.IO) {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        close()
    }

    /** Closes the popup that shows how it went. */
    fun close() {
        _exportProgress.value = ExportProgress.Idle
        _importProgress.value = ImportProgress.Idle
    }
}
