package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-236: one body becoming another, a step of [STEPS] at a time, about a frame each. What is asked is what an eye would see:
 * that it starts as the one and ends as the other, is one piece on the way, and goes no further in a step than the curve.
 */
class FieldMorphTest {
    /** A pair of slots, [name]d, the second's corner at 0, 0 and the first's [x], [y] dp from it. */
    private class Way(
        val name: String,
        val a: Slot,
        val b: Slot,
        val x: Double,
        val y: Double,
    ) {
        /** The furthest a side goes, dp. */
        val far = listOf(x, y, x + a.w - b.w, y + a.h - b.h).maxOf { abs(it) }

        /** How far a side goes in step [i] by the curve, dp. */
        fun side(i: Int): Double = far * (sq(1 - (i - 1.0) / STEPS) - sq(1 - i.toDouble() / STEPS))

        /** How far the end of the longest drip goes in it, drawn up or let down. */
        fun drip(i: Int): Double {
            val before = 1 - 2 * (i - 1.0) / STEPS
            val after = 1 - 2 * i.toDouble() / STEPS
            return if (i <= STEPS / 2) a.over * (sq(before) - sq(after)) else b.over * (sq(before + 1) - sq(after + 1))
        }

        private fun sq(v: Double) = v * v

        fun back() = Way("$name back", b, a, -x, -y)
    }

    private val ways =
        listOf(
            Way("a fab to a card", FAB, slot(288.0, 160.0, 10.0, 24.0), 232.0, 300.0),
            Way("a chip to a card", CHIP, slot(288.0, 160.0, 10.0, 24.0), 0.0, 0.0),
            Way("a button to a sheet", slot(120.0, 48.0, 12.0, 24.0), slot(390.0, 420.0, 14.0, 28.0), 40.0, 90.0),
            Way("round to square", DOT, slot(360.0, 200.0, 10.0, 24.0), 156.0, 76.0),
        ).flatMap { listOf(it, it.back()) }

    private class Run(
        way: Way,
        seed: Int,
        bare: Boolean = false,
    ) {
        private val a = body(way.a, "${way.name}/$seed/a", seed)
        private val b = body(way.b, "${way.name}/$seed/b", seed)
        private val way = way
        val from = MorphShape.of(a.first, a.second).let { if (bare) it.bare() else it }
        val to = MorphShape.of(b.first, b.second).let { if (bare) it.bare() else it }
        val first = a.second
        val second = b.second
        val field = FieldMorph()

        fun at(
            step: Int,
            from: MorphShape = this.from,
            to: MorphShape? = this.to,
        ): MorphFrame {
            val p = step.toDouble() / STEPS
            val e = 1 - (1 - p) * (1 - p)
            val w = way.a.w + (way.b.w - way.a.w) * e
            val h = way.a.h + (way.b.h - way.a.h) * e
            return field.draw(from, to, way.x * (1 - e), way.y * (1 - e), w, h, p, e)
        }
    }

    @Test
    fun `it starts as the one body and ends as the other to the digit`() {
        for (way in ways) {
            for (seed in 0 until SEEDS) {
                val run = Run(way, seed)
                val start = run.field.draw(run.from, run.to, 0.0, 0.0, way.a.w, way.a.h, 0.0, 0.0)
                assertSame(run.first, start, "$seed, ${way.name}: its start")
                assertSame(run.second, run.at(STEPS), "$seed, ${way.name}: its end")
            }
        }
    }

    @Test
    fun `while what it comes to is not built it stands as it was`() {
        val run = Run(ways[0], 0)
        val alone = run.field.draw(run.from, null, 0.0, 0.0, FAB.w, FAB.h, 0.0, 0.0)
        assertSame(run.first, alone, "alone")
    }

    /** What is not the piece itself is what a body has at rest too: a drop let go, and a hole between two of its drips. */
    @Test
    fun `it is one closed piece at every step`() {
        for (way in ways) {
            for (seed in 0 until SEEDS) {
                val bare = Run(way, seed, bare = true)
                val run = Run(way, seed)
                for (i in 0..STEPS) {
                    assertEquals(
                        1,
                        bare
                            .at(i)
                            .contour.loops.size,
                        "$seed, ${way.name} at step $i",
                    )
                    val all = outline(run.at(i).contour)
                    val piece = all.lines.maxBy { it.size }
                    for (l in all.lines) {
                        if (l === piece) continue
                        assertTrue(across(l) <= DROP, "$seed, ${way.name} at step $i has a piece ${across(l)} dp wide")
                    }
                }
            }
        }
    }

    /** With no drips a side keeps to the curve, its mosaic squared off little by little. */
    @Test
    fun `no line goes further in a step than the curve`() = steps(bare = true) { way, i -> way.side(i) + LOOSE }

    /** With them there is one thing more: a web between two drips opens or shuts whole, as it does in a body at rest. */
    @Test
    fun `with drips no line goes further in a step than the curve and a web`() =
        steps(bare = false) { way, i -> way.side(i) + way.drip(i) + MIN_HOLE }

