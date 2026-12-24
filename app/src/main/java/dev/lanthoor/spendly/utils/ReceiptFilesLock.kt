package dev.lanthoor.spendly.utils

import kotlinx.coroutines.sync.Mutex

/**
 * Held by whatever writes receipt files and then their records, so that [LeftoverReceiptCleaner]
 * never sees a file whose record is still on its way.
 */
internal val receiptFilesLock = Mutex()
