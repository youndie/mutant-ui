package io.github.youndie.mutant.gen

import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * `{F, nx, ny, x0, y0, s}`: the signed-distance field of one instance on a grid of step [step] dp,
 * negative inside. Values are `Float`, as the JS keeps them in a `Float32Array` (research §1.4).
 */
internal class DistanceField(
    val values: FloatArray,
    val nx: Int,
    val ny: Int,
    val x0: Double,
    val y0: Double,
    val step: Double,
    /**
     * Cells added on every side past the engine's grid (B-97): index `i` stands at `x0 + (i - pad) * step`, so the
     * engine's cells keep their positions to the bit.
     */
    val pad: Int = 0,
    /** B-231: what the field is made of, for a body that joins its neighbours ([FieldCache.joinRadius]). */
    val layers: FieldLayers? = null,
) {
    /**
     * Whether the body reaches the grid's edge (a value inside it on the border): its contour is then cut there, and a
     * frame built off the frame's thread is not taken (B-97).
     */
    val cut: Boolean by lazy {
        var hit = false
        for (i in 0 until nx) if (values[i] < 0 || values[(ny - 1) * nx + i] < 0) hit = true
        for (j in 0 until ny) if (values[j * nx] < 0 || values[j * nx + nx - 1] < 0) hit = true
        hit
    }
}

/**
 * B-231: a field taken apart, on its own grid: the body without its drips and the edge noise laid over both. `drips over
 * (body), + noise` is the field again, so the drips can run over a body a neighbour has moved. None of it has the mosaic:
 * a neighbour's pull is worked out without it, or a neck would grow round its blocks.
 */
internal class FieldLayers(
    /** The field itself before its mosaic. */
    val whole: FloatArray,
    /** The body's distance with the edge noise and the tremble, no drip in it. */
    val body: FloatArray,
    /** The edge noise and the tremble alone, as they are added to a drip's distance. */
    val noise: FloatArray,
    /** How much of a neighbour's pull a node takes: 1 on the body, 0 in the middle of a web between two drips. */
    val give: FloatArray,
)

/**
 * The static layers of one instance's field on one grid — edge noise, the lower body, the warped
 * coordinates, the body without the top wave, the mosaic's quantisation pairs — kept per instance as the
 * JS keeps them in `this._N` (the cache key there is the host's instance id and the grid size).
 */
internal class FieldStatic(
    val noise: FloatArray,
    val lowerBody: FloatArray,
    val warpX: FloatArray,
    val warpY: FloatArray,
    val body0: FloatArray,
    val quantPairs: IntArray?,
    boil: Array<FloatArray?> = arrayOfNulls(BOIL_PHASES),
) {
    // B-284: replaced whole, as [FieldCache]'s own map is: a frame may be built on another thread while one is on this.
    @Volatile
    private var boil: Array<FloatArray?> = boil

    /** These layers under another mosaic's [pairs]: nothing else in them depends on where the clean zone is. */
    fun under(pairs: IntArray?) = FieldStatic(noise, lowerBody, warpX, warpY, body0, pairs, boil)

    /** The boil's noise of [phase], null until a frame has built it. */
    fun boilOf(phase: Int): FloatArray? = boil[phase]

    /** Keeps [noise] for [phase], unless another thread has by now; the one kept, the same to the bit. */
    fun keepBoil(
        phase: Int,
        noise: FloatArray,
    ): FloatArray =
        boil[phase] ?: noise.also {
            boil = boil.copyOf().also { it[phase] = noise }
        }
}

/**
 * Per-instance field caches, keyed by grid size. Read and filled from any thread (B-284): what is kept is never changed, only
 * replaced by a copy with more in it, and two threads that fill it at once build the same values, one of which may be let go
 * and built again.
 */
internal class FieldCache {
    @Volatile
    private var static: Map<Long, FieldStatic> = emptyMap()

    /** The static layers of the grid [key], null until a frame has built them. */
    fun staticOf(key: Long): FieldStatic? = static[key]

    /** Keeps [layers] for the grid [key], unless another thread has by now; the ones kept. */
    fun keepStatic(
        key: Long,
        layers: FieldStatic,
    ): FieldStatic = static[key] ?: layers.also { static = static + (key to it) }

    /**
     * The cells this body's grid is padded by past the engine's (B-97): 0, the engine's grid, until a frame built on the
     * frame's thread found the body at the grid's edge. It only grows, and only there.
     */
    @Volatile
    var pad: Int = 0

    /**
     * B-231: the blend radius, in dp, this body joins its neighbours with; 0, the default, for one that never does. Its
     * grid then reaches as far as a neighbour can be felt and its field keeps its [FieldLayers]. Set before the frame is
     * built, on the frame's thread: another radius is another grid, with static layers of its own to build.
     */
    var joinRadius: Double = 0.0

    /** The cells [g]'s grid is padded by: [pad], and at least what [joinRadius] needs (research D26). */
    fun padFor(g: Instance): Int = max(pad, joinPad(joinRadius, gridStep(g)))

    /** B-284: hands a cache [Priming] filled for [g]'s body with no clean zone over to [g], which has one and its mosaic clear of it. */
    fun takenBy(g: Instance) {
        val pad = padFor(g)
        val key = gridKey(g, pad)
        val nx = (key shr 32).toInt()
        static =
            static.mapValues { (at, layers) ->
                if (at != key) layers else layers.under(mosaicPairs(g, nx, (key and 0xFFFFFFFFL).toInt(), pad))
            }
    }
}

