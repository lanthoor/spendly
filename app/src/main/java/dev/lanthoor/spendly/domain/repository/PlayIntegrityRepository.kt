package dev.lanthoor.spendly.domain.repository

import dev.lanthoor.spendly.domain.model.IntegrityVerdict

/**
 * Thrown when the check could not reach the integrity service, so nothing is known
 * about the device or the app.
 */
class IntegrityUnavailableException(cause: Throwable? = null) :
    Exception("Integrity service unavailable", cause)

interface PlayIntegrityRepository {
    /**
     * @throws IntegrityUnavailableException if the integrity service can't be reached
     */
    suspend fun checkIntegrity(): IntegrityVerdict
}
