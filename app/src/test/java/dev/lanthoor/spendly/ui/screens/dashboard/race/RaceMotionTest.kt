package dev.lanthoor.spendly.ui.screens.dashboard.race

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RaceMotionTest {
    @Test
    fun `the bubble shows in full for a still picture`() {
        assertEquals(1f, bubbleScale(null), 0f)
        assertEquals(0f, bubbleScale(0f), 0f)
        assertEquals(1f, bubbleScale(1.2f), 0f)
    }

    @Test
    fun `the bubble pops a little too large and shrinks away`() {
        assertTrue(bubbleScale(0.22f * 2.4f) > 1.1f)
        assertTrue(bubbleScale(0.25f * 2.4f) in 1f..1.12f)
        assertEquals(0.5f, bubbleScale(0.95f * 2.4f), 0.01f)
    }

    @Test
    fun `the carrot rests before each bite and returns`() {
        assertEquals(0f, biteLift(time = 1f, seconds = 2f, top = 0.8f), 0f)
        assertEquals(1f, biteLift(time = 1.6f, seconds = 2f, top = 0.8f), 0.001f)
        assertEquals(0f, biteLift(time = 1.9999f, seconds = 2f, top = 0.8f), 0.001f)
    }

    @Test
    fun `a pulse goes up and down once`() {
        assertEquals(listOf(0f, 1f, 0f), listOf(0f, 1f, 2f).map { Math.round(pulse(it, 2f) * 100) / 100f })
        assertEquals(1f, riseAndFall(0.4f, peak = 0.4f), 0.001f)
        assertEquals(0.5f, riseAndFall(0.2f, peak = 0.4f), 0.001f)
        assertEquals(0f, riseAndFall(1f, peak = 0.4f), 0f)
    }

    @Test
    fun `a heart appears, floats up and fades out`() {
        val moments = (0 until 34).map { heartMoment(it / 10f) }
        assertEquals(HeartMoment(rise = 0f, growth = 0.3f, alpha = 0f), moments.first())
        assertEquals(moments.map { it.rise }.sorted(), moments.map { it.rise })
        assertTrue(moments.all { it.alpha in 0f..1f && it.growth in 0.3f..1f })
        assertEquals(1f, heartMoment(1.7f).alpha, 0f)
        assertTrue(moments.last().alpha < 0.1f)
    }

    @Test
    fun `eyes are open except for a short blink`() {
        val open = (0 until 360).map { eyeOpen(it / 100f) }
        assertTrue(open.count { it == 1f } > 330)
        assertTrue(open.min() < 0.2f)
    }

    @Test
    fun `amounts sit centred above their animals`() {
        val places = placeCallouts(1000, 10, tortoiseTarget = 700f, hareTarget = 200f, tortoiseWidth = 100, hareWidth = 80)
        assertEquals(CalloutPlaces(tortoise = 650f, hare = 160f), places)
    }

    @Test
    fun `amounts never overlap or leave the card`() {
        for (tortoise in 0..1000 step 50) {
            for (hare in 0..1000 step 50) {
                val places = placeCallouts(1000, 10, tortoise.toFloat(), hare.toFloat(), 300, 260)
                val gap = if (tortoise < hare) {
                    places.hare - places.tortoise - 300
                } else {
                    places.tortoise - places.hare - 260
                }
                assertTrue("$tortoise $hare: $places", gap >= 10f)
                assertTrue("$tortoise $hare: $places", places.tortoise in 0f..700f && places.hare in 0f..740f)
            }
        }
    }

    @Test
    fun `amounts too wide for the card stay side by side`() {
        val places = placeCallouts(300, 10, tortoiseTarget = 200f, hareTarget = 100f, tortoiseWidth = 200, hareWidth = 180)
        assertEquals(CalloutPlaces(tortoise = 190f, hare = 0f), places)
    }
}
