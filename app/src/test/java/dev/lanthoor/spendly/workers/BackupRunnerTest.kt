package dev.lanthoor.spendly.workers

import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.repository.TransactionAiEnrichmentRepository
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.FakeAi
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.smsExpense
import dev.lanthoor.spendly.testing.unused
import dev.lanthoor.spendly.ui.screens.datamanagement.DataManagementViewModel
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FILE = "content://backup"

class BackupRunnerTest {

    private class FakePhone(override var note: BackupNote? = null) : BackupPhone {
        var output: () -> OutputStream? = { ByteArrayOutputStream() }
        var input: () -> InputStream? = { "{}".byteInputStream() }
        val deleted = mutableListOf<String>()
        val announced = mutableListOf<BackupNote>()
        var keptRunning = 0
        val dropped = CompletableDeferred<String>()
        val removed = CompletableDeferred<String>()
        override fun openOutput(uri: String) = output()
        override fun openInput(uri: String) = input()
        var name: String? = "march.json"
        override fun fileName(uri: String) = name
        override fun keepAccess(uri: String) = Unit
        override fun dropAccess(uri: String) {
            dropped.complete(uri)
        }
        override fun delete(uri: String) {
            deleted += uri
            removed.complete(uri)
        }
        var draftDiscarded = false
        override fun discardDraft() {
            draftDiscarded = true
        }
        override fun keepRunning() {
            keptRunning++
        }
        override fun announce(note: BackupNote) {
            announced += note
        }
        override fun withdrawAnnouncement() = Unit
    }

    private val phone = FakePhone()

    @Test
    fun `a finished backup is written down and announced`() {
        val runner = runner(exporting { ExportResult.Success(3, 10) })

        runner.export(FILE)

        runner.awaitEnd()
        assertEquals(ExportProgress.Success(3, 10), runner.exportProgress.value)
        val note = BackupNote(isExport = true, records = 3, bytes = 10)
        assertEquals(note, phone.note)
        assertEquals(listOf(note), phone.announced)
        assertEquals(1, phone.keptRunning)
        assertEquals(emptyList<String>(), phone.deleted)
    }

    @Test
    fun `a backup that fails leaves no file behind`() {
        val runner = runner(exporting { ExportResult.Failure("Full", BackupProblem.NO_SPACE) })

        runner.export(FILE)

        runner.awaitEnd()
        assertEquals(BackupProblem.NO_SPACE, (runner.exportProgress.value as ExportProgress.Error).problem)
        assertEquals(listOf(FILE), phone.deleted)
    }

    @Test
    fun `a backup file that cannot be opened is reported`() {
        for (output in listOf<() -> OutputStream?>({ null }, { throw IOException("No access") })) {
            phone.output = output
            val runner = runner(unused())

            runner.export(FILE)

            runner.awaitEnd()
            assertEquals(BackupProblem.CANNOT_OPEN, (runner.exportProgress.value as ExportProgress.Error).problem)
        }
    }

    @Test
    fun `a restore tells how many receipts were left out`() {
        val runner = runner(importing { ImportResult.Success(mapOf("receipts" to 1), 2) })

        runner.restore()

        runner.awaitEnd()
        assertEquals(ImportProgress.Success(mapOf("receipts" to 1), 2), runner.importProgress.value)
        assertEquals(2, phone.note?.receiptsNotRestored)
    }

    @Test
    fun `a restore that cannot be done says why`() {
        val runner = runner(importing { ImportResult.Failure("No", BackupProblem.TOO_LARGE) })
        runner.restore()
        runner.awaitEnd()
        assertEquals(BackupProblem.TOO_LARGE, (runner.importProgress.value as ImportProgress.Error).problem)

        for (input in listOf<() -> InputStream?>({ null }, { throw IOException("Gone") })) {
            phone.input = input
            runner.restore()
            runner.awaitEnd()
            assertEquals(BackupProblem.CANNOT_OPEN, (runner.importProgress.value as ImportProgress.Error).problem)
        }
    }

