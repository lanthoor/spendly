package dev.lanthoor.spendly.workers

import android.util.Log
import dev.lanthoor.spendly.di.ApplicationScope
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
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "BackupRunner"

/**
 * Runs a backup or a restore, one at a time, for as long as the app lives rather than a screen.
 */
@Singleton
class BackupRunner @Inject constructor(
    private val repository: ExportImportRepository,
    private val enrichSmsTransactionsUseCase: EnrichSmsTransactionsUseCase,
    private val phone: BackupPhone,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    private val _exportProgress = MutableStateFlow<ExportProgress>(ExportProgress.Idle)
    val exportProgress: StateFlow<ExportProgress> = _exportProgress.asStateFlow()

    private val _importProgress = MutableStateFlow<ImportProgress>(ImportProgress.Idle)
    val importProgress: StateFlow<ImportProgress> = _importProgress.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _restoreToConfirm = MutableStateFlow<PendingRestore?>(null)
    val restoreToConfirm: StateFlow<PendingRestore?> = _restoreToConfirm.asStateFlow()

    private var job: Job? = null

    /** The run that may still report. A cancelled one finds that this has moved on. */
    private var current = 0
    private var runningExport: String? = null

    init {
        recover()
    }

    /** Writes all data to the file at [uri]. Does nothing while a backup or restore is running. */
    @Synchronized
    fun export(uri: String) = start(BackupNote(isExport = true, isRunning = true, uri = uri)) { run ->
        phone.keepAccess(uri)
        val result = try {
            phone.openOutput(uri)?.use { stream ->
                repository.exportAllData(stream) { progress ->
                    if (progress !is ExportProgress.Success && progress !is ExportProgress.Error) {
                        ifCurrent(run) { _exportProgress.value = progress }
                    }
                }
            } ?: ExportResult.Failure("No file to write to", BackupProblem.CANNOT_OPEN)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Export failed", e)
            ExportResult.Failure(e.message.orEmpty(), BackupProblem.CANNOT_OPEN)
        }
        val note = when (result) {
            is ExportResult.Success ->
                BackupNote(isExport = true, records = result.recordCount, bytes = result.fileSizeBytes)

            is ExportResult.Failure -> {
                // Half a backup, or an empty file, would look like one
                phone.delete(uri)
                BackupNote(isExport = true, problem = result.problem)
            }
        }
        phone.dropAccess(uri)
        finish(run, note)
    }

    /** Holds the chosen file until [confirmImport] or [dismissImport]. Nothing is read or changed. */
    fun askToImport(uri: String) {
        if (_isRunning.value) return
        scope.launch(Dispatchers.IO) { _restoreToConfirm.value = PendingRestore(uri, phone.fileName(uri)) }
    }

    @Synchronized
    fun confirmImport() {
        val chosen = _restoreToConfirm.value ?: return
        _restoreToConfirm.value = null
        import(chosen.uri)
    }

    fun dismissImport() {
        _restoreToConfirm.value = null
    }

    /** Replaces all data with what is in the file at [uri]. Does nothing while another run is going. */
    @Synchronized
    private fun import(uri: String) = start(BackupNote(isExport = false, isRunning = true)) { run ->
        val result = try {
            phone.openInput(uri)?.use { stream ->
                repository.importAllData(
                    inputStream = stream,
                    onProgress = { progress ->
                        if (progress !is ImportProgress.Success && progress !is ImportProgress.Error) {
                            ifCurrent(run) { _importProgress.value = progress }
                        }
                    },
                    onAfterImport = {
                        enrichSmsTransactionsUseCase.markImportedPendingIfMissing()
                        readDetailsLater()
                    }
                )
            } ?: ImportResult.Failure("Could not open the backup file", BackupProblem.CANNOT_OPEN)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Import failed", e)
            ImportResult.Failure(e.message.orEmpty(), BackupProblem.CANNOT_OPEN)
        }
        val note = when (result) {
            is ImportResult.Success -> BackupNote(
                isExport = false,
                recordCounts = result.recordCounts,
                receiptsNotRestored = result.receiptsNotRestored
            )

            is ImportResult.Failure -> BackupNote(isExport = false, problem = result.problem)
        }
        finish(run, note)
    }

    @Synchronized
    fun cancel() {
        if (!_isRunning.value) return
        current++
        val stopped = job
        val halfWritten = runningExport
        stopped?.cancel()
        _isRunning.value = false
        clear()
        if (halfWritten != null) {
            scope.launch(Dispatchers.IO) {
                stopped?.join()
                phone.delete(halfWritten)
                phone.dropAccess(halfWritten)
            }
        }
    }

    /** Forgets how the last run went, once it has been read. */
    @Synchronized
    fun close() {
        if (!_isRunning.value) clear()
    }

    private fun clear() {
        _exportProgress.value = ExportProgress.Idle
        _importProgress.value = ImportProgress.Idle
        phone.note = null
        phone.withdrawAnnouncement()
    }

    private fun start(note: BackupNote, work: suspend (run: Int) -> Unit) {
        if (_isRunning.value) return
        clear()
        val run = ++current
        val previous = job
        runningExport = note.uri
        if (note.isExport) {
            _exportProgress.value = ExportProgress.QueryingData()
        } else {
            _importProgress.value = ImportProgress.Parsing()
        }
        phone.note = note
        _isRunning.value = true
        phone.keepRunning()
        job = scope.launch(Dispatchers.IO) {
            previous?.join()
            work(run)
        }
    }

    @Synchronized
    private fun ifCurrent(run: Int, block: () -> Unit) {
        if (run == current) block()
    }

    private fun finish(run: Int, note: BackupNote) = ifCurrent(run) {
        phone.note = note
        show(note)
        phone.announce(note)
        _isRunning.value = false
    }

    private fun show(note: BackupNote) {
        val problem = note.problem
        if (note.isExport) {
            _exportProgress.value = if (problem == null) {
                ExportProgress.Success(note.records, note.bytes)
            } else {
                ExportProgress.Error(problem.name, problem)
            }
        } else {
            _importProgress.value = if (problem == null) {
                ImportProgress.Success(note.recordCounts, note.receiptsNotRestored)
            } else {
                ImportProgress.Error(problem.name, problem)
            }
        }
    }

    /** Shows what happened before the app was last closed, if that was not read yet. */
    private fun recover() {
        var note = phone.note ?: return
        if (note.isRunning) {
            phone.discardDraft()
            note.uri?.let {
                phone.delete(it)
                phone.dropAccess(it)
            }
            note = BackupNote(isExport = note.isExport, problem = BackupProblem.INTERRUPTED)
            phone.note = note
        }
        show(note)
    }

    /** Reading details out of messages takes long, and the restore is already saved by then. */
    private fun readDetailsLater() {
        scope.launch(Dispatchers.IO) {
            try {
                enrichSmsTransactionsUseCase.runForAllSmsTransactions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Restored, but the messages were not read for details", e)
            }
        }
    }
}
