package dev.lanthoor.spendly.data.repository

import android.content.Context
import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenLockRepositoryImplTest {
    private val asked = mutableListOf<String>()
    private val phoneThatCantSay = object : ContextWrapper(null) {
        override fun getSystemService(name: String): Any? {
            asked += name
            return null
        }
    }

    @Test
    fun `a phone that can't say counts as protected, so the app stays locked`() {
        assertTrue(ScreenLockRepositoryImpl(phoneThatCantSay).hasScreenLock())
        assertEquals(listOf(Context.KEYGUARD_SERVICE), asked)
    }
}
