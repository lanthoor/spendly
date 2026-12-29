package dev.lanthoor.spendly.ui.components.scenes

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneModelTest {

    @Test
    fun `the same scene never comes twice in a row and every scene comes up`() {
        val picker = ScenePicker(Random(1))
        val picks = List(200) { picker.next() }

        picks.zipWithNext().forEach { (first, second) -> assertNotEquals(first, second) }
        assertEquals(Scene.entries.toSet(), picks.toSet())
    }

    @Test
    fun `the picture shrinks before it goes`() {
        assertEquals(150, pictureHeight(spare = 400, tallest = 150, shortest = 80))
        assertEquals(100, pictureHeight(spare = 100, tallest = 150, shortest = 80))
        assertEquals(0, pictureHeight(spare = 79, tallest = 150, shortest = 80))
        assertEquals(0, pictureHeight(spare = -20, tallest = 150, shortest = 80))
    }

    @Test
    fun `a movement starts, eases and ends`() {
        assertEquals(0f, between(0f, start = 1f, end = 3f), 0.001f)
        assertEquals(0.5f, between(2f, start = 1f, end = 3f), 0.001f)
        assertEquals(1f, between(SCENE_SECONDS, start = 1f, end = 3f), 0.001f)
    }

    @Test
    fun `juggled carrots move, then one lands on the shell and two in the paws`() {
        assertNotEquals(juggledCarrot(0, 0f), juggledCarrot(0, 0.3f))
        assertFalse(hasLanded(3f))
        assertTrue(hasLanded(SCENE_SECONDS))

        val settled = List(3) { juggledCarrot(it, SCENE_SECONDS) }
        assertEquals(settled, List(3) { juggledCarrot(it, 4f) })
        assertEquals(Spot(160f, 68f), settled[2])
        assertEquals(settled[0].y, settled[1].y, 0.001f)
    }
}
