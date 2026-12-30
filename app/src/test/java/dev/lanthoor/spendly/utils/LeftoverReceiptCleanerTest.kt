package dev.lanthoor.spendly.utils

import android.content.ContextWrapper
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.entities.ReceiptEntity
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class LeftoverReceiptCleanerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context by lazy {
        object : ContextWrapper(null) {
            override fun getFilesDir(): File = folder.root
            override fun getCacheDir(): File = File(folder.root, "cache")
        }
    }
    private val records = mutableListOf<ReceiptEntity>()
    private val cleaner by lazy {
        LeftoverReceiptCleaner(context, object : ReceiptDao by unused() {
            override suspend fun getAllSnapshot() = records.toList()
        })
    }

    private fun saved(name: String) = File(FileUtils.getReceiptsDirectory(context), name).apply { writeText("bill") }

    private fun record(path: String) = records.add(ReceiptEntity(0, 1, path, "PDF", 4, false, 1))

    private fun kept() = FileUtils.getReceiptsDirectory(context).list().orEmpty().sorted()

    @Test
    fun `only files without a record are removed`() = runTest {
        saved("used.pdf")
        saved("older-backup.pdf")
        saved("leftover.pdf")
        record("receipts/used.pdf")
        record("older-backup.pdf")

        cleaner.clean()

        assertEquals(listOf("older-backup.pdf", "used.pdf"), kept())
    }

    @Test
    fun `no receipt file is removed while a backup is being made`() = runTest {
        saved("deleted-meanwhile.pdf")

        keepingReceiptFiles {
            assertTrue(FileUtils.deleteReceiptFile(context, "receipts/deleted-meanwhile.pdf"))
            cleaner.clean()
            assertEquals(listOf("deleted-meanwhile.pdf"), kept())
        }
        cleaner.clean()

        assertEquals(emptyList<String>(), kept())
    }

    @Test
    fun `nothing outside the receipts folder is touched`() = runTest {
        val other = File(folder.root, "settings.txt").apply { writeText("keep") }
        val inner = File(folder.newFolder("receipts", "inner"), "one.pdf").apply { writeText("keep") }

        cleaner.clean()

        assertTrue(other.exists())
        assertTrue(inner.exists())
    }

    @Test
    fun `what a restore was still reading is removed`() = runTest {
        val unpacked = File(folder.newFolder(FileUtils.RESTORING_DIRECTORY), "one.pdf").apply { writeText("bill") }

        cleaner.clean()

        assertTrue(!unpacked.parentFile!!.exists())
    }

    @Test
    fun `camera photos and receipt copies in the cache are removed, and nothing else there`() = runTest {
        val cache = File(folder.root, "cache").apply { mkdirs() }
        listOf("receipt_1.jpg", "receipt_validation_2.pdf", "backup-draft.json").forEach {
            File(cache, it).writeText("bill")
        }
        File(cache, "receipt_folder").mkdirs()

        cleaner.removeCachedPhotos()

        assertEquals(listOf("backup-draft.json", "receipt_folder"), cache.list().orEmpty().sorted())
    }

    @Test
    fun `an app without a cache folder has nothing to remove`() = runTest {
        cleaner.removeCachedPhotos()
    }

    @Test
    fun `a file that is still being saved is waited for`() = runTest {
        receiptFilesLock.withLock {
            saved("new.pdf")
            launch { cleaner.clean() }
            runCurrent()
            record("receipts/new.pdf")
        }
        runCurrent()

        assertEquals(listOf("new.pdf"), kept())
    }
}
