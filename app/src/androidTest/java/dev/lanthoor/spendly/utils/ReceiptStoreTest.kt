package dev.lanthoor.spendly.utils

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.domain.repository.ReceiptRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.lang.reflect.Proxy

/** Keeps its files in folders of its own, away from the app's receipts. */
@RunWith(AndroidJUnit4::class)
class ReceiptStoreTest {
    @get:Rule
    val folder = TemporaryFolder(ApplicationProvider.getApplicationContext<Context>().cacheDir)

    private val files by lazy { folder.newFolder("files") }
    private val temporary by lazy { folder.newFolder("cache") }
    private val context: Context by lazy {
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getFilesDir(): File = files
            override fun getCacheDir(): File = temporary
            override fun getApplicationContext(): Context = this
        }
    }

    private fun store(insert: () -> Long): ReceiptStore {
        val repository = Proxy.newProxyInstance(
            ReceiptRepository::class.java.classLoader,
            arrayOf(ReceiptRepository::class.java)
        ) { _, _, _ -> insert() } as ReceiptRepository
        return ReceiptStore(context, repository)
    }

    private fun picture(): Uri {
        val file = folder.newFile("picked.png")
        file.outputStream().use {
            Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        return Uri.fromFile(file)
    }

    private fun leftOver() = (files.walk() + temporary.walk()).filter { it.isFile }.toList()

    @Test
    fun aSavedReceiptKeepsItsFileAndNothingElse() = runBlocking {
        val receipt: Receipt = store { 8 }.addReceipt(3, picture()).getOrThrow()
        assertEquals(8L, receipt.id)
        assertEquals(listOf(FileUtils.getReceiptFile(context, receipt.filePath)), leftOver())
    }

    @Test
    fun aReceiptThatCannotBeRecordedLeavesNoFile() = runBlocking {
        assertTrue(store { throw IOException("full") }.addReceipt(3, picture()).isFailure)
        assertEquals(emptyList<File>(), leftOver())
    }

    @Test
    fun cancellingLeavesNoFileAndIsNotReportedAsAFailure() {
        assertThrows(CancellationException::class.java) {
            runBlocking { store { throw CancellationException("closed") }.addReceipt(3, picture()) }
        }
        assertEquals(emptyList<File>(), leftOver())
    }

    @Test
    fun anExpenseThatIsNotSavedYetGetsNoReceipt() = runBlocking {
        assertTrue(store { 8 }.addReceipt(0, picture()).isFailure)
        assertEquals(emptyList<File>(), leftOver())
    }
}
