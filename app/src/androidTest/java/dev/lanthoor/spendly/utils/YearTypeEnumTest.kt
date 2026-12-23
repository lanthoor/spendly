package dev.lanthoor.spendly.utils

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

import dev.lanthoor.spendly.core.model.preferences.YearType

/**
 * Instrumented tests for YearType enum.
 *
 * Tests reading the stored value back.
 * Pattern: methodName_inputCondition_expectedResult
 */
@RunWith(AndroidJUnit4::class)
class YearTypeEnumTest {

    @Test
    fun yearType_fromString_parsesCorrectly() {
        assertEquals(YearType.CALENDAR, YearType.fromString("CALENDAR"))
        assertEquals(YearType.FINANCIAL, YearType.fromString("FINANCIAL"))
        assertNull(YearType.fromString("INVALID"))
    }

    @Test
    fun yearType_fromStringOrDefault_usesDefaultForInvalid() {
        assertEquals(YearType.CALENDAR, YearType.fromStringOrDefault("INVALID"))
        assertEquals(
            YearType.FINANCIAL,
            YearType.fromStringOrDefault("INVALID", YearType.FINANCIAL)
        )
        assertEquals(YearType.CALENDAR, YearType.fromStringOrDefault("CALENDAR"))
    }
}
