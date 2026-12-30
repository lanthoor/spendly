package dev.lanthoor.spendly.utils

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject

/** Removes receipt files that no receipt record points to. */
class LeftoverReceiptCleaner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val receiptDao: ReceiptDao
) {
    suspend fun clean() = receiptFilesLock.withLock {
        // What a restore was reading when the app was closed
        File(context.filesDir, FileUtils.RESTORING_DIRECTORY).deleteRecursively()
        removeUnused()
    }

    /**
     * Removes the camera photos and the copies of receipts left in the cache. Only for a fresh start of the
     * app: a form brought back after Android closed the app may still be waiting to attach its photo.
     */
    suspend fun removeCachedPhotos() = receiptFilesLock.withLock {
        context.cacheDir.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith(CAMERA_PHOTO_PREFIX) }
            .forEach { if (!it.delete()) Log.w("LeftoverReceiptCleaner", "Couldn't remove ${it.name}") }
    }

    /** [clean] for a caller that already holds [receiptFilesLock]. */
    suspend fun removeUnused() {
        if (receiptFilesKept) return
        // By name, so that every form of saved path keeps its file
        val inUse = receiptDao.getAllSnapshot().map { File(it.filePath).name }.toSet()
        FileUtils.getReceiptsDirectory(context).listFiles().orEmpty()
            .filter { it.isFile && it.name !in inUse }
            .forEach { if (!it.delete()) Log.w("LeftoverReceiptCleaner", "Couldn't remove ${it.name}") }
    }
}
