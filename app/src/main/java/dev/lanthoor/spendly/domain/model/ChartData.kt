package dev.lanthoor.spendly.domain.model

/**
 * Data class for line chart entries representing spending trends over time.
 *
 * @property date Date identifier (e.g., "2024-01-15")
 * @property dateLabel Display label for chart (e.g., "Jan 15")
 * @property amount Total amount in paise for this date
 * @property timestamp Timestamp for sorting and calculations
 */
data class LineChartEntry(
    val date: String,
    val dateLabel: String,
    val amount: Long,
    val timestamp: Long
)
