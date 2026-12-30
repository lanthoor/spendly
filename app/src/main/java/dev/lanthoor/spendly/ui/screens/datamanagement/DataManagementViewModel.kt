package dev.lanthoor.spendly.ui.screens.datamanagement

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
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

    // Typed passwords are held here, in memory only: they outlive a turn of the phone, and are
    // never part of the state that Android saves
    val exportPassword = TextFieldState()
    val repeatedPassword = TextFieldState()
    val importPassword = TextFieldState()

    /**
     * Writes a backup to the file at [uri]. Where it was to be protected and the password is gone,
     * as after Android has ended the app behind the file chooser, nothing is written and the answer
     * is false: an unprotected backup is never made in its place.
     */
    fun exportData(uri: String, isProtected: Boolean): Boolean {
        if (isProtected && exportPassword.text.isEmpty()) {
            runner.discard(uri)
            return false
        }
        runner.export(uri, if (isProtected) exportPassword.takeText() else null)
        forgetExportPassword()
        return true
    }

    fun forgetExportPassword() {
        exportPassword.clearText()
        repeatedPassword.clearText()
    }

    val restoreToConfirm = runner.restoreToConfirm

    fun askToImport(uri: String) {
        importPassword.clearText()
        runner.askToImport(uri)
    }

    fun confirmImport() = runner.confirmImport(importPassword.text.takeIf { it.isNotEmpty() }?.toChars())

    fun dismissImport() {
        importPassword.clearText()
        runner.dismissImport()
    }

    fun cancel() = runner.cancel()

    /** Closes the popup that shows how it went. */
    fun close() = runner.close()

    private fun CharSequence.toChars() = CharArray(length) { this[it] }

    private fun TextFieldState.takeText() = text.toChars().also { clearText() }
}
