package io.github.hawawaiee.simplegallery.slideshow.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TransitionTest {
    @Test
    fun `incoming photo always settles at the default pose`() {
        Transition.entries.forEach { assertEquals(it.name, LayerPose(), it.incoming(1f)) }
    }

    @Test
    fun `outgoing photo starts at the default pose`() {
        // -0f와 0f를 같게 보기 위해 값으로 비교한다.
        (Transition.entries - Transition.NONE).forEach {
            val pose = it.outgoing(0f)
            assertEquals(it.name, 1f, pose.alpha, 0f)
            assertEquals(it.name, 1f, pose.scale, 0f)
            assertEquals(it.name, 0f, pose.shiftX, 0f)
            assertEquals(it.name, 0f, pose.rotation + pose.rotationY + pose.blur, 0f)
        }
    }

    @Test
    fun `random resolves to a real effect and is stable per position`() {
        val seen = (0L until 200L).map { position ->
            val effect = Transition.RANDOM.resolve(1, position)
            assertNotEquals(Transition.RANDOM, effect)
            assertNotEquals(Transition.NONE, effect)
            assertEquals(effect, Transition.RANDOM.resolve(1, position))
            effect
        }
        assertEquals(Transition.entries.size - 2, seen.toSet().size)
    }
}
