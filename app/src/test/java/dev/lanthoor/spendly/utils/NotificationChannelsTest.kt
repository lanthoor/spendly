package dev.lanthoor.spendly.utils

import android.app.NotificationManager
import android.app.NotificationManager.IMPORTANCE_HIGH
import android.app.NotificationManager.IMPORTANCE_LOW
import android.app.NotificationManager.IMPORTANCE_NONE
import android.content.ContextWrapper
import dev.lanthoor.spendly.utils.NotificationChannels.BANK_SMS
import dev.lanthoor.spendly.utils.NotificationChannels.BUDGET_ALERTS
import dev.lanthoor.spendly.utils.NotificationChannels.SMS_SCAN
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationChannelsTest {
    /** The importance each channel ends up with, on a phone that has [onPhone] already. */
    private fun made(vararg onPhone: Pair<String, Int>): Map<String, Int> {
        val phone = onPhone.toMap()
        val made = mutableMapOf<String, Int>()
        NotificationChannels.channels(phone::get) { id, _, _, importance -> made[id] = importance }
        return made
    }

    @Test
    fun `a new install gets three channels, with the scan a quiet one`() {
        assertEquals(mapOf(BUDGET_ALERTS to IMPORTANCE_HIGH, BANK_SMS to IMPORTANCE_HIGH, SMS_SCAN to IMPORTANCE_LOW), made())
    }

    @Test
    fun `notifications turned off before an update stay off`() {
        val off = mapOf(BUDGET_ALERTS to IMPORTANCE_NONE, BANK_SMS to IMPORTANCE_NONE, SMS_SCAN to IMPORTANCE_NONE)

        assertEquals(off, made(BUDGET_ALERTS to IMPORTANCE_NONE))
    }

    @Test
    fun `notifications made quiet before an update stay quiet`() {
        val quiet = mapOf(BUDGET_ALERTS to IMPORTANCE_LOW, BANK_SMS to IMPORTANCE_LOW, SMS_SCAN to IMPORTANCE_LOW)

        assertEquals(quiet, made(BUDGET_ALERTS to IMPORTANCE_LOW))
    }

    @Test
    fun `turning off budget alerts later leaves the other channels as they are`() {
        val later = made(BUDGET_ALERTS to IMPORTANCE_NONE, BANK_SMS to IMPORTANCE_HIGH, SMS_SCAN to IMPORTANCE_LOW)

        assertEquals(
            mapOf(BUDGET_ALERTS to IMPORTANCE_NONE, BANK_SMS to IMPORTANCE_HIGH, SMS_SCAN to IMPORTANCE_LOW),
            later
        )
    }

    @Test
    fun `the channels are made on the phone`() {
        // Android's stand-in does nothing, so this only shows that making them runs through
        val manager = NotificationManager::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        var asked = 0
        val context = object : ContextWrapper(null) {
            override fun getSystemService(name: String): Any = manager.also { asked++ }
        }

        NotificationChannels.create(context)

        assertEquals(1, asked)
    }
}
