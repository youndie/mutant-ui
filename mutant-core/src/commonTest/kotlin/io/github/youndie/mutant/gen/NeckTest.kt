package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** B-232: a pair's neck in time — when it catches and tears, and that nothing in it leaps, whoever turns it back and when. */
class NeckTest {
    private val k = 16.0
    private val pace = { elapsed: Double, duration: Double -> (elapsed / duration).coerceIn(0.0, 1.0) }

    private fun NeckLife.to(
        gap: Double,
        now: Double,
        atOnce: Boolean = false,
    ) = follow(gap, k, now, atOnce, pace)

    @Test
    fun `a pair catches under the spacing and tears at 1_6 of it`() {
        val n = NeckLife(false)
        assertTrue(!n.to(16.0, 0.0), "at the spacing they stand apart")
        assertTrue(n.to(15.9, 0.0))
        assertTrue(!n.to(25.5, 1_000.0), "held")
        assertTrue(n.to(25.6, 2_000.0))
        assertTrue(!n.to(16.1, 3_000.0), "and not caught again before the spacing")
    }

    @Test
    fun `held at any gap for ten seconds a pair changes once at most`() {
        for (tenth in 8..18) {
            for (joined in listOf(false, true)) {
                val n = NeckLife(joined)
                val changes = (0 until 600).count { n.to(tenth * .1 * k, it * 1000 / 60.0) }
                assertTrue(changes <= 1, "$changes changes at $tenth tenths of the spacing")
            }
        }
    }

    @Test
    fun `a life follows from the time alone and ends where it goes`() {
        val n = NeckLife(false)
        n.to(4.0, 100.0)
        assertEquals(0.0, n.at(100.0, pace))
        assertEquals(.75, n.at(100.0 + NeckLife.CATCH_MS / 2, pace), 1e-9)
        assertTrue(n.runs(100.0 + NeckLife.CATCH_MS - 1, pace))
        assertTrue(!n.runs(100.0 + NeckLife.CATCH_MS, pace))
        assertEquals(1.0, n.at(100.0 + NeckLife.CATCH_MS, pace))
        n.to(30.0, 1_000.0)
        assertEquals(1.0, n.at(1_000.0, pace))
        assertEquals(0.0, n.at(1_000.0 + NeckLife.TEAR_MS, pace))
    }

    @Test
    fun `a tear springs back once`() {
        val n = NeckLife(true)
        n.to(30.0, 0.0)
        val lives = List(241) { n.at(it.toDouble(), pace) }
        val turns = lives.zipWithNext { a, b -> b > a }.zipWithNext().count { (a, b) -> a != b }
        assertEquals(2, turns, "down, out again and down")
        val low = lives.indexOf(lives.take(200).min())
        assertTrue(lives[low] < .01 && lives.drop(low).max() in 0.15..0.3, "the spring back")
    }

    @Test
    fun `turned back at any moment a life goes on from where it was`() {
        for (joined in listOf(false, true)) {
            for (frame in 0..15) {
                val at = frame * 16.0
                val n = NeckLife(joined)
                n.to(if (joined) 30.0 else 4.0, 0.0)
                val shown = n.at(at, pace)
                n.to(if (joined) 4.0 else 30.0, at)
                assertEquals(shown, n.at(at, pace), 1e-12, "turned at $at ms")
                assertEquals(if (joined) 1.0 else 0.0, n.at(at + 300, pace))
            }
        }
    }

    @Test
    fun `at once is at once and the pause lands what runs`() {
        val n = NeckLife(false)
        assertTrue(n.to(4.0, 0.0, atOnce = true))
        assertEquals(1.0, n.at(0.0, pace))
        n.to(30.0, 10.0)
        n.land()
        assertEquals(0.0, n.at(10.0, pace))
        n.to(4.0, 20.0)
        n.to(4.0, 30.0, atOnce = true)
        assertEquals(1.0, n.at(30.0, pace), "a clock stopped on the way")
        assertTrue(n.tear(40.0, atOnce = false, pace), "it tears at any gap where one loses its slime")
        assertEquals(1.0, n.at(40.0, pace))
        val shown = n.at(80.0, pace)
        assertTrue(n.to(4.0, 80.0))
        assertEquals(shown, n.at(80.0, pace), 1e-12, "and catches from what is left when it is back")
    }

