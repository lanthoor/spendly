package dev.lanthoor.spendly.ui.screens.dashboard.race

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RaceModelTest {

    @Test
    fun `nothing in and nothing out makes them friends`() {
        assertEquals(RaceMood.FRIENDS, raceMood(income = 0L, expenses = 0L))
    }

    @Test
    fun `either one alone is still a race`() {
        assertEquals(RaceMood.EXPENSES_AHEAD, raceMood(income = 0L, expenses = 500L))
        assertEquals(RaceMood.COMFORTABLE, raceMood(income = 500L, expenses = 0L))
    }

    @Test
    fun `close starts just above 85 percent and ends when expenses pass income`() {
        assertEquals(RaceMood.COMFORTABLE, raceMood(income = 100_00L, expenses = 85_00L))
        assertEquals(RaceMood.CLOSE, raceMood(income = 100_00L, expenses = 85_01L))
        assertEquals(RaceMood.CLOSE, raceMood(income = 100_00L, expenses = 100_00L))
        assertEquals(RaceMood.EXPENSES_AHEAD, raceMood(income = 100_00L, expenses = 100_01L))
    }

    @Test
    fun `the one with more money is in front`() {
        val saving = racePositions(income = 100L, expenses = 20L)
        assertTrue(saving.tortoise > saving.hare)
        val overspent = racePositions(income = 100L, expenses = 300L)
        assertTrue(overspent.hare > overspent.tortoise)
    }

    @Test
    fun `the hare gets closer as more is spent but never passes`() {
        val spots = listOf(0L, 25L, 50L, 100L).map { racePositions(income = 100L, expenses = it) }
        assertEquals(spots.map { it.hare }.sorted(), spots.map { it.hare })
        assertTrue(spots.all { it.hare < it.tortoise })
    }

    @Test
    fun `a close race is the fastest`() {
        val close = racePace(RaceMood.CLOSE)
        assertTrue(close.groundSpeed > racePace(RaceMood.COMFORTABLE).groundSpeed)
        assertNotEquals(close, racePace(RaceMood.EXPENSES_AHEAD))
    }

    @Test
    fun `the bubble shows in full for a still picture`() {
        assertEquals(1f, bubbleScale(null), 0f)
        assertEquals(0f, bubbleScale(0f), 0f)
        assertEquals(1f, bubbleScale(1.2f), 0f)
    }

    @Test
    fun `the carrot rests before each bite and returns`() {
        assertEquals(0f, biteLift(time = 1f, seconds = 2f, top = 0.8f), 0f)
        assertEquals(1f, biteLift(time = 1.6f, seconds = 2f, top = 0.8f), 0.001f)
        assertEquals(0f, biteLift(time = 1.9999f, seconds = 2f, top = 0.8f), 0.001f)
    }

    @Test
    fun `the hills move with the ground, but slower, and start over without a jump`() {
        assertEquals(0f, hillShift(0f), 0f)
        assertEquals(-30f, groundShift(30f), 0.001f)
        assertEquals(-10f, hillShift(30f), 0.001f)
        // 450 units of running is one whole repeat of the hills
        assertEquals(hillShift(30f), hillShift(480f), 0.001f)
        generateSequence(0f) { it + 7.3f }.take(500).forEach { distance ->
            assertTrue(hillShift(distance) in -GROUND_REPEAT..0f)
            assertTrue(groundShift(distance) in -GROUND_REPEAT..0f)
        }
    }
}
