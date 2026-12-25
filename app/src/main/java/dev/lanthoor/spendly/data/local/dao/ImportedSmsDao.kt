package dev.lanthoor.spendly.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import dev.lanthoor.spendly.data.local.entities.ImportedSmsEntity

@Dao
interface ImportedSmsDao {

    @Insert
    suspend fun insert(sms: ImportedSmsEntity): Long

    @Query("SELECT * FROM imported_sms WHERE body_hash = :bodyHash")
    suspend fun getByBodyHash(bodyHash: String): List<ImportedSmsEntity>

    @Query("SELECT * FROM imported_sms ORDER BY id")
    suspend fun getAllSnapshot(): List<ImportedSmsEntity>

    @Query("DELETE FROM imported_sms")
    suspend fun deleteAll()
}