    private fun steps(
        bare: Boolean,
        may: (Way, Int) -> Double,
    ) {
        for (way in ways) {
            for (seed in 0 until SEEDS) {
                val run = Run(way, seed, bare)
                var last = outline(run.at(0).contour)
                for (i in 1..STEPS) {
                    val now = outline(run.at(i).contour)
                    val moved = last.movedTo(now, 1.0)
                    assertTrue(
                        moved <= may(way, i),
                        "$seed, ${way.name}, bare $bare, at step $i moved by $moved dp, ${may(way, i)} at most",
                    )
                    last = now
                }
            }
        }
    }

    @Test
    fun `the first's drips and lines are gone by the middle and the second's not yet there`() {
        for (way in ways) {
            for (seed in 0 until SEEDS) {
                val run = Run(way, seed)
                val f = run.at(STEPS / 2)
                val lowest = outline(f.contour).lines.maxOf { l -> (1 until l.size step 2).maxOf { l[it] } }
                assertTrue(lowest <= f.y + f.h + BULGE, "$seed, ${way.name}: ${lowest - f.y - f.h} dp under its slot")
                assertTrue(f.flowLines.isEmpty)
            }
        }
    }

    @Test
    fun `turned at any step it goes on from the picture it showed`() {
        for (way in ways.take(4)) {
            val run = Run(way, 1)
            val back = way.back()
            for (i in 0..STEPS step 2) {
                val was = run.at(i)
                val shape = checkNotNull(run.field.shape())
                assertEquals(was.w, shape.w)
                val turned = FieldMorph().draw(shape, run.from, was.x, was.y, was.w, was.h, 0.0, 0.0)
                assertSame(outline(was.contour), outline(turned.contour), "${back.name} from step $i")
                assertEquals(was.flowLines.loops.size, turned.flowLines.loops.size)
            }
        }
    }

    /** The lines' middles go with the slot, their sizes stay; so do the drips' and the outline's reach (B-225). */
    @Test
    fun `dragged from 200 to 400 dp nothing goes further in a frame than the edge`() {
        for (seed in 0 until SEEDS) {
            val (g, frame) = body(slot(200.0, 120.0, 10.0, 24.0), "drag/$seed", seed)
            val shape = MorphShape.of(g, frame)
            val field = FieldMorph()

            fun boxes(f: MorphFrame) =
                f.flowLines.loops.map { l ->
                    val xs = l.filterIndexed { i, _ -> i % 2 == 0 }
                    val ys = l.filterIndexed { i, _ -> i % 2 == 1 }
                    listOf(xs.min(), xs.max(), ys.min(), ys.max()).map { it / 10.0 }
                }

            fun foot(f: MorphFrame) = f.contour.loops.maxOf { l -> l.filterIndexed { i, _ -> i % 2 == 1 }.max() } / 10.0
            var was = field.draw(shape, null, 0.0, 0.0, 200.0, 120.0, 0.0, 0.0)
            val foot = foot(was)
            for (i in 1..60) {
                val now = field.draw(shape, null, 0.0, 0.0, 200 + 200 * i / 60.0, 120.0, 0.0, 0.0)
                val a = boxes(was)
                val b = boxes(now)
                assertEquals(a.size, b.size)
                for (n in a.indices) {
                    for (side in 0..3) {
                        assertTrue(
                            abs(b[n][side] - a[n][side]) <= 200 / 60.0 + .2,
                            "$seed, step $i: $a, $b",
                        )
                    }
                }
                assertTrue(abs(foot(now) - foot) <= 1.5, "$seed, step $i: a drip ends at ${foot(now)}, was $foot")
                was = now
            }
        }
    }

    @Test
    fun `a line the stretch brings under the words is gone and the others stand`() {
        val (g, frame) = body(slot(240.0, 140.0, 10.0, 24.0), "zone", 1)
        val shape = MorphShape.of(g, frame)
        val field = FieldMorph()

        fun lines(zone: DoubleArray?) =
            field
                .draw(shape, null, 0.0, 0.0, 240.0, 140.0, 0.0, 0.0, zone)
                .flowLines.loops
                .map { it.toList() }
        val all = lines(null)
        assertTrue(all.size > 1)
        val xs = all[0].filterIndexed { i, _ -> i % 2 == 0 }.map { it / 10.0 }
        val ys = all[0].filterIndexed { i, _ -> i % 2 == 1 }.map { it / 10.0 }
        val zone = doubleArrayOf(xs.min() - 2, ys.min() - 2, xs.max() - xs.min() + 4, ys.max() - ys.min() + 4)
        val left = lines(zone)
        assertTrue(all[0] !in left && left.isNotEmpty() && left.any { it in all })
        assertEquals(all, lines(doubleArrayOf(-99.0, -99.0, 0.0, 0.0)))
    }

