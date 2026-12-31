package io.github.hawawaiee.simplegallery.slideshow.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideDeckTest {
    private fun SlideDeck.take(count: Int) = List(count) { indexAt(it.toLong()) }

    @Test
    fun `random order shows every photo exactly once per round`() {
        for (size in 1..40) for (seed in 0L..20L) {
            SlideDeck(size, SlideOrder.RANDOM, seed).take(size * 4).chunked(size).forEach { round ->
                assertEquals((0 until size).toList(), round.sorted())
            }
        }
    }

    @Test
    fun `same photo never appears twice in a row`() {
        for (size in 2..12) for (seed in 0L..300L) {
            SlideDeck(size, SlideOrder.RANDOM, seed).take(size * 20).zipWithNext { a, b ->
                assertNotEquals("size=$size seed=$seed", a, b)
            }
        }
    }

    @Test
    fun `each round is reshuffled`() {
        val rounds = SlideDeck(30, SlideOrder.RANDOM, 7).take(30 * 5).chunked(30)
        assertEquals(5, rounds.toSet().size)
    }

    @Test
    fun `different seeds give different orders`() {
        val orders = (0L until 50L).map { SlideDeck(30, SlideOrder.RANDOM, it).take(30) }
        assertEquals(50, orders.toSet().size)
    }

    @Test
    fun `going back or resuming gives the same photos`() {
        val forward = SlideDeck(9, SlideOrder.RANDOM, 3).take(50)
        val resumed = SlideDeck(9, SlideOrder.RANDOM, 3)
        for (position in 49 downTo 0) assertEquals(forward[position], resumed.indexAt(position.toLong()))
    }

    @Test
    fun `every photo is equally likely to come first`() {
        val counts = IntArray(5)
        for (seed in 0L until 5_000L) counts[SlideDeck(5, SlideOrder.RANDOM, seed).indexAt(0)]++
        counts.forEach { assertTrue("$it", it in 850..1150) }
    }

    @Test
    fun `sequential order wraps around`() {
        assertEquals(listOf(0, 1, 2, 0, 1), SlideDeck(3, SlideOrder.SEQUENTIAL, 9).take(5))
    }
}
