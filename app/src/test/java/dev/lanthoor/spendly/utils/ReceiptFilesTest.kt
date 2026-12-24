package dev.lanthoor.spendly.utils

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReceiptFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context by lazy {
        object : ContextWrapper(null) {
            override fun getFilesDir(): File = folder.root
        }
    }

    private fun saved(name: String) = File(FileUtils.getReceiptsDirectory(context), name).apply { writeText("bill") }

    @Test
    fun `a receipt is found by its path, also by the shorter one from older backups`() {
        val file = saved("one.pdf")
        assertEquals(file, FileUtils.getReceiptFile(context, "receipts/one.pdf"))
        assertEquals(file, FileUtils.getReceiptFile(context, "one.pdf"))
    }

    @Test
    fun `a missing receipt keeps the path it was saved with`() {
        assertEquals(File(folder.root, "receipts/gone.pdf"), FileUtils.getReceiptFile(context, "receipts/gone.pdf"))
    }

    @Test
    fun `nothing outside the receipts folder is deleted`() {
        val other = File(folder.root, "settings.txt").apply { writeText("keep") }
        assertFalse(FileUtils.deleteReceiptFile(context, "../settings.txt"))
        assertTrue(other.exists())
        val file = saved("one.pdf")
        assertTrue(FileUtils.deleteReceiptFile(context, "one.pdf"))
        assertFalse(file.exists())
        assertTrue(FileUtils.deleteReceiptFile(context, "one.pdf"))
    }

    @Test
    fun `deleting a receipt removes its file, by either form of its path`() {
        for (path in listOf("receipts/one.pdf", "one.pdf")) {
            val file = saved("one.pdf")
            assertTrue(FileUtils.deleteReceiptFile(context, path))
            assertFalse(file.exists())
        }
    }

    @Test
    fun `a folder whose name only starts like the receipts folder is left alone`() {
        val other = File(folder.newFolder("receipts-old"), "one.pdf").apply { writeText("keep") }
        assertFalse(FileUtils.deleteReceiptFile(context, "receipts-old/one.pdf"))
        assertTrue(other.exists())
    }

    @Test
    fun `file sizes are written in the unit that suits them`() {
        assertEquals("900 B", FileUtils.formatFileSize(900))
        assertEquals("1.5 KB", FileUtils.formatFileSize(1_536))
        assertEquals("5.0 MB", FileUtils.formatFileSize(FileUtils.MAX_FILE_SIZE_BYTES))
    }
}
