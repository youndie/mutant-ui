package io.github.youndie.mutant.gen

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-287: a tick's frame makes its field, its outline and little else. An iPhone at 120 Hz loses a frame beside most of the
 * collections of Kotlin/Native's, and three quarters of what they had to collect were arrays as long as the grid that a line was
 * walked in and that were let go at once.
 */
class FrameGarbageTest {
    private val gen = MutantGenerator("garbage")
    private val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean

    private fun slot(
        w: Double,
        h: Double,
    ) = Slot(
        ox = 0.0,
        oy = 0.0,
        w = w,
        h = h,
        r = 14.0,
        over = 20.0,
        dripShare = .55,
        wobble = 1.0,
        round = false,
        calm = 1.0,
        dead = false,
        marks = true,
        edge = true,
        textZone = doubleArrayOf(16.0, 16.0, 60.0, 12.0),
        cleanZone = doubleArrayOf(14.0, 14.0, 64.0, 16.0),
    )

    @Test
    fun `a tick makes its field and its lines and nothing as long as the grid beside them`() {
        for ((w, h) in listOf(328.0 to 84.0, 212.0 to 600.0)) {
            val g = gen.instance(slot(w, h), "body $w")
            val cache = FieldCache()
            var made = 0L
            var field = 0
            // Two ticks through every phase first: the cache and the arrays that stay are theirs.
            for (tick in 0 until 24) {
                val before = threads.currentThreadAllocatedBytes
                field =
                    gen
                        .frame(g, cache, 5_000.0 + TICK_MS * tick, steadyWebs = true)
                        .field.values.size *
                    Float.SIZE_BYTES
                if (tick >= 8) made += threads.currentThreadAllocatedBytes - before
            }
            val a = made / 16
            assertTrue(a > field, "the field itself is seen: $a bytes a tick, $field of them the field")
            println("GARBAGE $w x $h: $a a tick, its field $field")
            assertTrue(a < field + LINES, "a $w x $h body makes $a bytes a tick, its field $field")
        }
    }

    private companion object {
        /** The outline, the highlight, the flow lines and the drips of either body, bytes: some 70 000. The grid's were 2 MB. */
        const val LINES = 100_000
    }
}
