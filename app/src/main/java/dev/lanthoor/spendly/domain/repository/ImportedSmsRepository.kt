package dev.lanthoor.spendly.domain.repository

/** The SMS already read as a transaction, including those whose transaction is gone. */
interface ImportedSmsRepository {

    /**
     * Whether this message has been read before. [sentAt] is when the sender's network sent it and
     * [receivedAt] when the phone got it. Either can be unknown, but not both.
     */
    suspend fun isImported(sender: String, body: String, sentAt: Long?, receivedAt: Long?): Boolean

    suspend fun remember(sender: String, body: String, at: Long)
}
