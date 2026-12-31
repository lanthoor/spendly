package dev.lanthoor.spendly.domain.sms.parsers

import org.junit.Assert.assertNull
import org.junit.Test

class BaseBankParserDateTest {

    private class DateReader : BaseBankParser() {
        fun read(match: MatchResult) = parseDateFromMatch(match, 0L)
    }

    @Test
    fun `a date whose year is not a number is read as no date`() {
        val match = Regex("""(\d+)/(\d+)/(\w+)""").find("13/12/ab")!!

        assertNull(DateReader().read(match))
    }
}
