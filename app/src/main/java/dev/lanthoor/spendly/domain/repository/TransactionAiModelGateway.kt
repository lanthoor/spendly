package dev.lanthoor.spendly.domain.repository

import dev.lanthoor.spendly.domain.model.ai.AiGenerationResult
import dev.lanthoor.spendly.domain.model.ai.AiModelAvailabilityResult

interface TransactionAiModelGateway {
    /** With [mayDownload], a phone that has yet to fetch the model starts fetching it. */
    suspend fun checkAvailability(mayDownload: Boolean = true): AiModelAvailabilityResult

    suspend fun generate(prompt: String): AiGenerationResult
}
