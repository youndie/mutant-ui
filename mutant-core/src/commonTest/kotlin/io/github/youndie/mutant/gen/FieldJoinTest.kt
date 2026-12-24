package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-231: bodies near each other as one shape. The bodies are moved past each other in quarter-dp steps, and what is asked
 * is what an eye would see: that nothing leaps, no web shuts, the ink has no gap, and a body nobody is near is its own.
 */
class FieldJoinTest {
    private fun pair(
        i: Int,
        k: Double,
        set: String = "j",
    ) = listOf(
        JoinScene.body(JoinScene.slots[i % 4], "$set/$i/a", k, 5000.0 + i * 700),
        JoinScene.body(JoinScene.slots[(i + 1 + i / 4) % 4], "$set/$i/b", k, 5000.0 + i * 700),
    )

    @Test
    fun `a body that may join is drawn as one that never does while nobody is near`() {
        for ((i, slot) in JoinScene.slots.withIndex()) {
            val g = JoinScene.gen.instance(slot, "l/$i")
            val own = JoinScene.gen.frame(g, FieldCache(), 5000.0)
            val able = JoinScene.body(slot, "l/$i", 16.0)
            assertEquals(own.contour.toSvg(), able.frame.contour.toSvg())
            assertEquals(own.highlight.toSvg(), able.frame.highlight.toSvg())
            assertEquals(null, own.field.layers, "a body with no group keeps no layers")
            val far = JoinScene.body(slot, "l/$i/far", 16.0).also { it.dx = slot.w + 60 }
            assertFalse(FieldJoin().join(listOf(able, far), 0, 16.0, JoinedBody()))
        }
    }

    @Test
    fun `no line leaps as bodies come together from the sides`() = approach(JoinScene.sides.take(4), 0, 16.0)

    @Test
    fun `no line leaps as bodies come together at the corners`() = approach(JoinScene.sides.drop(4), 1, 16.0)

    @Test
    fun `no line leaps as bodies come together over a wide blend`() = approach(JoinScene.sides.take(4), 2, 24.0)

    /**
     * From 40 dp apart to 10 dp into each other. Where a neck stands, or a gap shuts, the smooth minimum itself is steep: its
     * tips cross the last quarter dp of the gap in √(k/8), 1.4 dp at k = 16 and 1.7 at 24. Over 16 pairs, 1.4 % of the steps
     * moved a line by more than 1 dp and the most was 2.5.
     */
    private fun approach(
        sides: List<Pair<Int, Int>>,
        i: Int,
        k: Double,
    ) {
        val (a, b) = pair(i, k)
        val scene = JoinScene(listOf(a, b), k)
        var steps = 0
        var over = 0
        for (side in sides) {
            var last: Outline? = null
            var gap = 40.0
            while (gap >= -10) {
                JoinScene.place(a, b, side, gap)
                val now = scene.draw().outline()
                val moved = last?.movedTo(now, 1.0) ?: 0.0
                assertTrue(moved <= 3.0, "from $side at a gap of $gap dp a line moved by $moved")
                if (moved > 1) over++
                if (steps % 8 == 0) {
                    val bare = now.unlined()
                    assertTrue(bare <= HALF_INK, "from $side at a gap of $gap dp the edge runs $bare from its line")
                }
                steps++
                last = now
                gap -= .25
            }
        }
        assertTrue(over <= steps * .025, "$over of $steps steps moved a line by more than 1 dp")
    }

    @Test
    fun `a neck starts narrow`() {
        for ((k, widest) in listOf(16.0 to 7.5, 24.0 to 10.1)) {
            for (i in 0 until 6) {
                val (a, b) = pair(i, k)
                val scene = JoinScene(listOf(a, b), k)
                val w = a.g.slot.w
                var gap = k + 8
                var neck = 0.0
                while (neck == 0.0) {
                    gap -= .25
                    assertTrue(gap > -4, "pair $i at $k never met")
                    JoinScene.place(a, b, 1 to 0, gap)
                    neck = scene.draw().outline().narrowest(w - 3, w + gap + 3, -20.0, 90.0)
                }
                assertTrue(neck <= widest, "pair $i at $k stood $neck dp wide at a gap of $gap")
            }
        }
    }

