package dev.lanthoor.spendly.ui.screens.dashboard.race

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GaitTest {

    @Test
    fun `wrap keeps the fraction, also below zero`() {
        assertEquals(0.25f, wrap(3.25f), 0.0001f)
        assertEquals(0.75f, wrap(-0.25f), 0.0001f)
    }

    @Test
    fun `a leg reaches a foot that is close enough`() {
        val leg = solveLeg(0f, 0f, 3f, 9f, 6f, 6f, 1f)
        assertEquals(3f, leg.footX, 0.01f)
        assertEquals(9f, leg.footY, 0.01f)
    }

    @Test
    fun `a leg stretches towards a foot that is too far away`() {
        val leg = solveLeg(0f, 0f, 0f, 50f, 6f, 6f, 1f)
        assertTrue(leg.footY in 11f..12f)
    }

    @Test
    fun `a foot stays on the ground first and is lifted after that`() {
        assertEquals(0f, footStep(0.3f, 0.6f, 5f, -5f, 4f).height, 0f)
        assertTrue(footStep(0.8f, 0.6f, 5f, -5f, 4f).height < 0f)
    }

    @Test
    fun `strides repeat without a jump`() {
        HareGait.entries.forEach { gait ->
            val start = harePose(gait, 0f)
            val end = harePose(gait, 0.99999f)
            assertEquals(start.bodyY, end.bodyY, 0.01f)
            assertEquals(start.near.hind.footX, end.near.hind.footX, 0.05f)
        }
        assertEquals(tortoiseLeg(0f, false).footX, tortoiseLeg(0.99999f, false).footX, 0.05f)
    }
}
