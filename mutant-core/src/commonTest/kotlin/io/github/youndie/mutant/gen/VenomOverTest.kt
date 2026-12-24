package io.github.youndie.mutant.gen

import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.components.VENOM_OVER
import io.github.youndie.mutant.components.VenomRun
import io.github.youndie.mutant.gen.goldens.GoldenVenom
import io.github.youndie.mutant.gen.goldens.goldenVenom
import io.github.youndie.mutant.tokens.MutantMotion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** B-246: the venom is the engine's but while it takes hold, lets the old pill go and narrows at the new one. */
class VenomOverTest {
    private fun shapes(
        case: GoldenVenom,
        p: Double,
        over: Double,
    ): String =
        with(case) {
            MutantGenerator("5")
                .venomShapes(slot[0], slot[1], slot[2], slot[3], slot[4], key, from(), p, over)
                .written()
        }

    private fun GoldenVenom.from() = VenomFrom(from[0], from[1], from[2], from[3])

    private fun VenomShapes.written(): String =
        fat.joinToString("\n") {
            when (it) {
                is VenomPart.Stroke -> it.path.toSvg()
                is VenomPart.Circle -> "${it.cx} ${it.cy} ${it.r}"
                is VenomPart.Rect -> "${it.x} ${it.y} ${it.width} ${it.height} ${it.radius}"
            }
        } + thin.joinToString("\n", prefix = "\n") { it.toSvg() } + full + vertical

    @Test
    fun `before it takes hold and between its changes and after them it is the engine's`() {
        for (case in goldenVenom) {
            // The first lash catches at .19 at the earliest and the last at .43; the old pill goes from .588 to .67 on.
            for (p in listOf(0..18, 55..58, 92..100).flatten().map { it / 100.0 }) {
                assertEquals(shapes(case, p, 0.0), shapes(case, p, VENOM_OVER), "${case.name} at $p")
            }
            for (p in listOf(.22, .68, .82)) {
                assertNotEquals(shapes(case, p, 0.0), shapes(case, p, VENOM_OVER), "${case.name} at $p")
            }
        }
    }

    /** `steppedMotion` draws the run at 24 a second as the design has it, and its shapes are the design's too. */
    @Test
    fun `a run goes over on every frame and is the engine's in steps`() {
        for (case in goldenVenom) {
            for (steps in listOf(false, true)) {
                val run = VenomRun(0, case.slot[4])
                run.key = case.key
                run.cassette = "5"
                run.steps = steps
                val to = case.slot.copyOf(4)
                val old = doubleArrayOf(to[0] + case.from[0], to[1] + case.from[1], to[2], to[3])
                run.slot = { if (it == 0) old else to }
                run.pressAt(case.from[2].toFloat(), case.from[3].toFloat())
                val clock = MutantClock(startMs = 0.0)
                run.follow(1, 0.0, still = false)
                // In steps too, a moment while it takes hold: the fourth of 41.67 ms.
                clock.setTime(.25 * MutantMotion.VENOM_MS)
                val (p, drawn) = checkNotNull(run.now(clock, 1))
                val over = if (steps) 0.0 else VENOM_OVER
                assertEquals(shapes(case, p, over), drawn.written(), "${case.name}, in steps $steps, at $p")
            }
        }
    }
}