    @Test
    fun `no web between a body's own drips shuts because a neighbour came near`() {
        val k = 24.0
        // The last three have a web that is all but shut: the pull alone shut it, 20.5 to 22.5 dp away.
        for ((set, i) in List(6) { "j" to it } + listOf("w" to 11, "w" to 14, "w" to 16)) {
            val (a, b) = pair(i, k, set)
            val scene = JoinScene(listOf(a, b), k)
            val el = a.g.slot

            fun webs(o: Outline) =
                Outline(o.lines, o.open, listOf(o.fills[0])).groundPieces(4.0, el.h - 2, el.w - 4, el.h + el.over + 8)
            val own = webs(scene.alone())
            for (side in listOf(0 to 1, 1 to 0, 1 to 1)) {
                // Until the drips themselves could reach the neighbour.
                var gap = 45.0
                val until =
                    when {
                        set == "w" -> 20.5
                        side.first == 0 -> el.over + 12
                        else -> k
                    }
                while (gap >= until) {
                    JoinScene.place(a, b, side, gap)
                    assertEquals(own, webs(scene.draw().outline()), "pair $set/$i from $side at a gap of $gap dp")
                    gap -= .5
                }
            }
        }
    }

    @Test
    fun `a neck fills the mosaic it grows over and leaves no strip beside it`() {
        // The first body's blocks stand on the side the second comes from.
        val k = 16.0
        val (a, b) = pair(10, k, "w")
        assertEquals(MosaicSide.Right, a.g.mosaicSide)
        val scene = JoinScene(listOf(a, b), k)
        val el = a.g.slot
        for (gap in listOf(14.5, 13.5, 12.5, 11.5)) {
            JoinScene.place(a, b, 1 to 0, gap)
            val o = scene.draw().outline()
            // Along every row up to half-way between them the body ends once.
            for (y in 10..40) {
                val row = List(((8 + gap / 2) / .25).toInt()) { o.inside(o.fills[0], el.w - 8 + it * .25, y + .13) }
                val ends = row.zipWithNext().count { (left, right) -> left && !right }
                assertTrue(ends <= 1, "at a gap of $gap dp there is a strip beside the body at $y")
            }
        }
    }

    /** B-235: pairs at gaps where they are joined, the second drawn over the first; each with what comes of it. */
    private fun seams(check: (JoinScene, String) -> Unit) {
        val k = 16.0
        for (i in 0 until 8) {
            val (a, b) = pair(i, k, "s")
            a.over = listOf(false, false)
            val scene = JoinScene(listOf(a, b), k)
            for (side in JoinScene.sides.take(5)) {
                for (gap in listOf(3.0, 10.0, 15.0, 24.0)) {
                    JoinScene.place(a, b, side, gap)
                    scene.neck(1.0)
                    check(scene, "pair $i from $side, $gap dp apart")
                }
            }
        }
    }

    private fun near(
        b: JoinBody,
        x: Double,
        y: Double,
        drips: Double,
    ): Double {
        val el = b.g.slot
        return hypot(max(0.0, max(b.dx - x, x - b.dx - el.w)), max(0.0, max(b.dy - y, y - b.dy - el.h - drips)))
    }

