package dev.lanthoor.spendly.ui.screens.datamanagement

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.test.espresso.Espresso
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.lanthoor.spendly.workers.BackupNote
import dev.lanthoor.spendly.workers.BackupPhone
import dev.lanthoor.spendly.workers.BackupRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ExportResult
import dev.lanthoor.spendly.domain.repository.ImportProgress
import dev.lanthoor.spendly.domain.repository.ImportResult
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.FakeAi
import dev.lanthoor.spendly.testing.FakeAiDetails
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.unused
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.io.InputStream
import java.io.OutputStream

class DataManagementScreenTest : ScreenTest() {
    private val backup by lazy { File(folder.root, "backup.json") }
    private var notRestored = 0
    private var restores = 0

    /** Writes and reads a one-line file in place of a real backup. */
    private val repository = object : ExportImportRepository by unused() {
        override suspend fun exportAllData(
            outputStream: OutputStream?,
            password: CharArray?,
            onProgress: (ExportProgress) -> Unit
        ): ExportResult {
            val content = password?.let { locked + String(it) } ?: "backup"
            outputStream!!.use { it.write(content.toByteArray()) }
            onProgress(ExportProgress.Success(recordCount = 3, fileSizeBytes = 6))
            return ExportResult.Success(3, 6)
        }

        override suspend fun isProtected(inputStream: InputStream) =
            inputStream.reader().use { it.readText() }.startsWith(locked)

        override suspend fun opensWith(inputStream: InputStream, password: CharArray) =
            inputStream.reader().use { it.readText() } == locked + String(password)


        override suspend fun importAllData(
            inputStream: InputStream,
            onProgress: (ImportProgress) -> Unit,
            password: CharArray?,
            onAfterImport: (suspend () -> Unit)?
        ): ImportResult {
            restores++
            val expected = password?.let { locked + String(it) } ?: "backup"
            if (inputStream.reader().use { it.readText() } != expected) {
                return ImportResult.Failure("No backup", BackupProblem.NOT_A_BACKUP)
            }
            val counts = mapOf("expenses" to 2, "income" to 1, "receipts" to 1)
            onProgress(ImportProgress.Success(counts, notRestored))
            return ImportResult.Success(counts, notRestored)
        }
    }

    private val locked = "locked:"

    private fun open() {
        phone.pickedFile = Uri.fromFile(backup)
        val runner = BackupRunner(
            repository,
            EnrichSmsTransactionsUseCase(
                FakeCategories(), FakeExpenses(), FakeIncomes(), FakePreferences(), FakeAiDetails(), FakeAi(),
                AiEnrichmentEngine()
            ),
            FilesOnly(),
            CoroutineScope(SupervisorJob())
        )
        // As in the app, where the screen and the popups above it each have their own
        val screen = DataManagementViewModel(runner)
        val popups = DataManagementViewModel(runner)
        show {
            DataManagementScreen({}, screen)
            BackupDialogHost(popups)
        }
    }

    /** Reads and writes the chosen files, and leaves the app's own services and notifications alone. */
    private inner class FilesOnly : BackupPhone {
        override var note: BackupNote? = null
        override fun openOutput(uri: String) = app.contentResolver.openOutputStream(Uri.parse(uri))
        override fun openInput(uri: String) = app.contentResolver.openInputStream(Uri.parse(uri))
        // Not the last path segment, which is the whole path when the tests run on Windows
        override fun fileName(uri: String) = Uri.parse(uri).path?.let { File(it).name }
        override fun keepAccess(uri: String) = Unit
        override fun dropAccess(uri: String) = Unit
        override fun delete(uri: String) = Unit
        override fun keepRunning() = Unit
        override fun discardDraft() = Unit
        override fun announce(note: BackupNote) = Unit
        override fun withdrawAnnouncement() = Unit
    }

    private fun restored(expenses: Int, incomes: Int, receipts: Int, budgets: Int) = text(
        R.string.msg_import_finished,
        plural(R.plurals.expense_count, expenses, expenses),
        plural(R.plurals.income_entry_count, incomes, incomes),
        plural(R.plurals.receipt_count, receipts, receipts),
        plural(R.plurals.budget_count, budgets, budgets)
    )

    private fun restore() {
        tap(text(R.string.button_import_json))
        tap(text(R.string.button_replace))
    }

    @Test
    fun cancelOrBack_leavesTheDataAsItIs() {
        backup.writeText("backup")
        open()
        val question = text(R.string.msg_confirm_restore, "backup.json")

        tap(text(R.string.button_import_json))
        sees(text(R.string.title_confirm_restore), question)
        tap(text(R.string.button_cancel))
        doesNotSee(text(R.string.title_confirm_restore))

        tap(text(R.string.button_import_json))
        sees(question)
        Espresso.pressBack()
        doesNotSee(text(R.string.title_confirm_restore), text(R.string.title_import_success))
        assertEquals(0, restores)
    }

    @Test
    fun aBackup_isSavedAndRestored() {
        open()
        sees(text(R.string.title_import_warning), text(R.string.desc_import_warning))
        sees(text(R.string.desc_export_data))
        tap(text(R.string.button_export_json))
        sees(text(R.string.title_export_options), text(R.string.msg_export_password))
        tap(text(R.string.button_choose_file))
        sees(text(R.string.title_export_success))
        sees(plural(R.plurals.msg_export_finished, 3, 3, Formatter.formatShortFileSize(app, 6)))
        tap(text(R.string.button_ok))
        doesNotSee(text(R.string.title_export_success))
        assertEquals("backup", backup.readText())

        restore()
        sees(text(R.string.title_import_success), restored(2, 1, 1, 0))
        tap(text(R.string.button_ok))
        doesNotSee(text(R.string.title_import_success))
    }

