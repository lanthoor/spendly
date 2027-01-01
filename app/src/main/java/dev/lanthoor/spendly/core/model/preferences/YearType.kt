package dev.lanthoor.spendly.core.model.preferences

/** Which months a financial year covers: January to December, or April to March. */
enum class YearType(val firstMonth: Int) {
    CALENDAR(firstMonth = 1),
    FINANCIAL(firstMonth = 4);

    companion object {
        fun fromString(value: String): YearType? = entries.find { it.name == value }

        fun fromStringOrDefault(value: String, default: YearType = FINANCIAL): YearType {
            return fromString(value) ?: default
        }
    }
}