    @Test
    fun `the later of two bodies ends at the seam and nothing shows between them`() =
        seams { scene, at ->
            val (a, b) = scene.bodies
            b.over = null
            val whole = scene.draw().outline()
            b.over = listOf(true, false)
            val cut = scene.draw().outline()
            var given = 0
            // Between the two and as far into each as a seam may lie.
            var y = max(0.0, b.dy) - 24
            while (y < min(a.g.slot.h, b.dy + b.g.slot.h) + 24) {
                val firsts = cut.row(cut.fills[0], y)
                val seconds = cut.row(cut.fills[1], y)
                val wholes = whole.row(whole.fills[1], y)
                var x = max(0.0, b.dx) - 24
                while (x < min(a.g.slot.w, b.dx + b.g.slot.w) + 24) {
                    val first = firsts.has(x)
                    val second = seconds.has(x)
                    val was = wholes.has(x)
                    // The two grids read a mosaic's steep edge up to half a dp apart: that is under the ink.
                    if (was && !first && !second) {
                        assertTrue(cut.lines.any { onLine(it, x, y) }, "$at: the ground shows at $x, $y")
                    }
                    if (was && !second) given++
                    // The slots' drips reach further than most: a body is no nearer than its slot says by more than those.
                    if (near(a, x, y, 0.0) + 12 <
                        near(b, x, y, b.g.slot.over)
                    ) {
                        assertFalse(second, "$at: past the seam at $x, $y")
                    }
                    x += .5
                }
                y += .5
            }
            if (scene.neck(1.0) <= NeckPlace.TEAR * scene.k) assertTrue(given > 0, "$at: no seam")
            assertTrue(cut.unlined() <= HALF_INK, "$at: the edge has no line")
        }

    @Test
    fun `a body laid over another is whole`() {
        val k = 16.0
        val card = JoinScene.body(JoinScene.slots[2], "s/card", k)
        val chip = JoinScene.body(JoinScene.slots[3], "s/chip", k)
        chip.over = listOf(true, false)
        val scene = JoinScene(listOf(card, chip), k)
        // Inside the card, and half out of it.
        for ((x, y) in listOf(40.0 to 20.0, 120.0 to 50.0)) {
            chip.dx = x
            chip.dy = y
            scene.neck(1.0)
            val alone = scene.alone()
            val drawn = scene.draw().outline()
            var lost = 0
            for (j in 0 until 120) {
                for (i in 0 until 220) {
                    val u = x - 10 + i * .5
                    val v = y - 10 + j * .5
                    if (alone.inside(alone.fills[1], u, v) && !drawn.inside(drawn.fills[1], u, v) &&
                        alone.lines.none { onLine(it, u, v) }
                    ) {
                        lost++
                    }
                }
            }
            assertEquals(0, lost, "at $x, $y")
        }
    }

    @Test
    fun `a thicker outline comes to its neighbour's width by the seam and goes on without a gap`() =
        seams { scene, at ->
            val (a, b) = scene.bodies
            b.over = listOf(true, false)
            a.ink = 3.0
            b.ink = 2.0
            scene.draw()
            val of = scene.parts[0].outline
            val widths = (0 until of.count).map { of.width(it) }
            assertEquals(12, widths.max(), "$at: its own far from the neck")
            // Torn, its half of the strand is its own.
            if (scene.neck(1.0) <=
                NeckPlace.TEAR * scene.k
            ) {
                assertEquals(8, widths.min(), "$at: the thinner at the seam")
            }
            val thin = scene.parts[1].outline
            assertTrue((0 until thin.count).all { thin.width(it) == 8 }, at)
            for (l in 1 until of.count) {
                // A line that goes on from the last one differs from it by a step or two.
                val s = of.starts[l]
                if (of.isClosed(l) || of.data[s] != of.data[s - 2] || of.data[s + 1] != of.data[s - 1]) continue
                assertTrue(abs(of.width(l) - of.width(l - 1)) == 1, "$at: a step in the outline")
            }
            assertTrue(scene.outline().unlined() <= HALF_INK, "$at: the edge has no line")
        }

    @Test
    fun `the edge an error's red runs along is the body's own and a neighbour's boil does not move it`() =
        seams { scene, at ->
            val (a, b) = scene.bodies
            b.over = listOf(true, false)

            a.red = true

            fun red(): List<Int> {
                scene.draw()
                return scene.parts[0].still.let { it.data.take(it.starts[it.count]) }
            }
            val first = red()
            assertTrue(first.isNotEmpty(), at)
            val own = scene.alone()
            for (i in first.indices step 2) {
                val x = first[i] / 10.0
                val y = first[i + 1] / 10.0
                assertTrue(own.lines.any { onLine(it, x, y) }, "$at: red at $x, $y, where the body alone has no edge")
            }
            val was = b.frame
            b.frame = JoinScene.gen.frame(b.g, FieldCache().also { it.joinRadius = scene.k }, 9000.0)
            assertEquals(first, red(), at)
            b.frame = was
        }

