package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.local.SmsBodyHash
import dev.lanthoor.spendly.data.local.dao.ImportedSmsDao
import dev.lanthoor.spendly.data.local.entities.ImportedSmsEntity
import dev.lanthoor.spendly.domain.repository.ImportedSmsRepository
import dev.lanthoor.spendly.domain.sms.SmsDuplicateDetector
import dev.lanthoor.spendly.domain.sms.SmsFingerprintFactory
import javax.inject.Inject
import kotlin.math.abs

class ImportedSmsRepositoryImpl @Inject constructor(private val dao: ImportedSmsDao) : ImportedSmsRepository {

    override suspend fun isImported(sender: String, body: String, sentAt: Long?, receivedAt: Long?): Boolean {
        val from = SmsFingerprintFactory.normalizeSender(sender)
        return dao.getByBodyHash(SmsBodyHash.of(body))
            .filter { it.sender == null || it.sender == from }
            .any { seen ->
                if (sentAt == null) {
                    isWithin(seen.sentAt, receivedAt, WITHOUT_SENT_TIME_MS)
                } else {
                    // A transaction from before this record may hold the time the phone got the message
                    isWithin(seen.sentAt, sentAt, SmsDuplicateDetector.SAME_MESSAGE_MS) ||
                        (seen.sender == null &&
                            isWithin(seen.sentAt, receivedAt, SmsDuplicateDetector.SAME_MESSAGE_MS))
                }
            }
    }

    override suspend fun remember(sender: String, body: String, at: Long) {
        dao.insert(
            ImportedSmsEntity(
                bodyHash = SmsBodyHash.of(body),
                sender = SmsFingerprintFactory.normalizeSender(sender),
                sentAt = at
            )
        )
    }

    private fun isWithin(time: Long, other: Long?, window: Long) = other != null && abs(time - other) <= window

    private companion object {
        /** How far apart sending and receiving are taken to be, when only the second is known. */
        const val WITHOUT_SENT_TIME_MS = 60 * 1000L
    }
}