/** The boil phases a body trembles through, 0…3 ([boilPhase]). */
private const val BOIL_PHASES = 4

/** The cells of [step] dp a grid needs past the engine's to feel a neighbour at a [radius]. */
internal fun joinPad(
    radius: Double,
    step: Double,
): Int = ceil(max(0.0, 1.25 * radius - 5) / step).toInt()

/** Deeper inside the body than this, dp, the field is the body's distance alone (`field`): no noise is read there. */
private const val DEEP = -12.5

private fun gridStep(g: Instance) = if (g.slot.w > 200) 1.5 else .9

/**
 * B-97: how a body's grid grows past the engine's. The engine's grid reaches 7 dp past the slot's sides, 13 dp above
 * and 18 dp below its drips' reach. A tall, wobbly body such as the bottom sheet bulged further: its contour was cut at
 * the grid's edge, the march left open chains, and their joins crossed the body, a wedge-shaped hole under the even-odd
 * fill. A body found at the edge gets [PAD_DP] more on every side, then twice that, up to [MAX_PAD_DP]. The engine's
 * cells keep their positions, so a body that never reaches the edge draws as the engine does, to the bit.
 */
private const val PAD_DP = 8.0
private const val MAX_PAD_DP = 32.0

private fun gridKey(
    g: Instance,
    pad: Int,
): Long {
    val el = g.slot
    val s = gridStep(g)
    val nx = ceil((el.w + 14) / s).toInt() + 1 + 2 * pad
    val ny = ceil((el.h + el.over + 31) / s).toInt() + 1 + 2 * pad
    return nx.toLong() shl 32 or ny.toLong()
}

/**
 * `field`: the field at time [t]: the body and the primitives [prims] joined by smooth minimum, the edge
 * noise ([rough]) and the per-tick tremble ([boilPhase], [boil]; [heat] is the press's heat and [boil0]
 * the resting boil). Under a mosaic block the value is taken from the block's centre.
 */
internal fun distanceField(
    g: Instance,
    cache: FieldCache,
    prims: List<Primitive>,
    t: Double,
    rough: Double,
    boilPhase: Int,
    boil: Double,
    heat: Double,
    boil0: Double,
    steadyWebs: Boolean = false,
    grow: Boolean = true,
): DistanceField {
    val steps = FieldSteps(g, cache, prims, t, rough, boilPhase, boil, heat, boil0, steadyWebs, grow)
    var done = false
    while (!done) done = steps.columns(Int.MAX_VALUE)
    return steps.field()
}

/**
 * [distanceField] a few columns at a time (B-161), so a build between two frames of the browser's one thread can stop
 * and let a frame through: [columns] computes the next ones and says whether the field is done, [field] hands it over.
 * Done in one go, it is [distanceField], to the bit.
 */
internal class FieldSteps(
    private val g: Instance,
    private val cache: FieldCache,
    private val prims: List<Primitive>,
    private val t: Double,
    private val rough: Double,
    private val boilPhase: Int,
    private val boil: Double,
    private val heat: Double,
    private val boil0: Double,
    private val steadyWebs: Boolean,
    private val grow: Boolean,
    private val layers: Boolean = false,
) {
    private var on =
        FieldOn(g, cache, prims, t, rough, boilPhase, boil, heat, boil0, steadyWebs, cache.padFor(g), layers)
    private var done: DistanceField? = null

    /** Computes up to [count] more columns; true once the field is whole. */
    fun columns(count: Int): Boolean {
        if (done != null) return true
        if (!on.columns(count)) return false
        val fd = on.field()
        // Off the frame's thread the cache is only read: a cut frame is returned as it is and not taken (B-97).
        val s = gridStep(g)
        val pad = on.pad
        if (!fd.cut || !grow || pad * s >= MAX_PAD_DP) {
            done = fd
            return true
        }
        val wider = if (pad == 0) ceil(PAD_DP / s).toInt() else 2 * pad
        cache.pad = wider
        on = FieldOn(g, cache, prims, t, rough, boilPhase, boil, heat, boil0, steadyWebs, wider, layers)
        return false
    }

    fun field(): DistanceField = checkNotNull(done) { "the field is not done" }
}

