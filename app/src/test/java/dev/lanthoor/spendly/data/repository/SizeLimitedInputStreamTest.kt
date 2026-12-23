package dev.lanthoor.spendly.data.repository

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class SizeLimitedInputStreamTest {

    @Test
    fun `reads a stream that is exactly at the limit`() {
        val bytes = ByteArray(100) { it.toByte() }

        val read = SizeLimitedInputStream(bytes.inputStream(), maxBytes = 100).readBytes()

        assertArrayEquals(bytes, read)
    }

    @Test
    fun `rejects a stream one byte over the limit`() {
        val stream = SizeLimitedInputStream(ByteArray(101).inputStream(), maxBytes = 100)

        assertThrows(SizeLimitExceededException::class.java) { stream.readBytes() }
    }

    @Test
    fun `counts bytes read one at a time`() {
        val stream = SizeLimitedInputStream(ByteArray(3).inputStream(), maxBytes = 2)

        stream.read()
        stream.read()

        assertThrows(SizeLimitExceededException::class.java) { stream.read() }
    }

    @Test
    fun `json decoding reports an oversized stream as too large`() {
        val bytes = Json.encodeToString(List(10_000) { "receipt" }).toByteArray()

        val decoded = Json.decodeFromStream<List<String>>(
            SizeLimitedInputStream(bytes.inputStream(), maxBytes = bytes.size.toLong())
        )
        assertEquals(10_000, decoded.size)

        assertThrows(SizeLimitExceededException::class.java) {
            Json.decodeFromStream<List<String>>(
                SizeLimitedInputStream(bytes.inputStream(), maxBytes = bytes.size - 1L)
            )
        }
    }
}
