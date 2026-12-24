package dev.lanthoor.spendly.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.domain.repository.ReceiptRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Copies, checks and shrinks a receipt file, then attaches it to a saved expense. */
class ReceiptStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val receiptRepository: ReceiptRepository
) {
    suspend fun addReceipt(expenseId: Long, sourceUri: Uri): Result<Receipt> =
        receiptFilesLock.withLock { copyAndRecord(expenseId, sourceUri) }

    private suspend fun copyAndRecord(expenseId: Long, sourceUri: Uri): Result<Receipt> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        var unsavedFile: File? = null
        try {
            if (expenseId == 0L) {
                return@withContext Result.failure(Exception("Please save the expense before adding receipts"))
            }

            val extension = FileUtils.getFileExtension(sourceUri, context)
            tempFile = FileUtils.copyUriToTempFile(context, sourceUri, extension)
                ?: return@withContext Result.failure(Exception("Failed to read file"))

            val validationResult = FileUtils.validateReceiptFile(tempFile)
            if (validationResult != FileTypeValidator.ValidationResult.Valid) {
                return@withContext Result.failure(Exception(validationResult.getErrorMessage()))
            }

            val fileSize = tempFile.length()
            if (!FileUtils.hasEnoughStorage(context, fileSize + (1024 * 1024))) {
                return@withContext Result.failure(Exception("Not enough storage space"))
            }

            val timestamp = System.currentTimeMillis()
            val fileName = FileUtils.generateReceiptFileName(expenseId, timestamp, extension)
            val receiptsDir = FileUtils.getReceiptsDirectory(context)
            val destFile = File(receiptsDir, fileName)
            unsavedFile = destFile

            val compressionResult = ImageCompressor.compressImage(
                context = context,
                sourceUri = sourceUri,
                destFile = destFile,
                fileExtension = extension
            )

            if (!compressionResult.success) {
                return@withContext Result.failure(
                    Exception(compressionResult.error ?: "Failed to process file")
                )
            }

            val receipt = Receipt(
                expenseId = expenseId,
                filePath = "receipts/$fileName",
                fileType = extension.uppercase(),
                fileSizeBytes = compressionResult.fileSizeBytes,
                compressed = compressionResult.wasCompressed
            )

            // Cancelling halfway could record a receipt whose file is then removed below
            val receiptId = withContext(NonCancellable) { receiptRepository.insertReceipt(receipt) }
            unsavedFile = null
            return@withContext Result.success(receipt.copy(id = receiptId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        } finally {
            tempFile?.remove()
            unsavedFile?.remove()
        }
    }

    suspend fun deleteReceipt(receipt: Receipt): Result<Unit> {
        return try {
            receiptRepository.deleteReceipt(receipt)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun File.remove() {
        if (exists() && !delete()) Log.w(TAG, "Couldn't remove $name")
    }

    private companion object {
        const val TAG = "ReceiptStore"
    }
}
