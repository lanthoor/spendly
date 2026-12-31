package dev.lanthoor.spendly.data.repository

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import kotlin.random.Random

class BackupCipherTest {
    @get:Rule
    val folder = TemporaryFolder()

    // Few rounds, so the tests are quick. The app's own number is far higher.
    private val cipher = BackupCipher(rounds = 10)
    private val password = "correct horse".toCharArray()

    /** More than one buffer long, and not a whole number of cipher blocks. */
    private val json = Random(1).nextBytes(200_003)

    private fun protect(bytes: ByteArray = json): ByteArray {
        val output = ByteArrayOutputStream()
        cipher.protect(output, password).use {
            if (bytes.isNotEmpty()) it.write(bytes[0].toInt())
            if (bytes.size > 1) it.write(bytes, 1, bytes.size - 1)
        }
        return output.toByteArray()
    }

    private fun file(bytes: ByteArray): File = folder.newFile().apply { writeBytes(bytes) }

    private fun open(bytes: ByteArray) = cipher.open(file(bytes), password).use { it.readBytes() }

    @Test
    fun `what is protected comes back with the password`() {
        val protected = protect()

        assertTrue(isProtectedBackup(protected))
        assertEquals(json.size + PROTECTION_BYTES, protected.size)
        assertArrayEquals(json, open(protected))
        assertArrayEquals(ByteArray(0), open(protect(ByteArray(0))))
    }

    @Test
    fun `one byte at a time reads the same`() {
        val short = json.copyOf(100)
        cipher.open(file(protect(short)), password).use { input ->
            val read = generateSequence { input.read().takeIf { it >= 0 }?.toByte() }.toList()
            assertArrayEquals(short, read.toByteArray())
        }
    }

    @Test
    fun `every file is encrypted differently`() {
        assertFalse(protect().contentEquals(protect()))
    }

    @Test
    fun `only the right password opens it`() {
        val protected = protect()

        assertTrue(cipher.opensWith(protected.inputStream(), password))
        assertFalse(cipher.opensWith(protected.inputStream(), "Correct horse".toCharArray()))
        assertThrows(WrongPasswordException::class.java) {
            cipher.open(file(protected), "wrong".toCharArray())
        }
    }

    @Test
    fun `a file changed or cut anywhere is refused before any of it is read`() {
        val protected = protect()
        // In the encrypted part, and in the HMAC at the end
        for (place in listOf(protected.size / 2, protected.size - 1)) {
            val changed = protected.clone().also { it[place] = (it[place] + 1).toByte() }
            assertThrows(DamagedBackupException::class.java) { open(changed) }
        }
        for (length in listOf(0, 20, PROTECTION_BYTES - 1, protected.size - 1)) {
            assertThrows(DamagedBackupException::class.java) { open(protected.copyOf(length)) }
        }
    }

    @Test
    fun `a kind of file this version does not know is refused`() {
        val newer = protect().also { it[8] = 2 }
        assertThrows(DamagedBackupException::class.java) { open(newer) }

        for (rounds in listOf(0, Int.MAX_VALUE)) {
            val asks = protect().also { ByteBuffer.wrap(it, 9, Int.SIZE_BYTES).putInt(rounds) }
            assertThrows(DamagedBackupException::class.java) { open(asks) }
        }
        assertFalse(isProtectedBackup("{\"metadata\":{}}".toByteArray()))
        assertFalse(isProtectedBackup(ByteArray(2)))
    }
}