    @Test
    fun `only one backup or restore runs at a time`() {
        var runs = 0
        val runner = runner(object : ExportImportRepository by unused() {
            override suspend fun exportAllData(
                outputStream: OutputStream?,
                password: CharArray?,
                onProgress: (ExportProgress) -> Unit
            ): ExportResult {
                runs++
                onProgress(ExportProgress.Writing())
                awaitCancellation()
            }
        })
        runner.export(FILE)
        runner.exportProgress.await { it is ExportProgress.Writing }

        runner.export("content://other")
        runner.askToImport(FILE)
        runner.close()

        assertEquals(1, runs)
        assertNull("Nothing is asked while a backup runs", runner.restoreToConfirm.value)
        assertEquals(ExportProgress.Writing(), runner.exportProgress.value)
        assertEquals(ImportProgress.Idle, runner.importProgress.value)

        runner.cancel()

        runBlocking { withTimeout(5_000) { phone.dropped.await() } }
        assertEquals(listOf(FILE), phone.deleted)
        assertEquals(ExportProgress.Idle, runner.exportProgress.value)
        assertNull(phone.note)
        assertEquals(emptyList<BackupNote>(), phone.announced)
    }

    @Test
    fun `a backup the app was closed in the middle of is removed and reported`() {
        phone.note = BackupNote(isExport = true, isRunning = true, uri = FILE)

        val runner = runner(unused())

        assertEquals(listOf(FILE), phone.deleted)
        assertEquals(true, phone.draftDiscarded)
        assertEquals(BackupProblem.INTERRUPTED, (runner.exportProgress.value as ExportProgress.Error).problem)
        assertEquals(false, phone.note?.isRunning)
    }

    @Test
    fun `a restore the app was closed in the middle of is reported until it is read`() {
        phone.note = BackupNote(isExport = false, isRunning = true)

        val runner = runner(unused())

        assertEquals(BackupProblem.INTERRUPTED, (runner.importProgress.value as ImportProgress.Error).problem)
        runner.close()
        assertEquals(ImportProgress.Idle, runner.importProgress.value)
        assertNull(phone.note)
    }

    @Test
    fun `a result that was not read is shown again after a restart`() {
        phone.note = BackupNote(isExport = false, recordCounts = mapOf("expenses" to 2), receiptsNotRestored = 1)

        val runner = runner(unused())

        assertEquals(ImportProgress.Success(mapOf("expenses" to 2), 1), runner.importProgress.value)
        assertEquals(emptyList<String>(), phone.deleted)
    }

