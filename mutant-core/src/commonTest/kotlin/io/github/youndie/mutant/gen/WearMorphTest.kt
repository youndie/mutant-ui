package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** B-243: a body goes over to itself of another wear by the length of its drips, on the slide's curve. */
class WearMorphTest {
    /** A body at one time of the kit, worn [calm]. */
    private class Worn(
        wide: Double,
        tall: Double,
        val seed: Int,
        calm: Double,
        key: String = "body",
    ) {
        val g = gen.instance(slot(wide, tall, calm), "$key/$seed")
        val frame = gen.frame(g, FieldCache(), AT + seed * 700, steadyWebs = true, layers = true)
        val shape = MorphShape.of(g, frame)

        fun drips(lengths: List<Drip>): List<Primitive> =
            gen.primitives(
                Instance(g.slot, g.k, g.bottomRadius, g.wave, g.shape, lengths, g.seed),
                AT + seed * 700,
                false,
            )
    }

    /** One way: from what is shown to [to], and the lengths it is at. */
    private class Way(
        val from: MorphShape,
        val lengths: List<Drip>,
        val to: Worn,
    ) {
        val field = FieldMorph()
        var now = lengths

        fun at(
            p: Double,
            past: Boolean = true,
        ): MorphFrame {
            val e = way(p)
            now = checkNotNull(dripsBetween(lengths, to.g.drips, e))
            val s = to.g.slot
            return field.draw(from, to.shape, 0.0, 0.0, s.w, s.h, p, e, null, MorphWear(to.drips(now), past))
        }
    }

    private fun each(what: (rest: Worn, calm: Worn, name: String) -> Unit) {
        for ((w, h) in listOf(96.0 to 48.0, 200.0 to 60.0, 288.0 to 160.0)) {
            for (seed in 0 until 3) {
                what(Worn(w, h, seed, 1.0), Worn(w, h, seed, .3), "$w by $h, $seed")
            }
        }
    }

    /** Where the ink ends under the middle of every drip, dp. */
    private fun feet(
        f: MorphFrame,
        g: Instance,
    ): List<Double> =
        g.drips.map { d ->
            f.contour.loops.maxOf { l ->
                (0 until l.size step 2)
                    .filter { abs(l[it] / 10.0 - d.x) < d.halfWidth }
                    .maxOfOrNull { l[it + 1] / 10.0 } ?: 0.0
            }
        }

    @Test
    fun `the two wears have the same drips but for their length and the same mosaic`() =
        each { a, b, name ->
            assertTrue(a.g.drips.isNotEmpty(), name)
            assertNotNull(dripsBetween(a.g.drips, b.g.drips, .5), name)
            assertEquals(a.g.mosaic.map { it.x to it.y }, b.g.mosaic.map { it.x to it.y }, name)
            assertTrue(
                a.g.drips.indices
                    .any { a.g.drips[it].maxLength > b.g.drips[it].maxLength + 1 },
                name,
            )
        }

    @Test
    fun `another body's drips are not gone over to`() {
        val a = Worn(200.0, 60.0, 0, 1.0).g.drips
        assertNull(dripsBetween(a, Worn(200.0, 60.0, 1, .3).g.drips, .5))
        assertNull(dripsBetween(a, Worn(140.0, 60.0, 0, .3).g.drips, .5))
        val aside =
            a.map { Drip(it.x + 1, it.halfWidth, it.maxLength, it.restLength, it.period, it.offset, it.u, it.drips) }
        assertNull(dripsBetween(a, aside, .5))
    }

    @Test
    fun `it starts as the one and ends as the other to the digit`() =
        each { a, b, name ->
            for ((from, to) in listOf(a to b, b to a)) {
                val way = Way(from.shape, from.g.drips, to)
                val start = way.at(0.0, past = false)
                assertEquals(from.frame.contour.toSvg(), start.contour.toSvg(), "$name: its start")
                assertEquals(from.frame.flowLines.toSvg(), start.flowLines.toSvg(), "$name: its lines at the start")
                val end = way.at(1.0)
                assertEquals(to.frame.contour.toSvg(), end.contour.toSvg(), "$name: its end")
                assertEquals(to.frame.flowLines.toSvg(), end.flowLines.toSvg(), "$name: its lines at the end")
            }
        }

    /** At 60 and 120 Hz, there and turned back at every frame. */
    @Test
    fun `no drip goes further in a frame than the curve takes it`() =
        each { a, b, name ->
            for (hz in listOf(60, 120)) {
                val step = 1000.0 / hz / SLIDE
                val frames = (1 / step).toInt() + 1

                fun run(
                    way: Way,
                    first: List<Double>,
                    until: Int,
                    what: String,
                ): List<Double> {
                    val far = way.lengths.zip(way.to.g.drips) { x, y -> abs(x.maxLength - y.maxLength) }.max()
                    var last = first
                    for (i in 1..until) {
                        val now = feet(way.at(minOf(1.0, i * step)), a.g)
                        val may = far * (way(minOf(1.0, i * step)) - way((i - 1) * step)) + LOOSE
                        val most = last.zip(now) { x, y -> abs(x - y) }.max()
                        assertTrue(most <= may, "$name at $hz Hz, $what, frame $i: $most dp, $may at most")
                        last = now
                    }
                    return last
                }
                for (turn in 1..frames step if (hz == 60) 1 else 3) {
                    val there = Way(a.shape, a.g.drips, b)
                    val at = run(there, feet(there.at(0.0), a.g), turn, "there")
                    val back = Way(checkNotNull(there.field.shape()), there.now, a)
                    run(back, at, frames, "turned at $turn")
                }
            }
        }

    /** The mosaic is the same one, so the side it squares off stays squared: nothing lets go of it on the way. */
    @Test
    fun `the side under the mosaic does not round off on the way`() =
        each { a, b, name ->
            val blocks = a.g.mosaic
            if (blocks.isEmpty()) return@each
            val way = Way(a.shape, a.g.drips, b)
            for (i in 0..10) {
                val f = way.at(i / 10.0)
                val set = checkNotNull(way.field.shape()).blocks.single()
                assertEquals(1.0, set.share, "$name at $i")
                assertEquals(blocks.size, set.blocks.size, "$name at $i")
                assertTrue(!f.contour.isEmpty)
            }
        }

    @Test
    fun `the flow lines change whole`() =
        each { a, b, name ->
            val way = Way(a.shape, a.g.drips, b)
            assertEquals(a.frame.flowLines.toSvg(), way.at(.3, past = false).flowLines.toSvg(), name)
            assertEquals(b.frame.flowLines.toSvg(), way.at(.3).flowLines.toSvg(), name)
        }

    private companion object {
        const val SLIDE = 330.0
        const val AT = 5_000.0

        /** Past the curve, dp: the lines' own rounding, and a drip that melts into the one beside it. */
        const val LOOSE = .6
        val gen = MutantGenerator("tape")

        fun way(p: Double) = 1 - (1 - p) * (1 - p)

        fun slot(
            w: Double,
            h: Double,
            calm: Double,
        ) = Slot(
            ox = 0.0,
            oy = 0.0,
            w = w,
            h = h,
            r = 12.0,
            over = 24 * (if (calm < 1) .4 + .6 * calm else 1.0),
            dripShare = .55,
            wobble = 1.0,
            round = false,
            calm = calm,
            dead = false,
            marks = true,
            edge = true,
            textZone = doubleArrayOf(-99.0, -99.0, 0.0, 0.0),
            cleanZone = doubleArrayOf(0.0, 0.0, 0.0, 0.0),
        )
    }
}
