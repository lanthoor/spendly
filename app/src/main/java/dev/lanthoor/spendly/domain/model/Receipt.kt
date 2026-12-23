package dev.lanthoor.spendly.domain.model

import java.util.Locale

/**
 * Domain model representing a receipt attachment for an expense.
 * Supports JPG, PNG, WebP, and PDF formats with a max size of 5MB.
 */
data class Receipt(
    val id: Long = 0,
    val expenseId: Long,
    val filePath: String,
    val fileType: String, // JPG, PNG, WEBP, PDF
    val fileSizeBytes: Long, // max 5MB
    val compressed: Boolean
) {
    /**
     * Checks if the receipt file is an image format.
     * @return true if fileType is JPG, JPEG, PNG or WEBP, in capitals or not
     */
    fun isImage(): Boolean = fileType.uppercase(Locale.ROOT) in listOf("JPG", "JPEG", "PNG", "WEBP")

    /**
     * Checks if the receipt file is a PDF.
     * @return true if fileType is PDF
     */
    fun isPdf(): Boolean = fileType == "PDF"

    /**
     * Converts file size from bytes to megabytes.
     * @return File size in MB (e.g., 2097152 bytes = 2.0 MB)
     */
    fun fileSizeMB(): Double = fileSizeBytes / (1024.0 * 1024.0)

    companion object {
        /**
         * Maximum allowed file size in bytes (5MB).
         */
        const val MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024L
    }
}
