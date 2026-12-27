package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import org.junit.Assert.assertEquals
import org.junit.Test

class LineChartDescriptionTest {
    @Test
    fun `it says where every amount is until a month is chosen`() {
        assertEquals("Chart. Open the list.", lineChartDescription("Chart.", "Open the list.", null))
    }

    @Test
    fun `the chosen month is read in place of the hint`() {
        assertEquals("Chart. May: ₹5.", lineChartDescription("Chart.", "Open the list.", "May: ₹5."))
    }
}
