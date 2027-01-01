package dev.lanthoor.spendly.core.model.preferences

enum class AiModelAvailability {
    UNKNOWN,
    AVAILABLE,
    DOWNLOADABLE,
    DOWNLOADING,
    UNAVAILABLE
}

data class AiEnrichmentSettings(
    val enabled: Boolean,
    val availability: AiModelAvailability,
    val baseModelName: String?,
    val lastAvailabilityCheckAt: Long?,
    val lastErrorCode: String?,
    val promptVersion: Int,
    val batchSize: Int
)

/** False on a phone that has no AI of its own, and until a check has said that it has one. */
val AiModelAvailability.isOnThisPhone: Boolean
    get() = this == AiModelAvailability.AVAILABLE ||
        this == AiModelAvailability.DOWNLOADABLE ||
        this == AiModelAvailability.DOWNLOADING
