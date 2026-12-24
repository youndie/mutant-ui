package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** B-237: a body on its way joins its neighbours as one that stands does, and one that comes out of another never covers it. */
class FieldBudTest {
    private fun JoinBody.onItsWay(k: Double): JoinBody {
        val field = FieldMorph().also { it.joinRadius = k }
        val el = g.slot
        val moment = field.draw(MorphShape.of(g, frame), null, 0.0, 0.0, el.w, el.h, 0.0, 0.0)
        return JoinBody(g, moment.body, dx, dy)
    }

    @Test
    fun `at its own size a body on its way is joined as when it stands`() {
        for ((k, gap) in listOf(16.0 to 5.0, 16.0 to 12.0, 24.0 to 14.0)) {
            for (side in JoinScene.sides.take(2)) {
                val a = JoinScene.body(JoinScene.slots[1], "w/a", k)
                val b = JoinScene.body(JoinScene.slots[0], "w/b", k)
                JoinScene.place(a, b, side, gap)
                val stands = JoinScene(listOf(a, b), k).also { it.neck(1.0) }.draw()
                val goes = JoinScene(listOf(a, b.onItsWay(k)), k).also { it.neck(1.0) }.draw()
                assertTrue(goes.joined.all { it }, "$gap dp on $side at $k: joined")
                val far = stands.outline().movedTo(goes.outline(), SAME)
                assertTrue(far <= SAME, "$gap dp on $side at $k: $far dp apart")
            }
        }
    }

    @Test
    fun `out of its neighbour it shows from the edge on and leaves no gap there`() {
        val k = 16.0
        // Its words stand by the edge: there the neighbour's fill goes no further than its own line.
        val zone = doubleArrayOf(4.0, 4.0, 72.0, 24.0)
        val source = JoinScene.body(JoinScene.slots[2], "o/card", k)
        val bud = JoinScene.body(JoinScene.slot(80.0, 32.0, 12.0, 10.0, zone), "o/chip", k)
        bud.outOf = 0
        val scene = JoinScene(listOf(source, bud), k)
        for ((x, y) in listOf(110.0 to 20.0, 40.0 to 56.0)) {
            bud.dx = x
            bud.dy = y
            scene.neck(0.0)
            val alone = scene.alone()
            val drawn = scene.draw().outline()
            val edge = alone.lines.take(source.frame.contour.loops.size)
            var seam = 0
            var open = 0
            for (l in edge) {
                for (i in l.indices step 2) {
                    if (!wellInside(alone, l[i], l[i + 1])) continue
                    seam++
                    if (!drawn.inside(drawn.fills[1], l[i], l[i + 1])) open++
                }
            }
            assertTrue(seam > 10, "$seam points of the edge under it")
            // At a drip's very tip the two grids read a line up to half a dp apart.
            assertTrue(open <= seam * TIPS, "a gap at $open points of $seam")
            for (j in 0 until 40) {
                for (i in 0 until 90) {
                    val u = x - 4 + i
                    val v = y - 4 + j
                    if (!alone.inside(alone.fills[0], u, v) || edge.any { near(it, u, v, 2.0) }) continue
                    assertFalse(drawn.inside(drawn.fills[1], u, v), "it covers its neighbour at $u, $v")
                }
            }
        }
    }

    /** Whether the second body alone has all that is 2 dp round (x, y). */
    private fun wellInside(
        of: Outline,
        x: Double,
        y: Double,
    ) = listOf(-2.0, 2.0).all { d -> of.inside(of.fills[1], x + d, y) && of.inside(of.fills[1], x, y + d) }

    private fun near(
        line: DoubleArray,
        x: Double,
        y: Double,
        by: Double,
    ) = (line.indices step 2).any { abs(line[it] - x) <= by && hypot(line[it] - x, line[it + 1] - y) <= by }

    private companion object {
        /** Two lines this near are one, dp: a fifth of the outline's width. */
        const val SAME = .5

        /** The share of an edge that is its drips' tips. */
        const val TIPS = .05
    }
}
