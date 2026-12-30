package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.utils.FileTypeValidator.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileTypeValidatorTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0)

    private fun file(name: String, content: ByteArray) = File(folder.root, name).apply { writeBytes(content) }

    private fun check(name: String, content: ByteArray) =
        FileTypeValidator.validateReceiptFile(file(name, content), maxSizeBytes = 20)

    @Test
    fun `a receipt's content has to suit its type`() {
        val pdf = "%PDF-1.4".toByteArray()
        val webp = "RIFF1234WEBPVP8 ".toByteArray()
        for (picture in listOf(jpg, png, webp)) {
            for (type in listOf("JPG", "jpeg", "PNG", "WEBP")) {
                assertTrue(FileTypeValidator.isReceiptContent(picture, type))
            }
            assertFalse(FileTypeValidator.isReceiptContent(picture, "PDF"))
        }
        assertTrue(FileTypeValidator.isReceiptContent(pdf, "PDF"))
        assertFalse(FileTypeValidator.isReceiptContent(pdf, "JPG"))
        assertFalse(FileTypeValidator.isReceiptContent("RIFF1234WAVE".toByteArray(), "WEBP"))
        assertFalse(FileTypeValidator.isReceiptContent("RIFF".toByteArray(), "WEBP"))
        assertFalse(FileTypeValidator.isReceiptContent(byteArrayOf(), "JPG"))
        assertFalse(FileTypeValidator.isReceiptContent(jpg, "GIF"))
        assertFalse(FileTypeValidator.isReceiptContent(jpg.copyOf(5 * 1024 * 1024 + 1), "JPG"))
    }

    @Test
    fun `photos and PDFs are accepted`() {
        assertEquals(ValidationResult.Valid, check("a.jpg", jpg))
        assertEquals(ValidationResult.Valid, check("a.JPEG", jpg))
        assertEquals(ValidationResult.Valid, check("a.png", png))
        assertEquals(ValidationResult.Valid, check("a.webp", "RIFF1234WEBPVP8 ".toByteArray()))
        assertEquals(ValidationResult.Valid, check("a.pdf", "%PDF-1.4".toByteArray()))
    }

    @Test
    fun `a file that is not what its name says is refused`() {
        assertEquals(ValidationResult.MagicNumberMismatch, check("a.png", jpg + jpg))
        assertEquals(ValidationResult.MagicNumberMismatch, check("a.jpg", byteArrayOf(1)))
        assertEquals(ValidationResult.MagicNumberMismatch, check("a.webp", "RIFF1234WAVEfmt ".toByteArray()))
        assertEquals(ValidationResult.MagicNumberMismatch, check("a.webp", "RIFF".toByteArray()))
    }

    @Test
    fun `other files, missing files and large files are refused`() {
        assertEquals(ValidationResult.InvalidExtension, check("a.txt", "hello".toByteArray()))
        assertEquals(ValidationResult.FileTooLarge, check("a.pdf", ("%PDF" + "x".repeat(20)).toByteArray()))
        val missing = File(folder.root, "gone.pdf")
        assertEquals(ValidationResult.FileNotFound, FileTypeValidator.validateReceiptFile(missing))
        assertFalse(FileTypeValidator.validateFileType(missing, "pdf"))
        assertFalse(FileTypeValidator.validateFileType(file("b.gif", jpg), "gif"))
    }

    @Test
    fun `every refusal says why`() {
        val refusals = listOf(
            ValidationResult.InvalidExtension, ValidationResult.MagicNumberMismatch,
            ValidationResult.FileTooLarge, ValidationResult.FileNotFound
        )
        assertTrue(refusals.none { it.isValid() })
        assertEquals(refusals.size, refusals.map { it.getErrorMessage() }.filter { it.isNotBlank() }.distinct().size)
        assertEquals("", ValidationResult.Valid.getErrorMessage())
    }
}
