package io.github.youndie.mutant.continuity

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Refreshing again at any moment of the pill (B-248): the gate turns a movement back in its first frames only, and the pill
 * stands for a second. Every sixth frame of that second, and every one of its way back up into the line and past it.
 */
class PullTurnsTest {
    @Test
    fun `the tongue grows out of the pill at any moment of it`() {
        val refreshed = movements.first { it.name == "refreshed" }
        val wrong =
            ((0 until LEAVES step 6) + (LEAVES..GONE)).flatMap { turn ->
                watch(refreshed, Take(60, false, turnAt = turn)).wrong.map { "turned at frame $turn: $it" }
            }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n", prefix = "\n"))
    }

    private companion object {
        /** The frames, at 60 Hz, the pill starts back up at, 1000 ms, and is gone by, 1300. */
        const val LEAVES = 60
        const val GONE = 80
    }
}