/** The field on the engine's grid with [pad] cells more on every side (B-97), a column range at a time. */
private class FieldOn(
    private val g: Instance,
    cache: FieldCache,
    private val prims: List<Primitive>,
    private val t: Double,
    private val rough: Double,
    boilPhase: Int,
    private val boil: Double,
    private val heat: Double,
    private val boil0: Double,
    private val steadyWebs: Boolean,
    val pad: Int,
    layers: Boolean,
) {
    private val el = g.slot
    private val s = gridStep(g)
    private val x0 = el.ox - 7
    private val y0 = el.oy - 13
    private val nx = ceil((el.w + 14) / s).toInt() + 1 + 2 * pad
    private val ny = ceil((el.h + el.over + 31) / s).toInt() + 1 + 2 * pad
    private val n = nx * ny
    private val key = gridKey(g, pad)
    private val cacheNow = cache

    // B-161: the instance's static layers and this boil phase's noise, a few rows at a time where the cache has neither.
    private var st: FieldStatic? = cache.staticOf(key)
    private var staticSteps: StaticSteps? = if (st != null) null else StaticSteps(StaticRows(g, nx, ny, x0, y0, s, pad))
    private val phase = boilPhase
    private var bk: FloatArray? = null
    private var boilRow = -1
    private var boilNoise: FloatArray? = null
    private val boilRows by lazy(LazyThreadSafetyMode.NONE) { BoilRows(nx, x0, y0, s, pad, phase) }
    private val f = FloatArray(n)
    private val layered = layers || cache.joinRadius > 0
    private val bodyLayer = if (layered) FloatArray(n) else null
    private val noiseLayer = if (layered) FloatArray(n) else null
    private val giveLayer = if (layered) FloatArray(n) { 1f } else null

    // Past this the body's distance is taken with no noise and its top still. A neighbour feels it further out (B-231).
    private val far = if (cache.joinRadius > 0) 14 + pad * s else 14.0
    private val hh2 = el.h * .5

    // The columns each primitive reaches, its first and its last.
    private val reach =
        IntArray(2 * prims.size).also { reach ->
            for (k in prims.indices) {
                val p = prims[k]
                val rr = max(p[4], p[5]) + p[6] + 1
                reach[2 * k] = max(0.0, floor((p[0] - rr - x0) / s) + pad).toInt()
                reach[2 * k + 1] = min((nx - 1).toDouble(), ceil((p[0] + rr - x0) / s) + pad).toInt()
            }
        }

    // Those that reach the column being computed.
    private val here = arrayOfNulls<Primitive>(prims.size)
    private var next = 0

    /** Computes up to [count] more rows of what the cache lacks, then columns; true once all are. */
    fun columns(count: Int): Boolean {
        if (!still(count)) return false
        val end = if (count >= nx - next) nx else next + count
        for (i in next until end) column(i)
        next = end
        return next >= nx
    }

    /** Computes up to [count] more rows of what the cache lacks; true, and nothing computed, once it lacks nothing. */
    fun still(count: Int): Boolean {
        val steps = staticSteps
        if (steps != null) {
            if (!steps.rows(count)) return false
            st = cacheNow.keepStatic(key, steps.result())
            staticSteps = null
            return false
        }
        if (boil != 0.0 && bk == null) {
            val ready = checkNotNull(st).boilOf(phase)
            if (ready != null) {
                bk = ready
            } else {
                val k = boilNoise ?: FloatArray(n).also { boilNoise = it }
                val from = boilRow + 1
                val to = if (count >= ny - from) ny else from + count
                for (j in from until to) boilRows.row(j, checkNotNull(st).body0, k)
                boilRow = to - 1
                if (to < ny) return false
                bk = checkNotNull(st).keepBoil(phase, k)
                return false
            }
        }
        return true
    }

    private fun column(i: Int) {
        val st = checkNotNull(this.st)
        val bk = this.bk
        val x = x0 + (i - pad) * s
        val lx = x - el.ox
        val tyx =
            if (heat != 0.0) {
                topWave(g, clamp(lx, 0.0, el.w), t * (1 + 2 * heat)) * (1 + 1.5 * heat)
            } else {
                topWave(g, clamp(lx, 0.0, el.w), t)
            }
        var many = 0
        var cm = -1e9
        for (k in prims.indices) {
            if (i < reach[2 * k] || i > reach[2 * k + 1]) continue
            val p = prims[k]
            here[many++] = p
            cm = max(cm, max(p[1], p[3]) + max(p[4], p[5]) + p[6] + 14)
        }
        for (j in 0 until ny) {
            val y = y0 + (j - pad) * s
            val idx = j * nx + i
            val bc = st.lowerBody[idx].toDouble()
            val b0 = st.body0[idx].toDouble()
            if (b0 < DEEP || (b0 > far && y > cm)) {
                f[idx] = b0.toFloat()
                bodyLayer?.set(idx, b0.toFloat())
                continue
            }
            var d =
                if (!bc.isNaN()) {
                    bc
                } else {
                    roundedRectDistance(
                        g,
                        st.warpX[idx].toDouble(),
                        st.warpY[idx].toDouble() - tyx * clamp01(1 - (y - el.oy) / hh2),
                    )
                }
            val bare = d
            // B-84: where two shapes merge (a drip into the body, a web between two drips), the blend weight of the
            // merge, 0 outside it and 1 where both are equally near.
            var web = 0.0
            for (k in 0 until many) {
                val p = checkNotNull(here[k])
                val rr = max(p[4], p[5]) + p[6] + 1
                if (y < min(p[1], p[3]) - rr || y > max(p[1], p[3]) + rr) continue
                val cap = unequalCapsule(x, y, p[0], p[1], p[2], p[3], p[4], p[5])
                if (steadyWebs || giveLayer != null) web = max(web, max(p[6] - abs(d - cap), 0.0) / p[6])
                d = smoothMin(d, cap, p[6])
            }
            val tremble =
                if (bk != null) {
                    (if (heat != 0.0) boil0 + (boil - boil0) * clamp01(1.7 - 2 * (y - el.oy) / el.h) else boil) *
                        bk[idx].toDouble()
                } else {
                    0.0
                }
            // A web's saddle is flat, so the boil's tremble opened and shut it at every phase; damped there, it
            // follows its drips (B-84).
            val still = webGive(web)
            val kept = if (steadyWebs) still else 1.0
            f[idx] = (d + rough * st.noise[idx].toDouble() + tremble * kept).toFloat()
            if (bodyLayer != null && noiseLayer != null && giveLayer != null) {
                val noise = rough * st.noise[idx].toDouble() + tremble * kept
                bodyLayer[idx] = (bare + noise).toFloat()
                noiseLayer[idx] = noise.toFloat()
                giveLayer[idx] = still.toFloat()
            }
        }
    }

    fun field(): DistanceField {
        val st = checkNotNull(this.st)
        val layers =
            if (bodyLayer != null && noiseLayer != null && giveLayer != null) {
                FieldLayers(f.copyOf(), bodyLayer, noiseLayer, giveLayer)
            } else {
                null
            }
        val q = st.quantPairs
        if (q != null) {
            val tmp = FloatArray(q.size / 2) { f[q[2 * it + 1]] }
            for (k in tmp.indices) f[q[2 * k]] = tmp[k]
        }
        return DistanceField(f, nx, ny, x0, y0, s, pad, layers)
    }
}

