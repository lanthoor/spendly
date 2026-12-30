package dev.lanthoor.spendly.data.repository

import java.io.File
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * A backup protected by a password is, in this order:
 *
 * - [MAGIC], then one byte for the version of this layout
 * - how many PBKDF2 rounds the keys took (4 bytes), and their random salt (16 bytes)
 * - 32 bytes that tell whether a password is the right one
 * - the backup's JSON, encrypted with AES-256 in CTR mode
 * - an HMAC-SHA256 of everything before it
 *
 * The HMAC is checked over the whole file before any of it is decrypted and read, and neither step
 * holds more than a small part of the file in memory. Every file has its own salt, so its own keys,
 * which is why the counter can start at zero.
 */
private val MAGIC = "SPNDLYBK".toByteArray(Charsets.US_ASCII)
private const val VERSION: Byte = 1
private const val SALT_BYTES = 16
private const val MAC_BYTES = 32
private const val KEY_BITS = 256
private const val BUFFER_BYTES = 64 * 1024

/** What OWASP asks of PBKDF2 with SHA-256. */
private const val ROUNDS = 600_000

/** A file asking for more than this would only be there to keep the phone busy. */
private const val MAX_ROUNDS = 5_000_000

private val HEADER_BYTES = MAGIC.size + 1 + Int.SIZE_BYTES + SALT_BYTES + MAC_BYTES

/** What protecting a backup adds to its size. */
internal val PROTECTION_BYTES = HEADER_BYTES + MAC_BYTES

internal class WrongPasswordException : IOException("Wrong password")

/** The file is cut off, changed, or of a kind this version of the app does not know. */
internal class DamagedBackupException : IOException("The protected backup cannot be read")

/** Whether a file beginning with [start] is a backup protected by a password. */
internal fun isProtectedBackup(start: ByteArray): Boolean =
    start.size >= MAGIC.size && start.copyOf(MAGIC.size).contentEquals(MAGIC)

/** How many bytes [isProtectedBackup] needs to see. */
internal val PROTECTED_START_BYTES = MAGIC.size

internal class BackupCipher(private val rounds: Int = ROUNDS) {

    private class Keys(val encrypt: ByteArray, val authenticate: ByteArray, val check: ByteArray)

    private class Header(val bytes: ByteArray, val keys: Keys)

    /** What is written to the result is encrypted into [output]. Closing it finishes the file. */
    fun protect(output: OutputStream, password: CharArray): OutputStream {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val keys = keys(password, salt, rounds)
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC).put(VERSION).putInt(rounds).put(salt).put(keys.check)
            .array()
        val mac = mac(keys.authenticate).apply { update(header) }
        val cipher = cipher(Cipher.ENCRYPT_MODE, keys)
        output.write(header)

        return object : FilterOutputStream(output) {
            private var isFinished = false

            override fun write(value: Int) = write(byteArrayOf(value.toByte()), 0, 1)

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                val encrypted = cipher.update(bytes, offset, length) ?: return
                mac.update(encrypted)
                out.write(encrypted)
            }

            override fun close() {
                if (isFinished) return
                isFinished = true
                out.use {
                    cipher.doFinal()?.let { rest ->
                        mac.update(rest)
                        it.write(rest)
                    }
                    it.write(mac.doFinal())
                }
            }
        }
    }

    /**
     * Whether [password] is the one the backup starting at [input] was protected with. Only the
     * start of the file is read.
     */
    fun opensWith(input: InputStream, password: CharArray): Boolean =
        try {
            header(input, password)
            true
        } catch (e: WrongPasswordException) {
            false
        }

    /**
     * The JSON inside [file], once the whole file is known to be as it was written.
     *
     * @throws WrongPasswordException or [DamagedBackupException]
     */
    fun open(file: File, password: CharArray, checkCancelled: () -> Unit = {}): InputStream {
        val header = file.inputStream().use { header(it, password) }
        val length = file.length() - PROTECTION_BYTES
        if (length < 0) throw DamagedBackupException()

        val mac = mac(header.keys.authenticate).apply { update(header.bytes) }
        file.inputStream().use { input ->
            input.skipFully(HEADER_BYTES.toLong())
            val buffer = ByteArray(BUFFER_BYTES)
            var left = length
            while (left > 0) {
                checkCancelled()
                val read = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (read < 0) throw DamagedBackupException()
                mac.update(buffer, 0, read)
                left -= read
            }
            val written = input.readUpTo(MAC_BYTES)
            if (!MessageDigest.isEqual(written, mac.doFinal())) throw DamagedBackupException()
        }

        val input = file.inputStream()
        input.skipFully(HEADER_BYTES.toLong())
        return CipherInputStream(FirstBytes(input, length), cipher(Cipher.DECRYPT_MODE, header.keys))
    }

    private fun header(input: InputStream, password: CharArray): Header {
        val bytes = input.readUpTo(HEADER_BYTES)
        if (bytes.size < HEADER_BYTES || !isProtectedBackup(bytes)) throw DamagedBackupException()

        val fields = ByteBuffer.wrap(bytes, MAGIC.size, bytes.size - MAGIC.size)
        if (fields.get() != VERSION) throw DamagedBackupException()
        val rounds = fields.getInt()
        if (rounds !in 1..MAX_ROUNDS) throw DamagedBackupException()
        val salt = ByteArray(SALT_BYTES).also { fields.get(it) }
        val check = ByteArray(MAC_BYTES).also { fields.get(it) }

        val keys = keys(password, salt, rounds)
        if (!MessageDigest.isEqual(check, keys.check)) throw WrongPasswordException()
        return Header(bytes, keys)
    }

    private fun keys(password: CharArray, salt: ByteArray, rounds: Int): Keys {
        val spec = PBEKeySpec(password, salt, rounds, KEY_BITS)
        val master = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        fun derived(use: String) = mac(master).doFinal(use.toByteArray(Charsets.US_ASCII))
        return Keys(derived("encrypt"), derived("authenticate"), derived("check password"))
    }

    private fun mac(key: ByteArray): Mac =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }

    private fun cipher(mode: Int, keys: Keys): Cipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
        init(mode, SecretKeySpec(keys.encrypt, "AES"), IvParameterSpec(ByteArray(blockSize)))
    }
}

/** Up to [count] bytes, fewer only where the stream ends first. */
internal fun InputStream.readUpTo(count: Int): ByteArray {
    val bytes = ByteArray(count)
    var filled = 0
    while (filled < count) {
        val read = read(bytes, filled, count - filled)
        if (read < 0) break
        filled += read
    }
    return bytes.copyOf(filled)
}

private fun InputStream.skipFully(count: Long) {
    var left = count
    while (left > 0) {
        val skipped = skip(left)
        if (skipped <= 0) throw DamagedBackupException()
        left -= skipped
    }
}

/** Ends after [left] bytes of the stream inside it, so that the HMAC behind them is not decrypted. */
private class FirstBytes(input: InputStream, private var left: Long) : FilterInputStream(input) {
    override fun read(): Int {
        if (left <= 0) return -1
        return super.read().also { if (it >= 0) left-- }
    }

    override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
        if (left <= 0) return -1
        val read = super.read(bytes, offset, minOf(left, length.toLong()).toInt())
        if (read > 0) left -= read
        return read
    }

    override fun available(): Int = minOf(left, super.available().toLong()).toInt()
}
