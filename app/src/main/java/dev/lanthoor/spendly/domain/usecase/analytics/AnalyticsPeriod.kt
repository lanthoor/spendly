package dev.lanthoor.spendly.domain.usecase.analytics

import dev.lanthoor.spendly.core.model.preferences.YearType

enum class AnalyticsPeriod {
    MONTH,
    CALENDAR_YEAR,
    FINANCIAL_YEAR;

    /** This period, or the calendar year in place of a financial year that is the same thing. */
    fun under(yearType: YearType): AnalyticsPeriod =
        if (this == FINANCIAL_YEAR && yearType == YearType.CALENDAR) CALENDAR_YEAR else this

    companion object {
        /** The periods there are to choose from. */
        fun choices(yearType: YearType): List<AnalyticsPeriod> = entries.filter { it.under(yearType) == it }
    }
}