    @Test
    fun `a restore is reported without waiting for message details`() {
        val expenses = FakeExpenses(smsExpense(1))
        val pending = mutableListOf<Long>()
        val details = object : TransactionAiEnrichmentRepository by unused() {
            override suspend fun getByTransaction(transactionType: TransactionType, transactionId: Long) = null
            override suspend fun upsertPending(
                transactionType: TransactionType,
                transactionId: Long,
                promptVersion: Int
            ) {
                pending += transactionId
            }
        }
        val runner = BackupRunner(
            object : ExportImportRepository by unused() {
                override suspend fun isProtected(inputStream: InputStream) = false

                override suspend fun importAllData(
                    inputStream: InputStream,
                    onProgress: (ImportProgress) -> Unit,
                    password: CharArray?,
                    onAfterImport: (suspend () -> Unit)?
                ): ImportResult {
                    onAfterImport?.invoke()
                    onProgress(ImportProgress.Finalizing())
                    return ImportResult.Success(mapOf("expenses" to 1))
                }
            },
            EnrichSmsTransactionsUseCase(
                FakeCategories(), expenses, FakeIncomes(), FakePreferences(), details, FakeAi(), AiEnrichmentEngine()
            ),
            phone,
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

        runner.restore()

        runner.awaitEnd()
        assertEquals("SMS transactions wait for AI details", listOf(1L), pending.distinct())
    }

    @Test
    fun `a cancelled restore stops and shows nothing`() {
        val runner = runner(object : ExportImportRepository by unused() {
            override suspend fun isProtected(inputStream: InputStream) = false

            override suspend fun importAllData(
                inputStream: InputStream,
                onProgress: (ImportProgress) -> Unit,
                password: CharArray?,
                onAfterImport: (suspend () -> Unit)?
            ): ImportResult {
                onProgress(ImportProgress.ClearingData())
                awaitCancellation()
            }
        })
        runner.cancel()
        runner.restore()
        runner.importProgress.await { it is ImportProgress.ClearingData }

        runner.cancel()

        assertEquals(false, runner.isRunning.value)
        assertEquals(ImportProgress.Idle, runner.importProgress.value)
        assertNull(phone.note)
        assertEquals(emptyList<String>(), phone.deleted)
    }

    @Test
    fun `message details that cannot be read do not fail the restore`() {
        val runner = BackupRunner(
            object : ExportImportRepository by unused() {
                override suspend fun isProtected(inputStream: InputStream) = false

                override suspend fun importAllData(
                    inputStream: InputStream,
                    onProgress: (ImportProgress) -> Unit,
                    password: CharArray?,
                    onAfterImport: (suspend () -> Unit)?
                ): ImportResult {
                    onAfterImport?.invoke()
                    return ImportResult.Success(emptyMap())
                }
            },
            EnrichSmsTransactionsUseCase(
                FakeCategories(), FakeExpenses(), FakeIncomes(), FakePreferences(), unused(), unused(),
                AiEnrichmentEngine()
            ),
            phone,
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

        runner.restore()

        runner.awaitEnd()
        assertEquals(ImportProgress.Success(emptyMap()), runner.importProgress.value)
    }

    @Test
    fun `choosing a file changes nothing until it is confirmed`() {
        var opened = 0
        phone.input = { opened++; "{}".byteInputStream() }
        val runner = runner(importing { ImportResult.Success(emptyMap()) })

        runner.askToImport(FILE)

        assertEquals(PendingRestore(FILE, "march.json"), runner.restoreToConfirm.await { it != null })
        assertEquals(ImportProgress.Idle, runner.importProgress.value)
        assertEquals(false, runner.isRunning.value)
        assertEquals(0, phone.keptRunning)

        runner.dismissImport()
        runner.confirmImport()

        assertEquals(null, runner.restoreToConfirm.value)
        assertEquals(ImportProgress.Idle, runner.importProgress.value)
        assertEquals("Only looked at, to see whether it needs a password", 1, opened)
    }

    @Test
    fun `a yes restores once, however often it is tapped`() {
        phone.name = null
        val runner = runner(importing { ImportResult.Success(emptyMap()) })
        runner.askToImport(FILE)
        assertEquals(PendingRestore(FILE, null), runner.restoreToConfirm.await { it != null })

        runner.confirmImport()
        runner.confirmImport()

        runner.importProgress.await { it is ImportProgress.Success }
        assertEquals(1, phone.keptRunning)
        assertEquals(null, runner.restoreToConfirm.value)
    }

    @Test
    fun `the screens see and steer the same run`() {
        val viewModel = DataManagementViewModel(runner(exporting { ExportResult.Success(1, 2) }))

        viewModel.exportData(FILE, isProtected = false)
        viewModel.exportProgress.await { it is ExportProgress.Success }
        viewModel.cancel()
        viewModel.close()

        assertEquals(ExportProgress.Idle, viewModel.exportProgress.value)
        assertEquals(ImportProgress.Idle, viewModel.importProgress.value)

        val restoring = DataManagementViewModel(runner(importing { ImportResult.Success(emptyMap()) }))
        restoring.askToImport(FILE)
        restoring.restoreToConfirm.await { it != null }
        restoring.dismissImport()
        assertNull(restoring.restoreToConfirm.value)
        restoring.askToImport(FILE)
        restoring.restoreToConfirm.await { it != null }
        restoring.confirmImport()
        restoring.importProgress.await { it is ImportProgress.Success }
    }

    @Test
    fun `a protected backup is restored once its password is right, and not before`() {
        phone.input = { "locked".byteInputStream() }
        var used: String? = null
        var given: CharArray? = null
        val runner = runner(locked { password -> given = password; used = String(password) })
        runner.askToImport(FILE)
        assertTrue(runner.restoreToConfirm.await { it != null }!!.isProtected)

        runner.confirmImport()
        runner.confirmImport(CharArray(0))
        assertEquals(false, runner.restoreToConfirm.value?.isChecking)

        val wrong = "wrong".toCharArray()
        runner.confirmImport(wrong)
        runner.restoreToConfirm.await { it?.isWrongPassword == true }
        assertEquals(0, phone.keptRunning)
        assertArrayEquals(CharArray(5), wrong)

        runner.confirmImport("secret".toCharArray())
        runner.importProgress.await { it is ImportProgress.Success }
        runner.isRunning.await { !it }

        assertEquals("secret", used)
        assertArrayEquals("The password is wiped", CharArray(6), given)
        assertNull(runner.restoreToConfirm.value)
    }

    @Test
    fun `a file that fails while the password is tried is left to the restore to explain`() {
        var reads = 0
        phone.input = { if (++reads == 1) "locked".byteInputStream() else throw IOException("Gone") }
        val runner = runner(locked { })
        runner.askToImport(FILE)
        runner.restoreToConfirm.await { it != null }

        runner.confirmImport("secret".toCharArray())

        val failed = runner.importProgress.await { it is ImportProgress.Error } as ImportProgress.Error
        assertEquals(BackupProblem.CANNOT_OPEN, failed.problem)
    }

    @Test
    fun `a password is passed to the backup and wiped, and never written down`() {
        var used: String? = null
        val runner = runner(object : ExportImportRepository by unused() {
            override suspend fun exportAllData(
                outputStream: OutputStream?,
                password: CharArray?,
                onProgress: (ExportProgress) -> Unit
            ): ExportResult {
                used = password?.let { String(it) }
                return ExportResult.Success(1, 2)
            }
        })
        val password = "secret".toCharArray()

        runner.export(FILE, password)
        runner.exportProgress.await { it is ExportProgress.Success }

        assertEquals("secret", used)
        assertArrayEquals(CharArray(6), password)
        assertFalse(phone.note.toString().contains("secret"))
    }

    @Test
    fun `no open backup is made where a password was asked for and is gone`() {
        val viewModel = DataManagementViewModel(runner(unused()))

        assertFalse(viewModel.exportData(FILE, isProtected = true))

        assertEquals(FILE, runBlocking { withTimeout(5_000) { phone.removed.await() } })
        assertEquals(ExportProgress.Idle, viewModel.exportProgress.value)
    }

    private fun locked(onRestore: (CharArray) -> Unit) = object : ExportImportRepository by unused() {
        override suspend fun isProtected(inputStream: InputStream) = true

        override suspend fun opensWith(inputStream: InputStream, password: CharArray) =
            String(password) == "secret"

        override suspend fun importAllData(
            inputStream: InputStream,
            onProgress: (ImportProgress) -> Unit,
            password: CharArray?,
            onAfterImport: (suspend () -> Unit)?
        ): ImportResult {
            onRestore(password!!)
            return ImportResult.Success(emptyMap())
        }
    }

    private fun BackupRunner.restore(uri: String = FILE) {
        askToImport(uri)
        restoreToConfirm.await { it != null }
        confirmImport()
    }

    private fun runner(repository: ExportImportRepository) = BackupRunner(
        repository,
        EnrichSmsTransactionsUseCase(
            unused(), unused(), unused(), unused(), unused(), unused(), AiEnrichmentEngine()
        ),
        phone,
        CoroutineScope(SupervisorJob())
    )

    private fun exporting(result: () -> ExportResult) = object : ExportImportRepository by unused() {
        override suspend fun exportAllData(
            outputStream: OutputStream?,
            password: CharArray?,
            onProgress: (ExportProgress) -> Unit
        ): ExportResult {
            onProgress(ExportProgress.Writing())
            // The repository's own endings are passed over, so the runner has the last word
            onProgress(ExportProgress.Error("early"))
            onProgress(ExportProgress.Success(0, 0))
            return result()
        }
    }

    private fun importing(result: () -> ImportResult) = object : ExportImportRepository by unused() {
        override suspend fun isProtected(inputStream: InputStream) = false

        override suspend fun importAllData(
            inputStream: InputStream,
            onProgress: (ImportProgress) -> Unit,
            password: CharArray?,
            onAfterImport: (suspend () -> Unit)?
        ): ImportResult {
            onProgress(ImportProgress.Parsing())
            onProgress(ImportProgress.Error("early"))
            onProgress(ImportProgress.Success(emptyMap()))
            return result()
        }
    }

    private fun BackupRunner.awaitEnd() = isRunning.await { !it }

    private fun <T> kotlinx.coroutines.flow.StateFlow<T>.await(matches: (T) -> Boolean): T =
        runBlocking { withTimeout(5_000) { first(matches) } }
}
