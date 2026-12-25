package io.github.youndie.mutant.continuity

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the gate passes over as no leap, and what beside it is still one (B-253). */
class EyeTest {
    private val eye = Eye(TALL)

    /** A page with [draw]'s colours on it. */
    private fun page(draw: (x: Int, y: Int) -> Int?): IntArray =
        IntArray(WIDE * TALL) { draw(it % WIDE, it / WIDE) ?: PAGE }

    /** A mosaic of blocks of 8 px in three colours, 40 px square, its corner at [left], 40. */
    private fun mosaic(left: Int) =
        page { x, y ->
            val col = (x - left).floorDiv(BLOCK)
            val row = (y - 40).floorDiv(BLOCK)
            if (col in 0..4 && row in 0..4) FILLS[(col * 2 + row * row) % FILLS.size] else null
        }

    /** A plate at the top with a drop [size] px wide under it, [gap] px of the page between them. */
    private fun plate(
        size: Int,
        gap: Int = 4,
    ) = page { x, y ->
        val top = 30 + gap
        FILLS[0].takeIf {
            (y in 10 until 30 && x in 20 until 220) || (y in top until top + size && x in 100 until 100 + size)
        }
    }

    private fun leap(
        a: IntArray,
        b: IntArray,
        drops: Boolean = false,
    ): Int {
        eye.look(a, b)
        return eye.leap(a, b, heat = false, reach = REACH, drops = drops).side
    }

    @Test
    fun `a mosaic goes as far as its edge and not as far as it is wide`() {
        assertTrue(leap(mosaic(60), mosaic(60 + REACH)) <= REACH)
        assertTrue(leap(mosaic(60), mosaic(60 - REACH)) <= REACH)
        assertTrue(leap(mosaic(60), mosaic(60 + 3 * REACH)) > REACH)
        // Going under the side of a list, too.
        val clipped = { left: Int -> mosaic(left).mapIndexed { i, c -> if (i % WIDE < 90) c else PAGE }.toIntArray() }
        assertTrue(leap(clipped(60), clipped(60 + REACH)) <= REACH)
    }

    @Test
    fun `a mosaic that comes or goes at once is a leap`() {
        val none = page { _, _ -> null }
        assertEquals(40, leap(none, mosaic(60)))
        assertEquals(40, leap(mosaic(60), none))
    }

    @Test
    fun `a drop that fell is no leap and all else that goes at once is one`() {
        val none = plate(0)
        assertTrue(leap(plate(16), none, drops = true) <= REACH)
        assertEquals(16, leap(plate(16), none))
        // Wider than any drop, hanging on its body, and come instead of gone.
        assertEquals(Eye.DROP + 1, leap(plate(Eye.DROP + 1), none, drops = true))
        assertEquals(16, leap(plate(16, gap = 0), none, drops = true))
        assertEquals(16, leap(none, plate(16), drops = true))
    }

    private companion object {
        const val TALL = 120
        const val BLOCK = 8

        /** Past a block's width, so that a step of it changes the whole of a mosaic. */
        const val REACH = 9
        const val PAGE = 0x201008
        val FILLS = intArrayOf(0x1BFFB4, 0xA04030, 0x7070E0)
    }
}