    @Test
    fun `the way between two slots turns and does not jump as one goes round the other`() {
        val boxes = listOf(Triple(120.0, 48.0, 14.0), Triple(56.0, 48.0, 20.0), Triple(160.0, 72.0, 0.0))
        for ((aw, ah, ar) in boxes) {
            for ((bw, bh, br) in boxes) {
                var last: List<NeckArm>? = null
                // Round it on an oval in steps of a dp at most.
                val n = 1_200
                for (i in 0..n) {
                    val turn = i * 2 * 3.14159265 / n
                    val dx = (aw - bw) / 2 + cos(turn) * (aw / 2 + bw / 2 + 12)
                    val dy = (ah - bh) / 2 + sin(turn) * (ah / 2 + bh / 2 + 12)
                    val p = NeckPlace.of(aw, ah, ar, bw, bh, br, dx, dy)
                    val arms = p.arms(1.0, k)
                    val now = if (arms == null) null else listOf(arms.first, arms.second)
                    val was = last
                    if (now != null && was != null) {
                        for ((a, b) in now.zip(was)) {
                            val moved = max(hypot(a.x0 - b.x0, a.y0 - b.y0), hypot(a.x1 - b.x1, a.y1 - b.y1))
                            assertTrue(moved < 4, "$aw × $ah by $bw × $bh: a strand jumped $moved dp at $dx, $dy")
                        }
                    }
                    last = now
                }
            }
        }
    }

    @Test
    fun `the two halves meet in the middle and no further apart than they tore`() {
        val p = NeckPlace.of(120.0, 48.0, 14.0, 80.0, 32.0, 12.0, 120.0 + 14, 5.0)
        assertEquals(14.0, p.gap, 1e-9)
        val (a, b) = assertNotNull(p.arms(.5, k))
        assertEquals(127.0, a.x1, 1e-9)
        assertEquals(-7.0, b.x1, 1e-9)
        assertEquals(a.y1, b.y1 + 5, 1e-9)
        // Half of what faces: 5…37 of the first.
        assertEquals(21.0, a.y1, 1e-9)
        assertNull(p.arms(0.0, k))
        val far = NeckPlace.of(120.0, 48.0, 14.0, 80.0, 32.0, 12.0, 120.0 + 60, 5.0)
        assertEquals(120 + NeckPlace.TEAR * k / 2, assertNotNull(far.arms(1.0, k)).first.x1, 1e-9)
        assertEquals(120 + 1.0 * k, assertNotNull(far.arms(1.0, k, tear = 2.0)).first.x1, 1e-9)
    }

    @Test
    fun `a strand thins as it is drawn out and its area holds`() {
        fun half(gap: Double) =
            assertNotNull(NeckPlace.of(90.0, 56.0, 14.0, 90.0, 56.0, 14.0, 90 + gap, 0.0).arms(1.0, k)).first.tip
        assertEquals(half(10.0) * 10, half(20.0) * 20, 1e-9)
        assertTrue(half(25.0) > NeckPlace.THIN * k, "it thins further before it snaps")
    }

    /**
     * What an eye sees of it: how far a line moves in a frame, less what the finger moved. A pair that stands at the gap where
     * it catches or tears, one drawn in and out, and one turned back at every frame of a tear, at 60 and 120 Hz and with one
     * frame of 100 ms, which the clock takes as 50.
     */
    @Test
    fun `no line leaps as a neck catches and tears or is turned back`() {
        val a = JoinScene.body(JoinScene.slots[0], "n/a", k)
        val b = JoinScene.body(JoinScene.slots[3], "n/b", k)
        for (side in listOf(1 to 0, 0 to 1, 1 to 1)) {
            for (hz in listOf(60, 120)) {
                play(a, b, side, hz, false, 300.0) { 15.0 }
                play(a, b, side, hz, true, 300.0) { 26.0 }
                play(a, b, side, hz, false, 500.0, longAt = 5) { max(4.0, 24 - it * .1) }
                play(a, b, side, hz, true, 500.0, longAt = 5) { 14 + it * .1 }
            }
            for (turn in 1..15) play(a, b, side, 60, true, turn * 16.0 + 130) { if (it < turn * 16) 26.0 else 15.0 }
        }
    }

    private fun play(
        a: JoinBody,
        b: JoinBody,
        side: Pair<Int, Int>,
        hz: Int,
        joined: Boolean,
        ms: Double,
        longAt: Int = -1,
        gapAt: (Double) -> Double,
    ) {
        val scene = JoinScene(listOf(a, b), k)
        val life = NeckLife(joined)
        var last: Outline? = null
        var gap = gapAt(0.0)
        var t = 0.0
        var frame = 0
        while (t < ms) {
            val step = if (frame == longAt) 50.0 else 1000.0 / hz
            val now = gapAt(t)
            JoinScene.place(a, b, side, now)
            life.to(scene.neck(0.0), t)
            scene.neck(life.at(t, pace))
            val shown = scene.draw().outline()
            val moved = last?.movedTo(shown, 1.0) ?: 0.0
            val may = LEAP + PACE * step + abs(now - gap)
            assertTrue(moved <= may, "from $side at $hz Hz, $t ms, $now dp: a line moved by $moved, $may allowed")
            last = shown
            gap = now
            t += if (++frame == longAt) 50.0 else 1000.0 / hz
        }
    }

    private companion object {
        /** The fastest a tip runs, dp a ms: twice its way, 20 dp, over the 200 ms of a catch. */
        const val PACE = .2

        /** What two lines that touch close over at once, dp: a smooth minimum's own step (B-231). */
        const val LEAP = 2.5
    }
}
