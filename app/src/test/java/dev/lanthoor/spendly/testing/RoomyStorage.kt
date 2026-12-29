package dev.lanthoor.spendly.testing

import android.os.storage.StorageManager
import java.io.File
import java.util.UUID
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** Robolectric's phone reports no free space, so a test that saves a file gives it some. */
@Implements(StorageManager::class)
class RoomyStorage {
    @Implementation
    fun getUuidForPath(path: File): UUID = UUID(0, 0)

    @Implementation
    fun getAllocatableBytes(storageUuid: UUID): Long = Long.MAX_VALUE
}
