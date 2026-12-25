package dev.lanthoor.spendly.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * An SMS that has already been read as a transaction, kept so that it isn't added again.
 *
 * It isn't linked to the transaction, so it stays when that is edited or deleted. Only a hash of
 * the text is kept.
 */
@Entity(tableName = "imported_sms", indices = [Index(value = ["body_hash"])])
data class ImportedSmsEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "body_hash")
    val bodyHash: String,

    @ColumnInfo(name = "sender")
    val sender: String?, // Unknown for a transaction saved before this table was added

    @ColumnInfo(name = "sent_at")
    val sentAt: Long // When the message was sent, or received where that isn't known
)
