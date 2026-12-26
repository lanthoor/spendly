package dev.lanthoor.spendly.utils

import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.atomic.AtomicInteger

/**
 * Held by whatever writes receipt files and then their records, so that [LeftoverReceiptCleaner]
 * never sees a file whose record is still on its way.
 */
internal val receiptFilesLock = Mutex()

private val backupsReading = AtomicInteger()

/** True while a backup is being made. No receipt file is removed then, as the backup may still need it. */
internal val receiptFilesKept: Boolean get() = backupsReading.get() > 0

/**
 * Keeps the receipt files while [block] runs. One whose receipt is deleted meanwhile stays until
 * [LeftoverReceiptCleaner] next runs.
 */
internal suspend fun <T> keepingReceiptFiles(block: suspend () -> T): T {
    backupsReading.incrementAndGet()
    try {
        return block()
    } finally {
        backupsReading.decrementAndGet()
    }
}