/**
 * How much of the boil's tremble a web keeps (B-84): `(1 − h)²`, h the blend weight of the merge it lies in. Measured
 * over 60 s of every golden body with drips, between drips standing still: the web's depth jumped 3 dp or more at 6 450
 * of 61 963 ticks as the engine draws it, at 246 with no boil at all, and at 444 with this; a power of 1 left 730.
 */
private const val STEADY_POWER: Double = 2.0

/** What a node takes of a tremble or a neighbour's pull where a [web] is, 0 outside one … 1 in its middle. */
internal fun webGive(web: Double): Double = if (web > 0) (1 - web).pow(STEADY_POWER) else 1.0

/** [StaticRows] a few rows at a time (B-161), by one thread. */
private class StaticSteps(
    private val rows: StaticRows,
) {
    private val walk = rows.Walk()
    private var j = 0

    /** Computes some of the rows left, a third of [count]: each is three of the field's own; true once all are done. */
    fun rows(count: Int): Boolean {
        val to = min(rows.ny.toLong(), j + (count + 2L) / 3).toInt()
        while (j < to) walk.row(j++)
        return j >= rows.ny
    }

    fun result(): FieldStatic = rows.result()
}

/**
 * What a grid's field keeps for good ([FieldStatic]), each row by itself, so that several threads may compute it together
 * (B-284), each by a [Walk] of its own.
 */
private class StaticRows(
    private val g: Instance,
    val nx: Int,
    val ny: Int,
    private val x0: Double,
    private val y0: Double,
    private val s: Double,
    private val pad: Int,
) {
    private val el = g.slot
    private val a = FloatArray(nx * ny)
    private val b = FloatArray(nx * ny) { Float.NaN }
    private val xw = FloatArray(nx * ny)
    private val yw = FloatArray(nx * ny)
    private val b0 = FloatArray(nx * ny)
    private val sh = g.shape
    private val w = el.w
    private val h = el.h

    // The column's terms: the horizontal warp's swing and the top's wave, each a function of the column alone.
    private val swing = DoubleArray(nx)
    private val wave = DoubleArray(nx)

    init {
        for (i in 0 until nx) {
            val px = x0 + (i - pad) * s - el.ox
            val u = clamp01(px / w)
            swing[i] =
                sh[2] * (u - .5) * 2 + sh[4] *
                jsSin(
                    PI * u * sh[5] + sh[6],
                )
            wave[i] = topWave(g, clamp(px, 0.0, w), 0.0)
        }
    }

    /**
     * One thread's way over the rows, forward. B-149: the values are the engine's per-cell calls', each computed once: a lattice
     * corner's hash serves every cell around it, and a term of the row or of the column alone the whole row or column.
     */
    inner class Walk {
        private val edge = LatticeRows(nx) { i -> (x0 + (i - pad) * s) * .8 }
        private val warp1 = LatticeRows(nx) { i -> (x0 + (i - pad) * s - el.ox) * .03 + sh[7] }
        private val warp2 = LatticeRows(nx) { i -> (x0 + (i - pad) * s - el.ox) * .03 + sh[7] + 31 }
        private val boils = arrayOfNulls<BoilRows>(BOIL_PHASES)

        /** Row [j] of every layer. */
        fun row(j: Int) {
            val y = y0 + (j - pad) * s
            val py = y - el.oy
            val m = clamp01(1 - py / (h * .5))
            val bulge = jsSin(PI * clamp01(py / h))
            // B-284: the lower half's own distance, [bodyDistance]`(px, py, g, 0.0)` to the bit: its noise is the warp's, and the
            // top does not reach below the middle.
            val lower = py >= h * .5
            for (i in 0 until nx) {
                val idx = j * nx + i
                val x = x0 + (i - pad) * s
                val px = x - el.ox
                val n1 = warp1.noise(px * .03 + sh[7], py * .05)
                val n2 = warp2.noise(px * .03 + sh[7] + 31, py * .05 + 9)
                val side = px + (if (px < w / 2) sh[0] else -sh[1]) * bulge
                if (lower) b[idx] = roundedRectDistance(g, side + sh[3] * n1, py + sh[3] * .7 * n2).toFloat()
                xw[idx] = (side + sh[3] * n1.toFloat().toDouble()).toFloat()
                yw[idx] = (py - swing[i] * m + sh[3] * .7 * n2.toFloat().toDouble()).toFloat()
                b0[idx] = roundedRectDistance(g, xw[idx].toDouble(), yw[idx].toDouble() - wave[i] * m).toFloat()
                // The edge's noise, where a frame reads it (B-284).
                if (b0[idx] >= DEEP) {
                    a[idx] = (.55 * edge.noise(x * .8, y * .8) + .3 * valueNoise(x * 2.1 + 17, y * 2.1 + 17)).toFloat()
                }
            }
        }

        /** Row [j] of the boil's noise of [phase], after [row]'s, into [out]. */
        fun boil(
            j: Int,
            phase: Int,
            out: FloatArray,
        ) {
            val rows = boils[phase] ?: BoilRows(nx, x0, y0, s, pad, phase).also { boils[phase] = it }
            rows.row(j, b0, out)
        }
    }

    fun result(boil: Array<FloatArray?> = arrayOfNulls(BOIL_PHASES)): FieldStatic =
        FieldStatic(a, b, xw, yw, b0, mosaicPairs(g, nx, ny, pad), boil)
}