    private fun onLine(
        line: DoubleArray,
        x: Double,
        y: Double,
    ): Boolean = (line.indices step 2).any { hypot(line[it] - x, line[it + 1] - y) < 1.0 }

    @Test
    fun `a strand runs whole through the mosaic at its root`() {
        val k = 16.0
        for (i in 0 until 24) {
            val (a, b) = pair(i, k, "w")
            val scene = JoinScene(listOf(a, b), k)
            for (gap in listOf(12.0, 18.0, 24.0)) {
                JoinScene.place(a, b, 1 to 0, gap)
                scene.neck(1.0)
                val thin = scene.draw().outline().narrowest(a.g.slot.w - 6, a.g.slot.w + gap + 6, -20.0, 110.0)
                assertTrue(thin >= 2 * NeckPlace.THIN * k, "pair $i, $gap dp apart: the strand is $thin wide")
            }
        }
    }

    @Test
    fun `an arm on its way out shows nothing until it leaves the body`() {
        val k = 16.0
        for (i in 0 until 6) {
            val (a, b) = pair(i, k)
            val scene = JoinScene(listOf(a, b), k)
            // Side by side: a drip that hangs into the body below is joined to it by the first of the pull.
            for (side in listOf(1 to 0, -1 to 0)) {
                JoinScene.place(a, b, side, 15.0)
                scene.neck(0.0)
                val before = scene.draw().outline()
                scene.neck(.01)
                val after = scene.draw().outline()
                assertEquals(
                    0,
                    before.awayFrom(after, .15).size + after.awayFrom(before, .15).size,
                    "pair $i from $side",
                )
            }
        }
    }

    @Test
    fun `a fill ends a little way under its neighbour's`() {
        val k = 16.0
        val (a, b) = pair(0, k)
        JoinScene.place(a, b, 1 to 0, 2.0)
        val scene = JoinScene(listOf(a, b), k)
        val own = scene.alone().fills[0].maxOf { p -> p.indices.step(2).maxOf { p[it] } }
        val joined =
            scene
                .draw()
                .outline()
                .fills[0]
                .maxOf { p -> p.indices.step(2).maxOf { p[it] } }
        assertTrue(joined - own in 2.0..k / 4 + 3, "the fill goes ${joined - own} dp past the body's own")
    }

    @Test
    fun `a neighbour's drop on its way past is left to the neighbour`() {
        // All but gone, the drop is too small for the second body's own line, and the first one filled it without one.
        val k = 16.0
        val (a, b) = pair(11, k)
        val scene = JoinScene(listOf(a, b), k)
        for (gap in listOf(34.5, 35.5, 36.5)) {
            JoinScene.place(a, b, 0 to -1, gap)
            val bare = scene.draw().outline().unlined()
            assertTrue(bare <= HALF_INK, "at a gap of $gap dp the edge runs $bare from its line")
        }
    }

    @Test
    fun `a fill leaves the holes on its neighbour's side open`() {
        // The fill goes on under the neighbour's, and there are holes there that only the neighbour outlines.
        val k = 24.0
        val (a, b) = pair(3, k)
        JoinScene.place(a, b, 0 to 1, 7.5)
        val o = JoinScene(listOf(a, b), k).draw().outline()
        assertTrue(
            o.fills.none { o.inside(it, 44.8, 38.1) },
            "a fill covers the hole between the two bodies",
        )
    }

    @Test
    fun `a drip runs into the body below without pulling a neck`() {
        val k = 16.0
        val long = JoinScene.slot(120.0, 48.0, 14.0, 30.0)
        var touched = 0
        for (i in 0 until 6) {
            val a = JoinScene.body(long, "d/$i/a", k)
            val b = JoinScene.body(JoinScene.slots[0], "d/$i/b", k)
            // The slots are further apart than the blend, the drips are not.
            JoinScene.place(a, b, 0 to 1, 27.0)
            val scene = JoinScene(listOf(a, b), k)
            val joined = scene.draw().outline()
            if (scene.joined.any { it }) touched++
            val grown = scene.alone().movedTo(joined, .5)
            assertTrue(grown <= 2.5, "pair $i grew by $grown dp between a drip and the body under it")
        }
        assertTrue(touched >= 3, "only $touched of the drips reached the body below")
    }

