package dev.lanthoor.spendly.data.repository

import android.util.Log
import dev.lanthoor.spendly.data.exportimport.ReceiptExport
import kotlinx.serialization.KSerializer
import kotlinx.serialization.encoding.Decoder
import java.io.File
import java.util.Base64
import java.util.UUID

/**
 * Writes each receipt's picture into [directory] as soon as it is read from a backup, so that a
 * restore never holds more than one of them in memory.
 *
 * A decoded receipt carries the name of its new file in `filePath`, empty when the backup has no
 * usable file for it, and no `base64Data`.
 */
internal class ReceiptUnpacker(
    private val directory: File,
    private val checkCancelled: () -> Unit,
    private val serializer: KSerializer<ReceiptExport> = ReceiptExport.serializer()
) : KSerializer<ReceiptExport> by serializer {

    override fun deserialize(decoder: Decoder): ReceiptExport {
        checkCancelled()
        val receipt = serializer.deserialize(decoder)
        return receipt.copy(filePath = unpack(receipt), base64Data = "")
    }

    private fun unpack(receipt: ReceiptExport): String {
        val bytes = receipt.decodedFile() ?: return ""
        val extension = receipt.fileType.lowercase().filter { it.isLetterOrDigit() }
        val name = "receipt_${UUID.randomUUID()}.$extension"
        // A file that cannot be written fails the restore, which keeps the receipts there were
        directory.mkdirs()
        File(directory, name).writeBytes(bytes)
        return name
    }

    private fun ReceiptExport.decodedFile(): ByteArray? {
        if (base64Data.isEmpty()) return null
        return try {
            Base64.getDecoder().decode(base64Data)
        } catch (e: IllegalArgumentException) {
            Log.e("ReceiptUnpacker", "Failed to import receipt $id", e)
            null
        }
    }
}