/** The boil's noise of one [phase], row by row, where a frame reads it: not [DEEP] inside the body (B-284). */
private class BoilRows(
    private val nx: Int,
    private val x0: Double,
    private val y0: Double,
    private val s: Double,
    private val pad: Int,
    private val phase: Int,
) {
    private val lattice = LatticeRows(nx) { i -> (x0 + (i - pad) * s) * .16 + phase * 41.3 }

    fun row(
        j: Int,
        body0: FloatArray,
        out: FloatArray,
    ) {
        val y = (y0 + (j - pad) * s) * .16 + phase * 17.9
        for (i in 0 until nx) {
            if (body0[j * nx + i] < DEEP) continue
            out[j * nx + i] = lattice.noise((x0 + (i - pad) * s) * .16 + phase * 41.3, y).toFloat()
        }
    }
}

/**
 * B-284: fills [cache] with all that a resting frame of [g] takes from it at any tick, some nine tenths of what a first frame
 * costs. None of it but the mosaic depends on the clean zone, so it can be made before that is known ([FieldCache.takenBy]).
 * Several threads may [help] at once: each takes some rows as long as there are any, so one on a slow core holds up a few rows.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class Priming(
    private val g: Instance,
    val cache: FieldCache,
) {
    private val pad = cache.padFor(g)
    private val key = gridKey(g, pad)
    private val rows =
        StaticRows(
            g,
            (key shr 32).toInt(),
            (key and 0xFFFFFFFFL).toInt(),
            g.slot.ox - 7,
            g.slot.oy - 13,
            gridStep(g),
            pad,
        )
    private val boil =
        Array<FloatArray?>(BOIL_PHASES) { if (REST_BOIL * g.slot.calm == 0.0) null else FloatArray(rows.nx * rows.ny) }
    private val next = AtomicInt(0)
    private val left = AtomicInt(rows.ny)

    /** Computes rows until none is left to take; true for the one that finished the last of them all, the cache then filled. */
    fun help(): Boolean {
        if (next.load() >= rows.ny) return false
        val walk = rows.Walk()
        while (true) {
            val from = next.fetchAndAdd(ROWS_A_TURN)
            if (from >= rows.ny) return false
            val to = min(rows.ny, from + ROWS_A_TURN)
            for (j in from until to) {
                walk.row(j)
                boil.forEachIndexed { phase, out -> if (out != null) walk.boil(j, phase, out) }
            }
            if (left.addAndFetch(from - to) == 0) {
                cache.keepStatic(key, rows.result(boil))
                return true
            }
        }
    }

    private companion object {
        /** Rows taken at once: some 3 ms of a slow core of a Pixel 6a for a card, and few enough to share a tile's 60. */
        const val ROWS_A_TURN = 6
    }
}

/** The nodes under [g]'s mosaic on its grid padded by [pad], each before the node its block takes the value of; null for none. */
private fun mosaicPairs(
    g: Instance,
    nx: Int,
    ny: Int,
    pad: Int,
): IntArray? {
    if (g.mosaic.isEmpty()) return null
    val el = g.slot
    val s = gridStep(g)
    val x0 = el.ox - 7
    val y0 = el.oy - 13
    val pr = ArrayList<Int>()
    for (blk in g.mosaic) {
        val bx = blk.x
        val by = blk.y
        val bs = blk.size
        val ci = clamp(jsRound((el.ox + bx + bs / 2 - x0) / s) + pad, 0.0, (nx - 1).toDouble()).toInt()
        val cj = clamp(jsRound((el.oy + by + bs / 2 - y0) / s) + pad, 0.0, (ny - 1).toDouble()).toInt()
        var j = max(0.0, ceil((el.oy + by - y0) / s) + pad).toInt()
        while (j < ny && y0 + (j - pad) * s < el.oy + by + bs) {
            var i = max(0.0, ceil((el.ox + bx - x0) / s) + pad).toInt()
            while (i < nx && x0 + (i - pad) * s < el.ox + bx + bs) {
                pr += j * nx + i
                pr += cj * nx + ci
                i++
            }
            j++
        }
    }
    return pr.toIntArray()
}

/**
 * B-149: [valueNoise] over a grid walked row by row, its lattice corners hashed once. The noise's x for the grid's
 * column `i` is [xOf]`(i)` in every row, so the corners a row needs are known from the columns, and a row whose lattice
 * row is the one before's, or the next, takes the hashes already made. The value is [valueNoise]'s to the bit: the same
 * expression on the same corners' hashes.
 */
