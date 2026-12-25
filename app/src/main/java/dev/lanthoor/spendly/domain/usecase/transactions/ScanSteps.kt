package dev.lanthoor.spendly.domain.usecase.transactions

import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.first

/**
 * Moves a scan of older messages on with [next], unless "Read bank SMS" has been turned off, which
 * ends the scan before another message is read.
 */
suspend fun PreferencesRepository.nextWhileReadingSms(next: () -> Boolean): Boolean =
    getSmsAutoDetectionEnabled().first() && next()
