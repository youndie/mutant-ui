package io.github.youndie.mutant.gen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-267: which holes narrower than 5 dp a body shows. A running one shows them all, by paths as by the shader, which draws from the
 * field; a still leaves them out, as the engine does; one that may be joined has none, in the lines nor in the field (B-231).
 */
class FieldHolesTest {
    private fun frames(
        cache: () -> FieldCache,
        steady: Boolean,
        paths: Boolean = true,
        layers: Boolean = false,
        look: (at: String, frame: BodyFrame, field: IsoLines) -> Unit,
    ) {
        for (cassette in 0 until 24) {
            val gen = MutantGenerator("$cassette")
            for (slot in slots) {
                val g = gen.instance(slot, "holes")
                val its = cache()
                for (tick in 0 until TICKS) {
                    val t = 5_000 + tick * TICK_MS
                    val heat = if (tick % 4 == 3) 1.0 else 0.0
                    val f = gen.frame(g, its, t, heat, steadyWebs = steady, paths = paths, layers = layers)
                    look("cassette $cassette, ${slot.w} wide, at $t", f, march(f.field, 0.0))
                }
            }
        }
    }

    private fun IsoLines.small() = (0 until count).count { holeWidth(it) < MIN_HOLE }

    @Test
    fun aRunningBodyDrawsEveryHoleOfItsField() {
        for (layers in listOf(false, true)) {
            var small = 0
            frames(::FieldCache, steady = true, layers = layers) { at, f, field ->
                assertEquals(bodyOutline(field, 0.0).toSvg(), f.contour.toSvg(), at)
                small += field.small()
            }
            assertTrue(small > SEEN, "only $small small holes to look at")
        }
    }

    @Test
    fun aStillLeavesThemOut() {
        var small = 0
        frames(::FieldCache, steady = false) { at, f, field ->
            assertEquals(smoothPath(field, OUTLINE_STEP, MIN_HOLE).toSvg(), f.contour.toSvg(), at)
            small += field.small()
        }
        assertTrue(small > SEEN, "only $small small holes to look at")
    }

    @Test
    fun oneThatMayBeJoinedHasNone() {
        for (paths in listOf(true, false)) {
            frames({ FieldCache().also { it.joinRadius = JOIN } }, steady = true, paths = paths) { at, f, field ->
                assertEquals(0, field.small(), at)
                if (paths) assertEquals(smoothPath(field, OUTLINE_STEP).toSvg(), f.contour.toSvg(), at)
            }
        }
    }

    @Test
    fun norHasOneOnItsWayWhereItMayBeJoined() {
        for (cassette in 0 until 24) {
            val gen = MutantGenerator("$cassette")
            val (from, to) =
                slots.take(2).map { slot ->
                    val g = gen.instance(slot, "holes")
                    MorphShape
                        .of(g, gen.frame(g, FieldCache().also { it.joinRadius = JOIN }, 5_000.0, steadyWebs = true))
                }
            val field = FieldMorph().also { it.joinRadius = JOIN }
            for (step in 0..STEPS) {
                val p = step.toDouble() / STEPS
                val e = 1 - (1 - p) * (1 - p)
                val w = from.w + (to.w - from.w) * e
                val h = from.h + (to.h - from.h) * e
                val moment = field.draw(from, to, 0.0, 0.0, w, h, p, e)
                val lines = march(moment.body.field, 0.0)
                assertEquals(
                    smoothPath(lines, OUTLINE_STEP).toSvg(),
                    moment.contour.toSvg(),
                    "cassette $cassette, step $step",
                )
            }
        }
    }

    private companion object {
        const val STEPS = 20
        const val TICKS = 8
        const val SEEN = 50
        const val JOIN = 10.0

        /** A card, a wide one and a button, with the drips of a running body. */
        val slots =
            listOf(180.0 to 56.0, 328.0 to 80.0, 120.0 to 48.0).map { (w, h) -> JoinScene.slot(w, h, 10.0, 24.0) }
    }
}
