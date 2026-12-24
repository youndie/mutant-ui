package io.github.youndie.mutant.surface

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-225: what of a change of length runs, and what the picture takes at once. */
class LeapAxisTest {
    private val axis = LeapAxis()

    private fun more(now: Double) = axis.moreNow(now, false)

    private fun near(now: Double) = axis.nearNow(now, false)

    @Test
    fun `a change by itself runs out over 330 ms`() {
        axis.change(100.0, 0.0, 1_000.0, false)
        assertEquals(-100.0, more(1_000.0))
        assertEquals(-25.0, more(1_165.0))
        assertTrue(axis.runs(1_329.0, false))
        assertTrue(!axis.runs(1_330.0, false))
        assertEquals(0.0, abs(more(1_330.0)))
    }

    @Test
    fun `a length on the move adds nothing after its first step`() {
        axis.change(3.0, 0.0, 1_000.0, false)
        for (i in 1..30) {
            axis.change(3.0, 0.0, 1_000.0 + 16 * i, false)
            assertTrue(abs(more(1_000.0 + 16 * i)) <= 3)
        }
        assertEquals(0.0, abs(more(1_480.0)))
    }

    @Test
    fun `the other way or after a frame's rest it is a change by itself`() {
        axis.change(100.0, 0.0, 1_000.0, false)
        axis.change(-100.0, 0.0, 1_016.0, false)
        val left = 1 - 16 / 330.0
        assertEquals(100 - 100 * left * left, more(1_016.0), 1e-9)
        val later = 1_016.0 + 51
        val was = more(later)
        axis.change(-40.0, 0.0, later, false)
        assertEquals(was + 40, more(later), 1e-9)
        axis.change(-40.0, 0.0, later + 50, false)
        assertTrue(more(later + 50) < was + 40)
    }

    @Test
    fun `the one box stays in the other`() {
        // Grown about its middle, the near side goes half the way.
        axis.change(100.0, -50.0, 1_000.0, false)
        assertEquals(50.0, near(1_000.0))
        // Carried off by a scroll, it is held at an end.
        val far = LeapAxis().apply { change(100.0, -700.0, 1_000.0, false) }
        assertEquals(100.0, far.nearNow(1_000.0, false))
        val back = LeapAxis().apply { change(-100.0, 700.0, 1_000.0, false) }
        assertEquals(-100.0, back.nearNow(1_000.0, false))
        val other = LeapAxis().apply { change(100.0, 700.0, 1_000.0, false) }
        assertEquals(0.0, abs(other.nearNow(1_000.0, false)))
    }

    @Test
    fun `a length that stays runs nothing though it is moved`() {
        axis.change(0.0, 40.0, 1_000.0, false)
        assertTrue(!axis.runs(1_000.0, false))
    }

    @Test
    fun `stepped it goes by the steps`() {
        axis.change(100.0, 0.0, 1_000.0, true)
        val seen = (0..329).map { axis.moreNow(1_000.0 + it, true) }.toSet()
        assertTrue(seen.size in 3..5, "$seen")
    }
}