internal class LatticeRows(
    nx: Int,
    xOf: (Int) -> Double,
) {
    private val ix0 = floor(xOf(0))
    private val span = (floor(xOf(nx - 1)) - ix0).toInt() + 2
    private var low = DoubleArray(span) { Double.NaN }
    private var high = DoubleArray(span) { Double.NaN }
    private var iyNow = Double.NaN

    private fun row(iy: Double) {
        if (iy == iyNow) return
        if (iy == iyNow + 1) {
            val reuse = low
            low = high
            high = reuse.also { it.fill(Double.NaN) }
        } else {
            low.fill(Double.NaN)
            high.fill(Double.NaN)
        }
        iyNow = iy
    }

    private fun DoubleArray.at(
        ix: Double,
        iy: Double,
    ): Double {
        val k = (ix - ix0).toInt()
        val got = this[k]
        if (!got.isNaN()) return got
        return latticeHash(ix, iy).also { this[k] = it }
    }

    /** [valueNoise]`(x, y)`, [x] being `xOf` of one of the grid's columns. */
    fun noise(
        x: Double,
        y: Double,
    ): Double {
        val ix = floor(x)
        val iy = floor(y)
        row(iy)
        val fx = x - ix
        val fy = y - iy
        val ux = fx * fx * (3 - 2 * fx)
        val uy = fy * fy * (3 - 2 * fy)
        val a = low.at(ix, iy)
        val b = low.at(ix + 1, iy)
        val c = high.at(ix, iy + 1)
        val d = high.at(ix + 1, iy + 1)
        return (a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy) * 2 - 1
    }
}

/** `march` → the closed polylines of the iso-line, as `Float` points the way the JS buffers keep them. */
internal class IsoLines(
    val xs: FloatArray,
    val ys: FloatArray,
    /** Start of each of the [count] loops in [xs] / [ys], plus the end. */
    val starts: IntArray,
    val field: DistanceField,
    val iso: Double,
    val count: Int = starts.size - 1,
) {
    /** The narrower side of loop [l]'s box where it is a hole (its centre outside the body), else more than any hole's. */
    fun holeWidth(l: Int): Double {
        val a = starts[l]
        val b = starts[l + 1]
        var sx = 0.0
        var sy = 0.0
        var xa = 1e9
        var xb = -1e9
        var ya = 1e9
        var yb = -1e9
        for (i in a until b) {
            val x = xs[i].toDouble()
            val y = ys[i].toDouble()
            sx += x
            sy += y
            if (x < xa) xa = x
            if (x > xb) xb = x
            if (y < ya) ya = y
            if (y > yb) yb = y
        }
        val fd = field
        val ci = clamp(jsRound((sx / (b - a) - fd.x0) / fd.step) + fd.pad, 0.0, (fd.nx - 1).toDouble()).toInt()
        val cj = clamp(jsRound((sy / (b - a) - fd.y0) / fd.step) + fd.pad, 0.0, (fd.ny - 1).toDouble()).toInt()
        return if (fd.values[cj * fd.nx + ci].toDouble() > iso) f32(min(xb - xa, yb - ya)) else 1e9
    }

    /**
     * The middle of loop [l] where it is a hole narrower than [most], else null (B-267). It goes by the grid's points inside the
     * loop, so unlike [holeWidth] it knows a sliver whose middle is nearer to a point outside it, and a drop let go is no hole.
     */
    fun thinHole(
        l: Int,
        most: Double,
    ): Pair<Double, Double>? {
        val a = starts[l]
        val b = starts[l + 1]
        var xa = xs[a]
        var xb = xa
        var ya = ys[a]
        var yb = ya
        for (i in a + 1 until b) {
            xa = min(xa, xs[i])
            xb = max(xb, xs[i])
            ya = min(ya, ys[i])
            yb = max(yb, ys[i])
        }
        if (min(xb - xa, yb - ya) >= most) return null
        val fd = field
        for (j in column(ya - fd.y0)..min(column(yb - fd.y0) + 1, fd.ny - 1)) {
            for (i in column(xa - fd.x0)..min(column(xb - fd.x0) + 1, fd.nx - 1)) {
                val x = fd.x0 + (i - fd.pad) * fd.step
                val y = fd.y0 + (j - fd.pad) * fd.step
                if (fd.values[j * fd.nx + i] > iso && within(a, b, x, y)) return (xa + xb) / 2.0 to (ya + yb) / 2.0
            }
        }
        return null
    }

    private fun column(at: Double): Int = max(0, floor(at / field.step).toInt() + field.pad)

    /**
     * B-231: shuts the holes narrower than [minHole] in the field itself, which [smoothPath] only leaves undrawn: a
     * neighbour that comes near such a hole then has none to open, and one it makes itself can be drawn at any width.
     */
    fun shutHoles(minHole: Double) {
        val fd = field
        for (l in 0 until count) {
            if (holeWidth(l) >= minHole) continue
            val a = starts[l]
            val b = starts[l + 1]
            var ja = fd.ny
            var jb = 0
            for (i in a until b) {
                val y = (ys[i] - fd.y0) / fd.step + fd.pad
                ja = min(ja, floor(y).toInt())
                jb = max(jb, ceil(y).toInt())
            }
            for (j in max(ja, 0)..min(jb, fd.ny - 1)) {
                val y = fd.y0 + (j - fd.pad) * fd.step
                for (i in 0 until fd.nx) {
                    if (fd.values[j * fd.nx + i] >= iso && within(a, b, fd.x0 + (i - fd.pad) * fd.step, y)) {
                        fd.values[j * fd.nx + i] = (iso - SHUT).toFloat()
                        fd.layers?.whole?.set(j * fd.nx + i, (iso - SHUT).toFloat())
                    }
                }
            }
        }
    }

    /** Whether (x, y) is inside the loop of the points [a] until [b]. */
    private fun within(
        a: Int,
        b: Int,
        x: Double,
        y: Double,
    ): Boolean {
        var inside = false
        var q = b - 1
        for (i in a until b) {
            if ((ys[i] > y) != (ys[q] > y) &&
                x < xs[i] + (y - ys[i]) * (xs[q] - xs[i]) / (ys[q] - ys[i])
            ) {
                inside = !inside
            }
            q = i
        }
        return inside
    }
}

