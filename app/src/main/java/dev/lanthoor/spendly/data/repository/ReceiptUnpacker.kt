package dev.lanthoor.spendly.data.repository

import android.util.Log
import dev.lanthoor.spendly.data.exportimport.ReceiptExport
import dev.lanthoor.spendly.utils.FileTypeValidator
import dev.lanthoor.spendly.utils.FileUtils
import kotlinx.serialization.KSerializer
import kotlinx.serialization.encoding.Decoder
import java.io.File
import java.util.Base64
import java.util.UUID

/**
 * Writes each receipt's picture into [directory] as soon as it is read from a backup, so that a
 * restore never holds more than one of them in memory.
 *
 * A backup can come from anywhere, so nothing in it names the file, and only a picture or a PDF no
 * larger than the app itself saves is written.
 *
 * A decoded receipt carries the name of its new file in `filePath`, empty when the backup has no
 * usable file for it, its file's real size and no `base64Data`.
 */
internal class ReceiptUnpacker(
    private val directory: File,
    private val checkCancelled: () -> Unit,
    private val serializer: KSerializer<ReceiptExport> = ReceiptExport.serializer()
) : KSerializer<ReceiptExport> by serializer {

    override fun deserialize(decoder: Decoder): ReceiptExport {
        checkCancelled()
        val receipt = serializer.deserialize(decoder)
        val bytes = receipt.decodedFile()?.takeIf { FileTypeValidator.isReceiptContent(it, receipt.fileType) }
            ?: return receipt.copy(filePath = "", base64Data = "")
        return receipt.copy(filePath = write(bytes, receipt.fileType), fileSizeBytes = bytes.size.toLong(), base64Data = "")
    }

    private fun write(bytes: ByteArray, fileType: String): String {
        val name = "receipt_${UUID.randomUUID()}.${fileType.lowercase()}"
        // A file that cannot be written fails the restore, which keeps the receipts there were
        directory.mkdirs()
        File(directory, name).writeBytes(bytes)
        return name
    }

    private fun ReceiptExport.decodedFile(): ByteArray? {
        // Too long to hold a file of the largest size, so not worth decoding
        if (base64Data.isEmpty() || base64Data.length > MAX_ENCODED_LENGTH) return null
        return try {
            Base64.getDecoder().decode(base64Data)
        } catch (e: IllegalArgumentException) {
            Log.e("ReceiptUnpacker", "Failed to import receipt $id", e.forLog())
            null
        }
    }

    private companion object {
        /** Four characters for every three bytes, rounded up. */
        const val MAX_ENCODED_LENGTH = (FileUtils.MAX_FILE_SIZE_BYTES + 2) / 3 * 4
    }
}