    @Test
    fun `the order the bodies come in changes nothing`() {
        val k = 16.0
        val a = JoinScene.body(JoinScene.slots[0], "o/a", k)
        val b = JoinScene.body(JoinScene.slots[1], "o/b", k)
        val c = JoinScene.body(JoinScene.slots[3], "o/c", k)
        JoinScene.place(a, b, 1 to 0, 8.0)
        c.dx = 90.3
        c.dy = 58.2
        val scene = JoinScene(listOf(a, b, c), k)
        val first = scene.draw().parts.map { it.svg() }
        assertTrue(scene.joined.all { it }, "all three are to be joined")
        for (order in listOf(listOf(0, 2, 1), listOf(1, 0, 2), listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0))) {
            assertEquals(first, scene.draw(order).parts.map { it.svg() }, "in the order $order")
        }
    }

    private fun JoinedBody.svg() =
        listOf(fill, outline, highlight).map { l ->
            List(l.count) { q -> "${l.isClosed(q)} ${l.data.slice(l.starts[q] until l.starts[q + 1])}" }
        }

    @Test
    fun `away from the neck each contour is its body's own`() {
        val k = 16.0
        val (a, b) = pair(2, k)
        JoinScene.place(a, b, 1 to 0, 6.0)
        val scene = JoinScene(listOf(a, b), k)
        val joined = scene.draw().outline()
        assertTrue(scene.joined.all { it })
        val own = scene.alone()
        val moved = own.awayFrom(joined, .3) + joined.awayFrom(own, .3)
        assertTrue(moved.isNotEmpty(), "a pair 6 dp apart has a neck")
        val from = a.g.slot.w - 1.25 * k - 10
        val to = b.dx + 1.25 * k + 10
        for ((x, y) in moved) assertTrue(x in from..to, "the contour moved at ($x, $y), away from the neck")
    }

    @Test
    fun `the neck stays out of a clean zone`() {
        val k = 24.0
        // A word that hangs over the body's edge, into the way of the neck.
        val zone = doubleArrayOf(100.0, 14.0, 26.0, 18.0)
        val a = JoinScene.body(JoinScene.slot(120.0, 48.0, 14.0, 14.0, zone), "z/a", k)
        val b = JoinScene.body(JoinScene.slots[1], "z/b", k)
        JoinScene.place(a, b, 1 to 0, 8.0)
        val scene = JoinScene(listOf(a, b), k)
        val joined = scene.draw().outline()
        val own = scene.alone()
        var neck = 0
        var y = -4.0
        while (y < 52) {
            var x = 100.0
            while (x < 150) {
                val dx = max(max(zone[0] - x, x - zone[0] - zone[2]), 0.0)
                val dy = max(max(zone[1] - y, y - zone[1] - zone[3]), 0.0)
                val grown = joined.fills.any { joined.inside(it, x, y) } && own.fills.none { own.inside(it, x, y) }
                // The contour's own tenths and the smoothing of its points move it by less than this at the zone's edge.
                if (grown && hypot(dx, dy) == 0.0 && own.fills.none { f -> near(own, f, x, y) }) {
                    throw AssertionError("the neck stands in the clean zone at ($x, $y)")
                }
                if (grown) neck++
                x += .5
            }
            y += .5
        }
        assertTrue(neck > 20, "there is a neck round the zone")
    }

    /** Whether [loops] lie within half a dp of (x, y). */
    private fun near(
        o: Outline,
        loops: List<DoubleArray>,
        x: Double,
        y: Double,
    ) = listOf(-.5 to 0.0, .5 to 0.0, 0.0 to -.5, 0.0 to .5).any { (dx, dy) -> o.inside(loops, x + dx, y + dy) }

    private companion object {
        /** Half the outline's width, 2.5 dp: a line this far from the edge still covers it. */
        const val HALF_INK = 1.25
    }
}
