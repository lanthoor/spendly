package dev.lanthoor.spendly.data.repository

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Thrown when a stream holds more bytes than allowed.
 */
internal class SizeLimitExceededException(maxBytes: Long) :
    IOException("Stream is larger than $maxBytes bytes")

/**
 * Stops reading with [SizeLimitExceededException] once more than [maxBytes] have been read,
 * so an oversized file is rejected without loading all of it into memory.
 */
internal class SizeLimitedInputStream(
    input: InputStream,
    private val maxBytes: Long
) : FilterInputStream(input) {

    private var bytesRead = 0L

    override fun read(): Int {
        val byte = super.read()
        if (byte != -1) count(1)
        return byte
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val read = super.read(b, off, len)
        if (read > 0) count(read)
        return read
    }

    override fun markSupported(): Boolean = false

    private fun count(read: Int) {
        bytesRead += read
        if (bytesRead > maxBytes) throw SizeLimitExceededException(maxBytes)
    }
}
