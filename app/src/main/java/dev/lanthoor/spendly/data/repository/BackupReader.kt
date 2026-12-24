package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import dev.lanthoor.spendly.domain.repository.BackupProblem
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import java.io.InputStream

/**
 * Thrown when a backup cannot be read. The user is told about [problem].
 */
internal class BackupReadException(message: String, val problem: BackupProblem, cause: Throwable) :
    Exception(message, cause)

/**
 * Decodes a backup straight from [inputStream], which is closed afterwards.
 *
 * @throws BackupReadException if the backup is larger than [maxBytes], does not fit in memory
 * or is not a valid Spendly backup
 */
@OptIn(ExperimentalSerializationApi::class)
internal fun readBackup(json: Json, inputStream: InputStream, maxBytes: Long): SpendlyExport =
    try {
        SizeLimitedInputStream(inputStream, maxBytes).use { json.decodeFromStream<SpendlyExport>(it) }
    } catch (e: SizeLimitExceededException) {
        throw BackupReadException("Backup too large (max ${maxBytes / 1024 / 1024}MB)", BackupProblem.TOO_LARGE, e)
    } catch (e: OutOfMemoryError) {
        throw BackupReadException("Not enough memory to import this backup", BackupProblem.NOT_ENOUGH_MEMORY, e)
    } catch (e: SerializationException) {
        throw BackupReadException("Invalid JSON format", BackupProblem.NOT_A_BACKUP, e)
    }