/** How far inside the body a shut hole lies, dp. */
private const val SHUT = .01

/**
 * `march`: marching squares over the field at level [iso]. Rows `skipFrom until skipTo` are skipped: the
 * highlight is needed only near the top and below the bottom edge. The order points are created and
 * linked in, and the order loops are traced in, are the JS's, so the path strings agree. The lines are [use]d here and
 * not kept: their arrays are another line's as soon as it is done (B-287).
 */
internal inline fun <T> marched(
    fd: DistanceField,
    iso: Double,
    skipFrom: Int = 0,
    skipTo: Int = 0,
    use: (IsoLines) -> T,
): T {
    val m = Marches.take()
    m.lines(fd, fd.values, iso, skipFrom, skipTo)
    return use(IsoLines(m.xs, m.ys, m.starts, fd, iso, m.count)).also { Marches.put(m) }
}

/** B-287: the marches no frame is using, on whichever thread: each a few rows and the longest line it has walked. */
@OptIn(ExperimentalAtomicApi::class)
internal object Marches {
    private val spare = Array(8) { AtomicReference<March?>(null) }

    fun take(): March {
        for (s in spare) s.exchange(null)?.let { return it }
        return March()
    }

    /** Puts [march] by, or lets it go where there are enough. */
    fun put(march: March) {
        for (s in spare) if (s.compareAndSet(null, march)) return
    }
}

/**
 * [marched] into arrays it keeps (B-231): after the first frames of a body, or of a group, no array is made. They are as long as the
 * line, not as the grid (B-287): a point is met again only from the cells beside its own, so two rows of edges are enough.
 */
internal class March {
    // The point on each edge of the row being marched, plus one, 0 for none: at 2i the edge above cell i, at 2i + 1 the one left
    // of it. [below] has the row's lower edges, the next one's upper.
    private var edges = IntArray(0)
    private var below = IntArray(0)
    private var px = FloatArray(0)
    private var py = FloatArray(0)
    private var nb = IntArray(0)
    private var seen = BooleanArray(0)
    private var np = 0

    /** The points of every loop, one after the other; [starts] says where each begins, and [count] is how many. */
    var xs = FloatArray(0)
        private set
    var ys = FloatArray(0)
        private set
    var starts = IntArray(64)
        private set
    var count = 0
        private set

    /** The loops of [values] on [fd]'s grid at level [iso], as [marched] has them. */
    fun lines(
        fd: DistanceField,
        values: FloatArray,
        iso: Double,
        skipFrom: Int = 0,
        skipTo: Int = 0,
    ) {
        if (edges.size < fd.nx * 2) {
            edges = IntArray(fd.nx * 2)
            below = IntArray(fd.nx * 2)
        } else {
            below.fill(0)
        }
        np = 0
        for (j in 0 until fd.ny - 1) {
            if (j >= skipFrom && j < skipTo) {
                // The row after those skipped shares no edge with the one before them.
                if (j == skipFrom) below.fill(0)
                continue
            }
            val above = edges
            edges = below
            below = above.also { it.fill(0) }
            row(fd, values, iso, j)
        }
        trace(np)
    }

