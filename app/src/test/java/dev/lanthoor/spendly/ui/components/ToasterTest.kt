package dev.lanthoor.spendly.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToasterTest {
    private val toaster = Toaster()

    @Test
    fun `a new message takes the place of the one on show`() {
        toaster.success("Saved")
        assertEquals(ToastMessage("Saved", SpendlyIcons.Check), toaster.current)
        toaster.info("Nothing new")
        assertEquals(ToastMessage("Nothing new", SpendlyIcons.Info), toaster.current)
        toaster.dismiss()
        assertNull(toaster.current)
    }

    @Test
    fun `a failure can offer to try again`() {
        var tries = 0
        toaster.failure("Couldn't save", "Retry") { tries++ }
        assertEquals("Retry", toaster.current?.actionLabel)
        assertEquals(SpendlyIcons.Warning, toaster.current?.icon)
        toaster.current?.onAction?.invoke()
        assertEquals(1, tries)
        toaster.failure("Couldn't delete")
        assertNull(toaster.current?.actionLabel)
    }
}