    @Test
    fun `a mosaic goes with its side in one piece`() {
        val g = gen.instance(slot(200.0, 120.0, 10.0, 24.0), "m")
        val blocks = listOf(Block(100.0, 20.0, 8.0), Block(100.0, 28.0, 4.0))
        val s = Stretched(MorphShape.of(g, frame(g, 0)), 300.0, 240.0)
        val (top, none) = s.shift(MosaicSide.Top, blocks, 300.0, 240.0)
        assertEquals(0.0, none)
        assertTrue(top > 0 && top < 100, "$top")
        val (still, down) = s.shift(MosaicSide.Left, blocks, 300.0, 240.0)
        assertEquals(0.0, still)
        assertTrue(down > 0 && down < 120, "$down")
        assertEquals(100.0 to down, s.shift(MosaicSide.Right, blocks, 300.0, 240.0))
    }

    @Test
    fun `a slot is stretched between its corners and a corner shrinks only for want of room`() {
        val long = Stretch(100.0, 300.0, 20.0, 1.0)
        for (x in listOf(-5.0, 0.0, 20.0)) assertEquals(x, long.back(x))
        for (x in listOf(280.0, 300.0, 305.0)) assertEquals(x - 200, long.back(x))
        assertEquals(50.0, long.back(150.0))
        for (x in 0..100 step 5) assertEquals(x.toDouble(), long.back(long.put(x.toDouble())), 1e-9)
        val g = gen.instance(DOT, "d")
        val shape = MorphShape.of(g, frame(g, 0))
        assertEquals(24.0, shape.corner)
        assertEquals(1.0, Stretched(shape, 200.0, 100.0).small)
        assertEquals(1.5, Stretched(shape, 200.0, 32.0).small)
    }

    private fun assertSame(
        body: BodyFrame,
        now: MorphFrame,
        what: String,
    ) {
        assertEquals(body.contour.toSvg(), now.contour.toSvg(), what)
        assertEquals(body.highlight.toSvg(), now.highlight.toSvg(), "$what, the highlight")
        assertEquals(body.flowLines.toSvg(), now.flowLines.toSvg(), "$what, the flow lines")
    }

    private fun assertSame(
        was: Outline,
        now: Outline,
        what: String,
    ) {
        assertEquals(was.lines.size, now.lines.size, what)
        val off = was.awayFrom(now, SAME) + now.awayFrom(was, SAME)
        assertTrue(off.isEmpty(), "$what differs at ${off.firstOrNull()}")
    }

    private fun across(l: DoubleArray): Double {
        val xs = l.indices.filter { it % 2 == 0 }.map { l[it] }
        val ys = l.indices.filter { it % 2 == 1 }.map { l[it] }
        return max(xs.max() - xs.min(), ys.max() - ys.min())
    }

    private companion object {
        /** A frame of 330 ms at 60 Hz. */
        const val STEPS = 20
        const val SEEDS = 3

        /** Two lines nearer than this, dp, are one: the coordinates are written in tenths. */
        const val SAME = .2

        /** The most a drop or a hole between two drips is across, dp: 15.5 was seen. */
        const val DROP = 16.0

        /** Past the curve, dp: the wobble and the squares of a mosaic, on their own way: .8 was seen. */
        const val LOOSE = 1.0

        /** How far under its slot a body with no drip bulges, dp. */
        const val BULGE = 5.0

        val gen = MutantGenerator("tape")
        val FAB = slot(56.0, 56.0, 16.0, 24.0)
        val CHIP = slot(96.0, 32.0, 16.0, 16.0)
        val DOT = slot(48.0, 48.0, 99.0, 0.0, round = true, wobble = .35)

        fun slot(
            w: Double,
            h: Double,
            r: Double,
            over: Double,
            round: Boolean = false,
            wobble: Double = 1.0,
        ) = Slot(
            ox = 0.0,
            oy = 0.0,
            w = w,
            h = h,
            r = minOf(r, w / 2, h / 2),
            over = over,
            dripShare = .55,
            wobble = wobble,
            round = round,
            calm = 1.0,
            dead = false,
            marks = true,
            edge = true,
            textZone = doubleArrayOf(-99.0, -99.0, 0.0, 0.0),
            cleanZone = doubleArrayOf(0.0, 0.0, 0.0, 0.0),
        )

        fun frame(
            g: Instance,
            seed: Int,
        ) = gen.frame(g, FieldCache().also { it.joinRadius = 16.0 }, 5000.0 + seed * 700, steadyWebs = true)

        fun body(
            slot: Slot,
            key: String,
            seed: Int,
        ): Pair<Instance, BodyFrame> = gen.instance(slot, key).let { it to frame(it, seed) }

        fun outline(path: GenPath): Outline {
            val lines = path.loops.map { l -> DoubleArray(l.size) { l[it] / 10.0 } }
            return Outline(lines, emptyList(), listOf(lines))
        }

        /** The same without its drips. */
        fun MorphShape.bare() =
            MorphShape(
                ox,
                oy,
                w,
                h,
                r,
                over,
                corner,
                body,
                noise,
                nx,
                ny,
                step,
                pad,
                emptyList(),
                blocks,
                flowLines,
            )
    }
}
