package io.github.youndie.mutant.gen

import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-284: a field's static layers are the engine's per-node calls to the bit, however few of them are made, and a cache filled
 * by several threads at once gives each the field it would have had alone.
 */
class FieldStaticTest {
    private val gen = MutantGenerator("static")

    private fun slot(
        w: Double,
        h: Double,
    ) = Slot(
        ox = 3.5,
        oy = 11.25,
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
        // No mosaic: under one a node takes another's value.
        edge = false,
        textZone = doubleArrayOf(-99.0, -99.0, 0.0, 0.0),
        cleanZone = doubleArrayOf(0.0, 0.0, 0.0, 0.0),
    )

    @Test
    fun `the lower half and its noise are the engine's own calls to the bit`() {
        var compared = 0
        for ((w, h) in listOf(328.0 to 84.0, 40.0 to 40.0, 120.0 to 32.0, 260.0 to 200.0)) {
            for (phase in 0..3) {
                val g = gen.instance(slot(w, h), "body $w $phase")
                val f = distanceField(g, FieldCache(), emptyList(), 0.0, ROUGH, phase, BOIL, 0.0, BOIL)
                for (j in 0 until f.ny) {
                    for (i in 0 until f.nx) {
                        val x = f.x0 + (i - f.pad) * f.step
                        val y = f.y0 + (j - f.pad) * f.step
                        if (y - g.slot.oy < h / 2) continue
                        val bare = bodyDistance(x - g.slot.ox, y - g.slot.oy, g, 0.0).toFloat().toDouble()
                        // Deeper and further out than this a field is the bare distance: no noise is read there.
                        if (bare < -12.4 || bare > 13.9) continue
                        val edge =
                            (.55 * valueNoise(x * .8, y * .8) + .3 * valueNoise(x * 2.1 + 17, y * 2.1 + 17)).toFloat()
                        val boil = valueNoise(x * .16 + phase * 41.3, y * .16 + phase * 17.9).toFloat()
                        val want = (bare + ROUGH * edge.toDouble() + BOIL * boil.toDouble()).toFloat()
                        assertEquals(want, f.values[j * f.nx + i], "$w x $h, phase $phase, node $i, $j")
                        compared++
                    }
                }
            }
        }
        assertTrue(compared > 40_000, "nodes compared: $compared")
    }

    @Test
    fun `a cache primed before the clean zone is known gives the very frames of one filled after`() {
        for ((w, h) in listOf(328.0 to 84.0, 40.0 to 40.0, 120.0 to 32.0)) {
            for (join in listOf(0.0, 10.0)) {
                val zone = doubleArrayOf(w * .3, h * .4, w * .3, h * .3)
                val bare =
                    slot(w, h).let {
                        Slot(
                            it.ox,
                            it.oy,
                            w,
                            h,
                            it.r,
                            it.over,
                            .55,
                            1.0,
                            false,
                            1.0,
                            true,
                            true,
                            true,
                            it.textZone,
                            it.cleanZone,
                        )
                    }
                val whole =
                    Slot(bare.ox, bare.oy, w, h, bare.r, bare.over, .55, 1.0, false, 1.0, true, true, true, zone, zone)
                val g = gen.instance(whole, "primed $w")
                assertTrue(g.mosaic.isNotEmpty(), "a mosaic to put over the primed layers, $w x $h")
                val primed = FieldCache().also { it.joinRadius = join }
                assertTrue(Priming(gen.instance(bare, "primed $w", still = true), primed).help())
                primed.takenBy(g)
                val own = FieldCache().also { it.joinRadius = join }
                for (tick in 0..7) {
                    val t = 9_000.0 + TICK_MS * tick
                    val want = gen.frame(g, own, t, steadyWebs = true)
                    val got = gen.frame(g, primed, t, steadyWebs = true)
                    assertTrue(want.field.values.contentEquals(got.field.values), "$w x $h, joined $join, tick $tick")
                    assertEquals(want.contour.toSvg(), got.contour.toSvg())
                    assertEquals(want.flowLines.toSvg(), got.flowLines.toSvg())
                }
            }
        }
    }

    @Test
    fun `threads that fill one cache together each get the field they would have had alone`() {
        val pool = Executors.newFixedThreadPool(THREADS)
        try {
            repeat(40) { n ->
                val g = gen.instance(slot(160.0, 48.0), "shared $n")
                val times = List(THREADS) { 5_000.0 + TICK_MS * it }
                // On the engine's grid: one grown for a body cut at its edge stays grown, and is the later frames' grid too
                // (B-97), so whether a frame has it goes by which came first, with threads or without.
                val alone = times.map { gen.frame(g, FieldCache(), it, steadyWebs = true, grow = false).field.values }
                val shared = FieldCache()
                val together = CyclicBarrier(THREADS)
                val got =
                    pool
                        .invokeAll(
                            times.map { t ->
                                Callable {
                                    together.await()
                                    gen.frame(g, shared, t, steadyWebs = true, grow = false).field.values
                                }
                            },
                        ).map { it.get() }
                for (i in times.indices) assertTrue(alone[i].contentEquals(got[i]), "cache $n, tick $i")
            }
        } finally {
            pool.shutdownNow()
        }
    }

    private companion object {
        const val ROUGH = .35
        const val BOIL = .8
        const val THREADS = 6
    }
}
