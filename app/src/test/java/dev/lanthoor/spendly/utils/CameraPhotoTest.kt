package dev.lanthoor.spendly.utils

import android.content.ContextWrapper
import dev.lanthoor.spendly.domain.repository.ReceiptRepository
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class CameraPhotoTest {
    private val cache = File("build/cache")
    private val photo = File(cache, "receipt_123.jpg").canonicalFile

    @Test
    fun `a photo the camera saved for a receipt is ours to delete`() {
        assertEquals(photo, cameraPhoto("file", photo.path, cache))
    }

    @Test
    fun `with nothing chosen, nothing is looked for`() = runBlocking {
        val receipts = object : ReceiptRepository by unused() {}
        ReceiptStore(ContextWrapper(null), receipts).discardPhotos(emptyList())
    }

    @Test
    fun `a file picked from elsewhere is left alone`() {
        assertNull(cameraPhoto("content", photo.path, cache))
        assertNull(cameraPhoto("file", null, cache))
        assertNull(cameraPhoto("file", File("build/receipt_123.jpg").path, cache))
        assertNull(cameraPhoto("file", File(cache, "../receipt_123.jpg").path, cache))
        assertNull(cameraPhoto("file", File(cache, "holiday.jpg").path, cache))
        assertNull(cameraPhoto("file", File(cache, "receipt_123.pdf").path, cache))
    }
}
