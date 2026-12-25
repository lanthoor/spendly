package dev.lanthoor.spendly.workers

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.testing.unused
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * What can be checked without a phone: Android's own classes do nothing here. The rest is covered on
 * the emulator.
 */
class AndroidBackupPhoneTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val phone by lazy {
        AndroidBackupPhone(object : ContextWrapper(null) {
            override fun getNoBackupFilesDir(): File = folder.root
            override fun getCacheDir(): File = folder.root
            override fun getContentResolver(): ContentResolver = object : ContentResolver(null) {}
            override fun getResources(): Resources? = null
        })
    }

    @Test
    fun `the note is kept until it is cleared`() {
        val note = BackupNote(
            isExport = false, problem = BackupProblem.INTERRUPTED, recordCounts = mapOf("expenses" to 1)
        )

        phone.note = note
        assertEquals(note, phone.note)

        phone.note = null
        assertNull(phone.note)
    }

    @Test
    fun `a damaged note is ignored`() {
        File(folder.root, "backup-note.json").writeText("not a note")

        assertNull(phone.note)
    }

    @Test
    fun `nothing here can stop a backup by failing`() {
        phone.openOutput("content://backup")
        phone.openInput("content://backup")
        phone.keepAccess("content://backup")
        phone.dropAccess("content://backup")
        phone.delete("content://backup")
        phone.keepRunning()
        phone.announce(BackupNote(isExport = true))
        phone.withdrawAnnouncement()
    }

    @Test
    fun `an unfinished draft is removed`() {
        val draft = File(folder.root, "backup-draft.json").apply { writeText("{") }

        phone.discardDraft()

        assertEquals(false, draft.exists())
    }

    @Test
    fun `a notification says what happened`() {
        val cases = listOf(
            BackupNote(isExport = true) to (R.string.title_export_success to "${R.string.msg_backup_notice}"),
            BackupNote(isExport = true, problem = BackupProblem.NO_SPACE) to
                (R.string.title_export_failed to "${R.string.error_export_no_space}"),
            BackupNote(isExport = false, receiptsNotRestored = 2) to
                (R.string.title_import_success to "2 missing"),
            BackupNote(isExport = false, problem = BackupProblem.INTERRUPTED) to
                (R.string.title_import_failed to "${R.string.error_import_interrupted}")
        )
        for ((note, expected) in cases) {
            assertEquals(expected, note.title() to note.detail({ "$it" }, { "$it missing" }))
        }
    }

    private fun phoneWith(resolver: ContentResolver?) = AndroidBackupPhone(object : ContextWrapper(null) {
        override fun getContentResolver() = resolver
    })

    /** On a JVM a query answers nothing, as a provider that has lost the file does. */
    @Test
    fun `a file that the provider says nothing about has no name`() {
        assertNull(phoneWith(object : ContentResolver(null as Context?) {}).fileName("content://backup"))
    }

    @Test
    fun `a name that cannot be asked for is left out`() {
        assertNull(phoneWith(null).fileName("content://backup"))
    }
}
