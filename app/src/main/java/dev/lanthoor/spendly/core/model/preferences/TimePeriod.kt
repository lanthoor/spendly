package dev.lanthoor.spendly.core.model.preferences

sealed class TimePeriod {
    data object ThisMonth : TimePeriod()
    data object LastMonth : TimePeriod()
    data object Last3Months : TimePeriod()
    data object Last6Months : TimePeriod()
    data object ThisYear : TimePeriod()
    data object ThisFinancialYear : TimePeriod()
    data object LastYear : TimePeriod()
    data class Custom(val startDate: Long, val endDate: Long) : TimePeriod()

    companion object {
        fun fromString(value: String): TimePeriod? {
            return when {
                value == "THIS_MONTH" -> ThisMonth
                value == "LAST_MONTH" -> LastMonth
                value == "LAST_3_MONTHS" -> Last3Months
                value == "LAST_6_MONTHS" -> Last6Months
                value == "THIS_YEAR" -> ThisYear
                value == "THIS_FINANCIAL_YEAR" -> ThisFinancialYear
                value == "LAST_YEAR" -> LastYear
                value.startsWith("CUSTOM:") -> {
                    val parts = value.split(":")
                    if (parts.size == 3) {
                        val startDate = parts[1].toLongOrNull()
                        val endDate = parts[2].toLongOrNull()
                        if (startDate != null && endDate != null) Custom(startDate, endDate) else null
                    } else {
                        null
                    }
                }

                else -> null
            }
        }

        fun fromStringOrDefault(value: String, default: TimePeriod = ThisMonth): TimePeriod {
            return fromString(value) ?: default
        }
    }

    override fun toString(): String {
        return when (this) {
            is ThisMonth -> "THIS_MONTH"
            is LastMonth -> "LAST_MONTH"
            is Last3Months -> "LAST_3_MONTHS"
            is Last6Months -> "LAST_6_MONTHS"
            is ThisYear -> "THIS_YEAR"
            is ThisFinancialYear -> "THIS_FINANCIAL_YEAR"
            is LastYear -> "LAST_YEAR"
            is Custom -> "CUSTOM:$startDate:$endDate"
        }
    }
}
