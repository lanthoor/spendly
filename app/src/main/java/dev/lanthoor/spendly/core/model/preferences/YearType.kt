package dev.lanthoor.spendly.core.model.preferences

enum class YearType {
    CALENDAR,
    FINANCIAL;

    companion object {
        fun fromString(value: String): YearType? = entries.find { it.name == value }

        fun fromStringOrDefault(value: String, default: YearType = CALENDAR): YearType {
            return fromString(value) ?: default
        }
    }
}