    @Test
    fun receiptsThatCouldNotBeRestored_areCounted() {
        notRestored = 2
        backup.writeText("backup")
        open()

        restore()

        val warning = plural(R.plurals.msg_receipts_not_restored, 2, 2)
        sees(text(R.string.title_import_success), restored(2, 1, 1, 0) + "\n\n" + warning)
        tap(text(R.string.button_ok))
        doesNotSee(text(R.string.title_import_success))
    }

    @Test
    fun aWrongFile_isRefusedAndAnotherCanBeChosen() {
        backup.writeText("holiday photos")
        open()
        restore()
        sees(text(R.string.title_import_failed), text(R.string.error_import_not_a_backup))
        backup.writeText("backup")
        tap(text(R.string.button_try_again))
        tap(text(R.string.button_replace))
        sees(text(R.string.title_import_success))
    }

    @Test
    fun aFileThatCannotBeOpened_isExplained() {
        open()
        restore()
        sees(text(R.string.error_import_cannot_open))
        tap(text(R.string.button_close))
        doesNotSee(text(R.string.title_import_failed))
        assertEquals("The file was chosen once", 1, phone.asked.size)
    }

    @Test
    fun aPassword_hasToBeTypedTwiceAndIsAskedForOnRestore() {
        open()
        tap(text(R.string.button_export_json))
        type(text(R.string.label_password_optional), "secret")
        type(text(R.string.label_repeat_password), "secre")
        sees(text(R.string.error_passwords_differ))
        button(text(R.string.button_choose_file)).assertIsNotEnabled()
        type(text(R.string.label_repeat_password), "secret")
        tap(text(R.string.button_choose_file))
        sees(text(R.string.title_export_success))
        tap(text(R.string.button_ok))
        assertEquals("locked:secret", backup.readText())

        tap(text(R.string.button_import_json))
        button(text(R.string.button_replace)).assertIsNotEnabled()
        type(text(R.string.label_backup_password), "Secret")
        tap(text(R.string.button_replace))
        sees(text(R.string.error_wrong_password))
        assertEquals(0, restores)

        // A hidden password is not handed to screen readers
        assertFieldSpeaks(text(R.string.label_backup_password), "\u2022".repeat(6))
        tap(text(R.string.action_show_password))
        assertFieldSpeaks(text(R.string.label_backup_password), "Secret")
        tap(text(R.string.action_hide_password))
        type(text(R.string.label_backup_password), "secret")
        tap(text(R.string.button_replace))
        sees(text(R.string.title_import_success))
        assertEquals(1, restores)
    }

    @Test
    fun theRestorePassword_isGoneOnceTheQuestionIs() {
        backup.writeText("locked:secret")
        open()

        for (answer in listOf(R.string.button_cancel, R.string.button_replace)) {
            tap(text(R.string.button_import_json))
            button(text(R.string.button_replace)).assertIsNotEnabled()
            type(text(R.string.label_backup_password), "secret")
            tap(text(answer))
        }
        sees(text(R.string.title_import_success))
        tap(text(R.string.button_ok))

        tap(text(R.string.button_import_json))
        button(text(R.string.button_replace)).assertIsNotEnabled()
    }

    @Test
    fun thePasswordScreen_canBeLeft() {
        open()
        tap(text(R.string.button_export_json))
        type(text(R.string.label_password_optional), "secret")
        tap(text(R.string.button_cancel))
        doesNotSee(text(R.string.title_export_options))

        tap(text(R.string.button_export_json))
        Espresso.pressBack()
        doesNotSee(text(R.string.title_export_options))
        assertEquals("Nothing was chosen", 0, phone.asked.size)
    }

    @Test
    fun goingBackFromTheFilePicker_doesNothing() {
        open()
        phone.pickedFile = null
        tap(text(R.string.button_export_json))
        tap(text(R.string.button_choose_file))
        tap(text(R.string.button_import_json))
        doesNotSee(text(R.string.title_confirm_restore))
        doesNotSee(text(R.string.title_exporting_data), text(R.string.title_importing_data))
        doesNotSee(text(R.string.title_export_failed), text(R.string.title_import_failed))
        assertEquals(2, phone.asked.size)
    }

    @Test
    fun anExport_showsEveryStepAndCanBeCancelled() {
        var state by mutableStateOf<ExportProgress>(ExportProgress.QueryingData())
        var cancelled = 0
        show { ExportDialogs(state, onRetry = {}, onCancel = { cancelled++ }, onClose = {}) }
        sees(text(R.string.title_exporting_data), text(R.string.status_querying_data), text(R.string.percent, 10))
        state = ExportProgress.ProcessingReceipts(1, 2)
        sees(text(R.string.status_processing_receipts), text(R.string.percent, 52))
        state = ExportProgress.Writing()
        sees(text(R.string.status_writing_file), text(R.string.percent, 95))
        tap(text(R.string.button_cancel))
        assertEquals(1, cancelled)

        state = ExportProgress.Error("Full", BackupProblem.NO_SPACE)
        sees(text(R.string.title_export_failed), text(R.string.error_export_no_space))
        doesNotSee(text(R.string.title_exporting_data))
    }

    @Test
    fun anImport_showsEveryStepAndCanBeCancelled() {
        var state by mutableStateOf<ImportProgress>(ImportProgress.ImportingExpenses(1, 3))
        var cancelled = 0
        show { ImportDialogs(state, onRetry = {}, onCancel = { cancelled++ }, onClose = {}) }
        sees(text(R.string.title_importing_data), text(R.string.status_importing_expenses), text(R.string.percent, 40))
        state = ImportProgress.ImportingRecurring()
        sees(text(R.string.status_importing_recurring), text(R.string.percent, 92))
        tap(text(R.string.button_cancel))
        assertEquals(1, cancelled)
    }
}
