package dev.lanthoor.spendly.ui.screens.datamanagement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

/**
 * ViewModel for Data Management screen
 * Handles export/import operations with progress tracking and cancellation support
 */
@HiltViewModel
class DataManagementViewModel @Inject constructor(
    private val repository: ExportImportRepository,
    private val enrichSmsTransactionsUseCase: EnrichSmsTransactionsUseCase
) : ViewModel() {

    private val _exportProgress = MutableStateFlow<ExportProgress>(ExportProgress.Idle)
    val exportProgress: StateFlow<ExportProgress> = _exportProgress.asStateFlow()

    private val _importProgress = MutableStateFlow<ImportProgress>(ImportProgress.Idle)
    val importProgress: StateFlow<ImportProgress> = _importProgress.asStateFlow()

    private var exportJob: Job? = null
    private var importJob: Job? = null

    /**
     * Export all app data to JSON
     *
     * @param outputStream The stream to write JSON data to (from SAF)
     */
    fun exportData(outputStream: OutputStream?) {
        if (outputStream == null) {
            _exportProgress.value = ExportProgress.Error("Output stream is null")
            return
        }

        // Cancel any existing export job
        exportJob?.cancel()

        exportJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _exportProgress.value = ExportProgress.Idle
                val result = repository.exportAllData(outputStream) { progress ->
                    _exportProgress.value = progress
                }
                if (result is ExportResult.Failure) {
                    _exportProgress.value = ExportProgress.Error(result.message)
                }
            } catch (e: CancellationException) {
                _exportProgress.value = ExportProgress.Cancelled
                throw e // Re-throw to allow coroutine cancellation to propagate
            } catch (e: Exception) {
                _exportProgress.value = ExportProgress.Error(e.message ?: "Unknown error")
            }
        }
    }

    /**
     * Import all app data from JSON
     *
     * @param openStream Opens the backup file to read; called on a background thread
     */
    fun importData(openStream: () -> InputStream?) {
        // Cancel any existing import job
        importJob?.cancel()

        importJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _importProgress.value = ImportProgress.Idle
                val inputStream = openStream()
                if (inputStream == null) {
                    _importProgress.value = ImportProgress.Error("Could not open the backup file")
                    return@launch
                }
                val result = repository.importAllData(
                    inputStream = inputStream,
                    onProgress = { progress ->
                        _importProgress.value = progress
                    },
                    onAfterImport = {
                        enrichSmsTransactionsUseCase.markImportedPendingIfMissing()
                        enrichSmsTransactionsUseCase.runForAllSmsTransactions()
                    }
                )
                if (result is ImportResult.Failure) {
                    _importProgress.value = ImportProgress.Error(result.message)
                }
            } catch (e: CancellationException) {
                _importProgress.value = ImportProgress.Cancelled
                throw e // Re-throw to allow coroutine cancellation to propagate
            } catch (e: Exception) {
                _importProgress.value = ImportProgress.Error(e.message ?: "Unknown error")
            }
        }
    }

    /**
     * Cancel ongoing export operation
     */
    fun cancelExport() {
        exportJob?.cancel()
        _exportProgress.value = ExportProgress.Cancelled
    }

    /**
     * Cancel ongoing import operation
     */
    fun cancelImport() {
        importJob?.cancel()
        _importProgress.value = ImportProgress.Cancelled
    }

    /**
     * Reset export state to idle
     */
    fun resetExportState() {
        _exportProgress.value = ExportProgress.Idle
    }

    /**
     * Reset import state to idle
     */
    fun resetImportState() {
        _importProgress.value = ImportProgress.Idle
    }
}