    /** Marches the cells of row [j]: makes the points and links each to its neighbours. */
    private fun row(
        fd: DistanceField,
        f: FloatArray,
        iso: Double,
        j: Int,
    ) {
        val nx = fd.nx
        // A row has three edges a cell of its own at most.
        room(np + 3 * nx)
        val edges = edges
        val below = below
        val px = px
        val py = py
        val nb = nb

        fun ep(
            on: IntArray,
            k: Int,
            a: Double,
            b: Double,
            ax: Int,
            ay: Int,
            bx: Int,
            by: Int,
        ): Int {
            val id0 = on[k]
            if (id0 != 0) return id0 - 1
            val t = (a - iso) / (a - b)
            val id = np++
            px[id] = (fd.x0 + ((ax - fd.pad) + (bx - ax) * t) * fd.step).toFloat()
            py[id] = (fd.y0 + ((ay - fd.pad) + (by - ay) * t) * fd.step).toFloat()
            nb[2 * id] = -1
            nb[2 * id + 1] = -1
            on[k] = id + 1
            return id
        }

        fun link(
            p: Int,
            q: Int,
        ) {
            if (nb[2 * p] < 0) nb[2 * p] = q else nb[2 * p + 1] = q
            if (nb[2 * q] < 0) nb[2 * q] = p else nb[2 * q + 1] = p
        }
        val row = j * nx
        var next = crossed(f, row, row + nx - 1, nx, iso)
        while (next < row + nx - 1) {
            val o = next
            val i = o - row
            val a = f[o].toDouble()
            val b = f[o + 1].toDouble()
            val c = f[o + nx + 1].toDouble()
            val d = f[o + nx].toDouble()
            val sa = a < iso
            val sb = b < iso
            val sc = c < iso
            val sd = d < iso

            fun top() = ep(edges, i * 2, a, b, i, j, i + 1, j)

            fun right() = ep(edges, (i + 1) * 2 + 1, b, c, i + 1, j, i + 1, j + 1)

            fun bottom() = ep(below, i * 2, d, c, i, j + 1, i + 1, j + 1)

            fun left() = ep(edges, i * 2 + 1, a, d, i, j, i, j + 1)
            val cs = (if (sa) 8 else 0) or (if (sb) 4 else 0) or (if (sc) 2 else 0) or (if (sd) 1 else 0)
            when (cs) {
                1, 14 -> {
                    link(left(), bottom())
                }

                2, 13 -> {
                    link(bottom(), right())
                }

                3, 12 -> {
                    link(left(), right())
                }

                4, 11 -> {
                    link(top(), right())
                }

                6, 9 -> {
                    link(top(), bottom())
                }

                7, 8 -> {
                    link(left(), top())
                }

                5 -> {
                    if ((a + b + c + d) / 4 < iso) {
                        link(left(), top())
                        link(bottom(), right())
                    } else {
                        link(top(), right())
                        link(left(), bottom())
                    }
                }

                10 -> {
                    if ((a + b + c + d) / 4 < iso) {
                        link(top(), right())
                        link(left(), bottom())
                    } else {
                        link(left(), top())
                        link(bottom(), right())
                    }
                }
            }
            next = crossed(f, o + 1, row + nx - 1, nx, iso)
        }
    }

    /** Room for [points] points, those made kept. */
    private fun room(points: Int) {
        if (px.size >= points) return
        val size = max(points, px.size * 2)
        px = px.copyOf(size)
        py = py.copyOf(size)
        nb = nb.copyOf(size * 2)
    }

    /** The first cell from [from] until [end] of a row the line crosses, or [end]: most of a grid is on one side of it. */
    private fun crossed(
        f: FloatArray,
        from: Int,
        end: Int,
        nx: Int,
        iso: Double,
    ): Int {
        var o = from
        if (o >= end) return end
        val side = f[o] < iso
        if (f[o + nx] < iso != side) return o
        while (o < end) {
            if (f[o + 1] < iso != side || f[o + nx + 1] < iso != side) return o
            o++
        }
        return end
    }

    /** Walks the linked points into loops. */
    private fun trace(np: Int) {
        val px = px
        val py = py
        val nb = nb
        if (xs.size < np) {
            xs = FloatArray(np)
            ys = FloatArray(np)
            seen = BooleanArray(np)
        } else {
            seen.fill(false, 0, np)
        }
        val seen = seen
        val ox = xs
        val oy = ys
        count = 0
        var no = 0
        for (pass in 0 until 2) {
            for (k in 0 until np) {
                if (seen[k] || (pass == 0 && nb[2 * k + 1] >= 0)) continue
                val st = no
                var prev = -1
                var cur = k
                while (cur >= 0 && !seen[cur]) {
                    seen[cur] = true
                    ox[no] = px[cur]
                    oy[no] = py[cur]
                    no++
                    val n0 = nb[2 * cur]
                    val n1 = nb[2 * cur + 1]
                    val nxt = if (n0 != prev) n0 else n1
                    prev = cur
                    cur = nxt
                }
                if (no - st > 2 && count < MAX_LOOPS) begin(st) else no = st
            }
        }
        starts[count] = no
    }

    private fun begin(at: Int) {
        if (count + 2 > starts.size) starts = starts.copyOf(starts.size * 2)
        starts[count++] = at
    }
}

/** The JS keeps at most `LS.length - 1` = 4095 loops. */
private const val MAX_LOOPS = 4095

/**
 * `pathBuf`: the loops of [lines] smoothed into a [GenPath], points closer than [minStep] dropped. With
 * [minHole], an inner loop (its centre outside the body) narrower than that is left out.
 *
 * [line] is the width of the ink's line these are drawn with (B-267). A hole narrower than it is all ink, but the stroke of so small
 * a loop leaves its own middle out, as a ring: a dot in the middle fills it.
 */
internal fun smoothPath(
    lines: IsoLines,
    minStep: Double,
    minHole: Double = 0.0,
    line: Double = 0.0,
): GenPath {
    val builder = GenPathBuilder()
    val fd = lines.field
    for (l in 0 until lines.count) {
        val a = lines.starts[l]
        val b = lines.starts[l + 1]
        if (minHole != 0.0 && lines.holeWidth(l) < minHole) continue
        builder.addLoop(a, b, minStep, { lines.xs[it].toDouble() }, { lines.ys[it].toDouble() })
        if (line != 0.0) lines.thinHole(l, line)?.let { (x, y) -> builder.addDot(x, y) }
    }
    return builder.build()
}
