package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The blocks of an edge mosaic, by their slot's corner, the distance at each one's middle in the body at rest, and the
 * [share] of their squaring the outline has, 0…1. Read from the body on its way, a middle near the outline would change
 * sides, and its block pop in or out whole.
 */
internal class MorphBlocks(
    val side: MosaicSide,
    val blocks: List<Block>,
    val middles: DoubleArray,
    val share: Double,
)

/**
 * A body as another starts from it or comes to it (B-236): its distance without drips and mosaic, on its own grid, and
 * those beside it, all in the scene whose point ([ox], [oy]) is its slot's corner.
 */
internal class MorphShape(
    val ox: Double,
    val oy: Double,
    val w: Double,
    val h: Double,
    /** The slot's radius, and the drips' reach below it. */
    val r: Double,
    val over: Double,
    /** How much of each side, dp, belongs to its corners, which keep their form when the body is stretched. */
    val corner: Double,
    val body: FloatArray,
    val noise: FloatArray,
    val nx: Int,
    val ny: Int,
    val step: Double,
    val pad: Int,
    val drips: List<Primitive>,
    val blocks: List<MorphBlocks>,
    val flowLines: GenPath,
    /** Where its words are, by its slot's corner, as [Slot.textZone]: its own flow lines keep out of it. */
    val zone: DoubleArray? = null,
) {
    companion object {
        /** [g] as [frame] draws it; the frame is built with its layers: with [FieldCache.joinRadius] set, or asked for them. */
        fun of(
            g: Instance,
            frame: BodyFrame,
        ): MorphShape {
            val el = g.slot
            val f = frame.field
            val layers = checkNotNull(f.layers) { "a morphing body's frame is built with its layers" }
            val side = g.mosaicSide
            return MorphShape(
                el.ox,
                el.oy,
                el.w,
                el.h,
                el.r,
                el.over,
                min((8..11).maxOf { g.shape[it] }, min(el.w, el.h) / 2),
                layers.body,
                layers.noise,
                f.nx,
                f.ny,
                f.step,
                f.pad,
                frame.primitives,
                if (side == null ||
                    g.mosaic.isEmpty()
                ) {
                    emptyList()
                } else {
                    listOf(MorphBlocks(side, g.mosaic, middles(g, f, layers), 1.0))
                },
                frame.flowLines,
                el.textZone,
            )
        }

        /**
         * The clean frame of [el] (B-274): its plain rounded rectangle, on a grid of the generator's kind, with no noise on its
         * edge, no drips and no mosaic.
         */
        fun clean(el: Slot): MorphShape {
            val step = if (el.w > 200) 1.5 else .9
            val nx = ceil((el.w + 14) / step).toInt() + 1
            val ny = ceil((el.h + 31) / step).toInt() + 1
            val body = FloatArray(nx * ny)
            for (j in 0 until ny) {
                val qy = abs(j * step - FieldMorph.TOP - el.h / 2) - el.h / 2 + el.r
                for (i in 0 until nx) {
                    val qx = abs(i * step - FieldMorph.LEFT - el.w / 2) - el.w / 2 + el.r
                    val out = jsHypot(max(qx, 0.0), max(qy, 0.0))
                    body[j * nx + i] = (min(max(qx, qy), 0.0) + out - el.r).toFloat()
                }
            }
            return MorphShape(
                el.ox,
                el.oy,
                el.w,
                el.h,
                el.r,
                0.0,
                el.r,
                body,
                FloatArray(nx * ny),
                nx,
                ny,
                step,
                0,
                emptyList(),
                emptyList(),
                GenPath(emptyList()),
                el.textZone,
            )
        }

        /** The node the generator takes a block's value from, and that value. */
        private fun middles(
            g: Instance,
            f: DistanceField,
            layers: FieldLayers,
        ) = DoubleArray(g.mosaic.size) {
            val b = g.mosaic[it]
            val i = jsRound((g.slot.ox + b.x + b.size / 2 - f.x0) / f.step) + f.pad
            val j = jsRound((g.slot.oy + b.y + b.size / 2 - f.y0) / f.step) + f.pad
            val ci = clamp(i, 0.0, (f.nx - 1).toDouble()).toInt()
            val cj = clamp(j, 0.0, (f.ny - 1).toDouble()).toInt()
            layers.whole[cj * f.nx + ci].toDouble()
        }
    }
}

/**
 * What a body of one wear and the same body of another go through between them (B-243). The two come from the same streams, so
 * they have the same drips but for their lengths, and the same mosaic.
 */
internal class MorphWear(
    /** The drips of now, drawn whole instead of the one's going and the other's coming. */
    val drips: List<Primitive>,
    /** Whether the flow lines are the second's already: they have no way between, and change whole. */
    val past: Boolean,
)

/** [from]'s drips with the lengths [e] of the way to [to]'s; null where they are not the same drips. */
internal fun dripsBetween(
    from: List<Drip>,
    to: List<Drip>,
    e: Double,
): List<Drip>? {
    if (from.size != to.size) return null
    return to.mapIndexed { i, b ->
        val a = from[i]
        if (a.x != b.x || a.halfWidth != b.halfWidth) return null
        Drip(
            x = b.x,
            halfWidth = b.halfWidth,
            maxLength = a.maxLength + (b.maxLength - a.maxLength) * e,
            restLength = a.restLength + (b.restLength - a.restLength) * e,
            period = b.period,
            offset = b.offset,
            u = b.u,
            drips = b.drips,
        )
    }
}

/** One side of a slot [w] dp long drawn [to] dp long: its ends of [corner] dp made [small] times smaller, the rest stretched. */
internal class Stretch(
    private val w: Double,
    private val to: Double,
    private val corner: Double,
    private val small: Double,
) {
    private val end = corner / small

    /** Where the slot has what is drawn at [x]. */
    fun back(x: Double): Double =
        when {
            x <= end -> x * small
            x >= to - end -> w - (to - x) * small
            else -> corner + (x - end) * (w - 2 * corner) / (to - 2 * end)
        }

    /** Where the slot's [x] is drawn. */
    fun put(x: Double): Double =
        when {
            x <= corner -> x / small
            x >= w - corner -> to - (w - x) / small
            else -> end + (x - corner) * (to - 2 * end) / (w - 2 * corner)
        }
}

/** [MorphShape] in a slot of another size: a corner is made smaller only where two of them have no room. */
internal class Stretched(
    val of: MorphShape,
    w: Double,
    h: Double,
) {
    val small = max(1.0, max(2 * of.corner / w, 2 * of.corner / h))
    val x = Stretch(of.w, w, of.corner, small)
    val y = Stretch(of.h, h, of.corner, small)

    /** How far a mosaic goes with the side it is on; its blocks stay together. */
    fun shift(
        side: MosaicSide,
        blocks: List<Block>,
        w: Double,
        h: Double,
    ): Pair<Double, Double> {
        if (blocks.isEmpty()) return 0.0 to 0.0
        return if (side == MosaicSide.Top) {
            val middle = (blocks.minOf { it.x } + blocks.maxOf { it.x + it.size }) / 2
            x.put(middle) - middle to 0.0
        } else {
            val middle = (blocks.minOf { it.y } + blocks.maxOf { it.y + it.size }) / 2
            (if (side == MosaicSide.Right) w - of.w else 0.0) to y.put(middle) - middle
        }
    }
}

/** One moment of a body on its way to another ([FieldMorph.draw]): its lines, and the slot it fills. */
internal class MorphFrame(
    val contour: GenPath,
    val highlight: GenPath,
    val flowLines: GenPath,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val r: Double,
    val over: Double,
    /** The field and the drips the lines are of; with its layers only where [FieldMorph.joinRadius] is set. */
    private val field: DistanceField,
    private val drips: List<Primitive>,
) {
    /** This as a frame of a body in that slot, for [FieldJoin]. Good until the next moment is drawn, as its field is. */
    val body: BodyFrame by lazy { BodyFrame(contour, highlight, flowLines, drips, field, 0, 0.0) }
}

/**
 * One body becoming another (B-236). Both are stretched to the slot of the moment with their corners kept, and the distance
 * goes from the first's to the second's, so between two outlines there is always one. The first's drips, mosaic and flow
 * lines go in the first half of the time and the second's come in the second: drips are drawn up and let down, the mosaic
 * lets the outline go, flow lines shrink where they stand.
 *
 * The arrays are kept: one of these serves a body, on one thread.
 */
internal class FieldMorph {
    private val march = March()
    private var values = FloatArray(0)
    private var body = FloatArray(0)
    private var noise = FloatArray(0)
    private var across = Reads()
    private var down = Reads()
    private var acrossTo = Reads()
    private var downTo = Reads()
    private var pad = 0

    // For a neighbour (B-237): the field before its mosaic, and what a node takes of a pull.
    private var whole = FloatArray(0)
    private var give = FloatArray(0)

    /** The radius the body on its way joins its neighbours with, dp; 0: it joins none ([FieldCache.joinRadius]). */
    var joinRadius = 0.0

    // What [shape] is made from: the last moment drawn.
    private var last: MorphFrame? = null
    private var lastGrid: DistanceField? = null
    private var lastCorner = 0.0
    private var lastDrips: List<Primitive> = emptyList()
    private var lastBlocks: List<MorphBlocks> = emptyList()
    private var lastZone: DoubleArray? = null

    /**
     * [from] on its way to [to] at [p] of the time and [e] of the way, 0…1, in a slot at ([x], [y]) of [to]'s scene of
     * [w] by [h] dp. [to] is null while it is not built: [from] then stands as it is. [zone] is where the words are now, in the
     * scene, as a [Slot.textZone]: a flow line the stretch brings under them shrinks away. With [wear] the two are one body.
     */
    fun draw(
        from: MorphShape,
        to: MorphShape?,
        x: Double,
        y: Double,
        w: Double,
        h: Double,
        p: Double,
        e: Double,
        zone: DoubleArray? = null,
        wear: MorphWear? = null,
    ): MorphFrame {
        val a = Stretched(from, w, h)
        val b = to?.let { Stretched(it, w, h) }
        // The first's go by 1 − (1 − q)² of their half of the time, the second's come by it.
        val left = max(0.0, 1 - 2 * p)
        val come = if (b == null) 0.0 else max(0.0, 2 * p - 1)
        val drips = ArrayList<Primitive>()
        if (b != null && wear != null) {
            drawn(b, 1.0, x, y, h, drips, wear.drips)
        } else {
            drawn(a, left * left, x, y, h, drips)
            if (b != null) drawn(b, 1 - (1 - come) * (1 - come), x, y, h, drips)
        }
        val kept = if (b != null && wear != null) sameBlocks(from.blocks, b.of.blocks, e) else null
        val blocks =
            if (b != null && kept != null) {
                blocks(b, 1.0, w, h, kept)
            } else {
                blocks(a, left, w, h) + if (b != null) blocks(b, come, w, h) else emptyList()
            }
        val step = if (w > 200) 1.5 else .9
        val over = max(from.over, to?.over ?: 0.0)
        pad = max(pad, joinPad(joinRadius, step))
        var grid = fields(a, b, x, y, w, h, over, step, e)
        while (true) {
            runOver(grid, drips)
            if (joinRadius > 0) values.copyInto(whole, 0, 0, grid.nx * grid.ny)
            square(grid, blocks, x, y)
            if (!grid.cut || pad * step >= MOST_PAD) break
            pad = if (pad == 0) ceil(PAD / step).toInt() else 2 * pad
            grid = fields(a, b, x, y, w, h, over, step, e)
        }
        val r = from.r + ((to?.r ?: from.r) - from.r) * e
        march.lines(grid, values, 0.0)
        val rim = lines(grid, 0.0)
        // B-267: as the body at rest shows them.
        val contour = bodyOutline(rim, if (joinRadius > 0) MIN_HOLE else 0.0)
        if (joinRadius > 0) rim.shutHoles(MIN_HOLE)
        march.lines(
            grid,
            values,
            HIGHLIGHT,
            ceil((r + 19) / step).toInt() + pad,
            floor((h + 7) / step).toInt() + pad,
        )
        val highlight = smoothPath(lines(grid, HIGHLIGHT), HIGHLIGHT_STEP)
        val flow = ArrayList<IntArray>()
        val whole = if (wear != null) 1.0 else null
        if (b == null || wear?.past != true) shrunk(a, whole ?: left, x, y, zone, flow)
        if (b != null && wear?.past != false) shrunk(b, whole ?: come, x, y, zone, flow)
        lastZone = zone?.let { doubleArrayOf(it[0] - x, it[1] - y, it[2], it[3]) }
        lastGrid = grid
        lastCorner =
            min(max(from.corner / a.small, if (to != null && b != null) to.corner / b.small else 0.0), min(w, h) / 2)
        lastDrips = drips
        lastBlocks = blocks
        return MorphFrame(contour, highlight, GenPath(flow), x, y, w, h, r, over, grid, drips).also { last = it }
    }

    /** The last moment drawn, for another body to start from: a turn half-way goes on from it. */
    fun shape(): MorphShape? {
        val f = last ?: return null
        val grid = checkNotNull(lastGrid)
        val n = grid.nx * grid.ny
        return MorphShape(
            f.x,
            f.y,
            f.w,
            f.h,
            f.r,
            f.over,
            lastCorner,
            body.copyOf(n),
            noise.copyOf(n),
            grid.nx,
            grid.ny,
            grid.step,
            grid.pad,
            lastDrips,
            lastBlocks,
            f.flowLines,
            lastZone,
        )
    }

    private fun lines(
        grid: DistanceField,
        iso: Double,
    ) = IsoLines(march.xs, march.ys, march.starts.copyOf(march.count + 1), grid, iso)

    /** The two bodies' distances and edge noise, [e] of the way from one to the other, at the nodes near the slot's sides. */
    private fun fields(
        a: Stretched,
        b: Stretched?,
        x: Double,
        y: Double,
        w: Double,
        h: Double,
        over: Double,
        step: Double,
        e: Double,
    ): DistanceField {
        val nx = ceil((w + 14) / step).toInt() + 1 + 2 * pad
        val ny = ceil((h + over + 31) / step).toInt() + 1 + 2 * pad
        val n = nx * ny
        if (values.size < n) {
            values = FloatArray(n)
            body = FloatArray(n)
            noise = FloatArray(n)
        }
        val joins = joinRadius > 0
        if (joins && whole.size < n) {
            whole = FloatArray(n)
            give = FloatArray(n)
        }
        if (joins) give.fill(1f, 0, n)
        across.of(nx, pad, step, LEFT, a.x, a.of.nx, a.of)
        down.of(ny, pad, step, TOP, a.y, a.of.ny, a.of)
        if (b != null) {
            acrossTo.of(nx, pad, step, LEFT, b.x, b.of.nx, b.of)
            downTo.of(ny, pad, step, TOP, b.y, b.of.ny, b.of)
        }
        for (j in 0 until ny) {
            val ly = (j - pad) * step - TOP
            for (i in 0 until nx) {
                val o = j * nx + i
                val lx = (i - pad) * step - LEFT
                // Deeper in no line runs, and most of a large body is there.
                val deep = min(min(lx, w - lx), min(ly, h - ly))
                if (deep > RIM) {
                    body[o] = (-deep).toFloat()
                    noise[o] = 0f
                    continue
                }
                var d = read(a.of.body, a.of.nx, across, i, down, j) / a.small
                var s = read(a.of.noise, a.of.nx, across, i, down, j)
                if (b != null) {
                    d += (read(b.of.body, b.of.nx, acrossTo, i, downTo, j) / b.small - d) * e
                    s += (read(b.of.noise, b.of.nx, acrossTo, i, downTo, j) - s) * e
                }
                // Past the body's own grid no line runs, but a neighbour's pull reads how far it is there.
                if (joins) d += jsHypot(across.past[i], down.past[j]) / a.small
                body[o] = d.toFloat()
                noise[o] = s.toFloat()
            }
        }
        body.copyInto(values, 0, 0, n)
        val layers = if (joins) FieldLayers(whole, body, noise, give) else null
        return DistanceField(values, nx, ny, x - LEFT, y - TOP, step, pad, layers)
    }

    /** Runs [drips] over the body, as the generator does. */
    private fun runOver(
        grid: DistanceField,
        drips: List<Primitive>,
    ) {
        val s = grid.step
        for (p in drips) {
            val rr = max(p[4], p[5]) + p[6] + 1
            val i0 = max(0, floor((p[0] - rr - grid.x0) / s).toInt() + pad)
            val i1 = min(grid.nx - 1, ceil((p[0] + rr - grid.x0) / s).toInt() + pad)
            val j0 = max(0, ceil((min(p[1], p[3]) - rr - grid.y0) / s).toInt() + pad)
            val j1 = min(grid.ny - 1, floor((max(p[1], p[3]) + rr - grid.y0) / s).toInt() + pad)
            for (j in j0..j1) {
                val y = grid.y0 + (j - pad) * s
                for (i in i0..i1) {
                    val o = j * grid.nx + i
                    val x = grid.x0 + (i - pad) * s
                    val cap = unequalCapsule(x, y, p[0], p[1], p[2], p[3], p[4], p[5]) + noise[o]
                    if (joinRadius > 0) {
                        val web = max(p[6] - abs(values[o] - cap), 0.0) / p[6]
                        give[o] = min(give[o], webGive(web).toFloat())
                    }
                    values[o] = smoothMin(values[o].toDouble(), cap, p[6]).toFloat()
                }
            }
        }
    }

    /**
     * Squares the outline off under the [blocks], each by its set's share. A node goes to its block's middle so that the
     * line goes at an even pace: moved by s of the way, it lies s / (1 − s) times the middle's distance from where it was,
     * so by a plain share it would go nearly all of it in the last frame. Where the side has come away from the block, a
     * half of the block's side or more, there is nothing to square: the block would stand by itself.
     */
    private fun square(
        grid: DistanceField,
        blocks: List<MorphBlocks>,
        x: Double,
        y: Double,
    ) {
        val s = grid.step
        val nx = grid.nx
        if (blocks.isEmpty()) return
        val before = values.copyOf(nx * grid.ny)
        for (set in blocks) {
            for ((q, b) in set.blocks.withIndex()) {
                val middle = set.middles[q]
                val ci = clamp(jsRound((x + b.x + b.size / 2 - grid.x0) / s) + pad, 0.0, (nx - 1).toDouble()).toInt()
                val cj =
                    clamp(jsRound((y + b.y + b.size / 2 - grid.y0) / s) + pad, 0.0, (grid.ny - 1).toDouble()).toInt()
                // A node beside the one it was read from is no further than a step off.
                val off = max(0.0, abs(before[cj * nx + ci] - middle) - s) / (b.size / 2)
                val share = set.share * max(0.0, 1 - off)
                if (share <= 0) continue
                val reach = share * b.size * HALF_DIAGONAL
                val go = if (share >= 1) 1.0 else reach / (reach + abs(middle) * (1 - share))
                var j = max(0.0, ceil((y + b.y - grid.y0) / s) + pad).toInt()
                while (j < grid.ny && grid.y0 + (j - pad) * s < y + b.y + b.size) {
                    var i = max(0.0, ceil((x + b.x - grid.x0) / s) + pad).toInt()
                    while (i < nx && grid.x0 + (i - pad) * s < x + b.x + b.size) {
                        val v = values[j * nx + i].toDouble()
                        values[j * nx + i] = (v + (middle - v) * go).toFloat()
                        i++
                    }
                    j++
                }
            }
        }
    }

    /**
     * The drips of [of] with [share] of them out, into [out]: each goes with its place on the side and keeps its width, and
     * is drawn up until it lies so deep in the body that it changes nothing. A boil's bubble goes down the same way.
     */
    private fun drawn(
        of: Stretched,
        share: Double,
        x: Double,
        y: Double,
        h: Double,
        out: MutableList<Primitive>,
        drips: List<Primitive> = of.of.drips,
    ) {
        if (share <= 0) return
        val s = of.of
        for (p in drips) {
            val px = x + of.x.put(p[0] - s.ox)
            val hidden = max(p[4], p[5]) + p[6] + 1
            val top = min(p[1], p[3]) - s.oy < s.h / 2

            fun put(at: Double): Double {
                val own = if (top) at - s.oy else at - s.oy - s.h
                val inside = if (top) hidden else -hidden
                return y + (if (top) 0.0 else h) + inside + (own - inside) * share
            }
            out += doubleArrayOf(px, put(p[1]), px, put(p[3]), p[4], p[5], p[6])
        }
    }

    private fun blocks(
        of: Stretched,
        share: Double,
        w: Double,
        h: Double,
        sets: List<MorphBlocks> = of.of.blocks,
    ): List<MorphBlocks> {
        if (share <= 0) return emptyList()
        return sets.map { set ->
            val (dx, dy) = of.shift(set.side, set.blocks, w, h)
            MorphBlocks(
                set.side,
                set.blocks.map { Block(it.x + dx, it.y + dy, it.size) },
                set.middles,
                set.share * share,
            )
        }
    }

    /** The one mosaic of two wears [e] of the way between them: it holds the outline all along. Null where there are two. */
    private fun sameBlocks(
        from: List<MorphBlocks>,
        to: List<MorphBlocks>,
        e: Double,
    ): List<MorphBlocks>? {
        val a = from.singleOrNull() ?: return null
        val b = to.singleOrNull() ?: return null
        val same =
            a.side == b.side && a.blocks.size == b.blocks.size &&
                a.blocks.indices.all { a.blocks[it].x == b.blocks[it].x && a.blocks[it].y == b.blocks[it].y }
        if (!same) return null
        val middles = DoubleArray(b.middles.size) { a.middles[it] + (b.middles[it] - a.middles[it]) * e }
        return listOf(MorphBlocks(b.side, b.blocks, middles, a.share + (b.share - a.share) * e))
    }

    /** The flow lines of [of] at [share] of their size, each about its middle, which goes with its place in the body. */
    private fun shrunk(
        of: Stretched,
        share: Double,
        x: Double,
        y: Double,
        zone: DoubleArray?,
        out: MutableList<IntArray>,
    ) {
        if (share <= 0) return
        val s = of.of
        for (loop in s.flowLines.loops) {
            var xa = loop[0]
            var xb = xa
            var ya = loop[1]
            var yb = ya
            for (i in 2 until loop.size step 2) {
                xa = min(xa, loop[i])
                xb = max(xb, loop[i])
                ya = min(ya, loop[i + 1])
                yb = max(yb, loop[i + 1])
            }
            val cx = (xa + xb) / 2.0
            val cy = (ya + yb) / 2.0
            val tx = (x + of.x.put(cx / 10 - s.ox)) * 10
            val ty = (y + of.y.put(cy / 10 - s.oy)) * 10
            val wide = (xb - xa) / 20.0
            val tall = (yb - ya) / 20.0
            val under =
                if (zone == null) {
                    0.0
                } else {
                    val own = s.zone?.let { depth(it, cx / 10 - s.ox, cy / 10 - s.oy, wide, tall) } ?: 0.0
                    max(0.0, depth(zone, tx / 10, ty / 10, wide, tall) - own)
                }
            val size = share * max(0.0, 1 - under / ROOM)
            if (size <= 0) continue
            out +=
                IntArray(loop.size) {
                    if (it % 2 == 0) {
                        jsRound(tx + (loop[it] - cx) * size).toInt()
                    } else {
                        jsRound(ty + (loop[it] - cy) * size).toInt()
                    }
                }
        }
    }

    /** How deep a box [wide] and [tall] dp to each side of ([x], [y]) is in [zone]; 0 outside it. */
    private fun depth(
        zone: DoubleArray,
        x: Double,
        y: Double,
        wide: Double,
        tall: Double,
    ): Double {
        if (zone[2] <= 0) return 0.0
        val across = min(x + wide - zone[0], zone[0] + zone[2] - x + wide)
        val down = min(y + tall - zone[1], zone[1] + zone[3] - y + tall)
        return max(0.0, min(across, down))
    }

    private fun read(
        f: FloatArray,
        nx: Int,
        xs: Reads,
        i: Int,
        ys: Reads,
        j: Int,
    ): Double {
        val o = ys.at[j] * nx + xs.at[i]
        val u = xs.share[i]
        val v = ys.share[j]
        val a = f[o] + (f[o + 1] - f[o]) * u
        val b = f[o + nx] + (f[o + nx + 1] - f[o + nx]) * u
        return a + (b - a) * v
    }

    /** Where the nodes of one axis read a body's own grid: between [at] and the next; past its end, the end, out of any line's reach. */
    private class Reads {
        var at = IntArray(0)
        var share = DoubleArray(0)

        /** How far past the body's own grid a node is, dp of that body. */
        var past = DoubleArray(0)

        fun of(
            n: Int,
            pad: Int,
            step: Double,
            before: Double,
            side: Stretch,
            count: Int,
            of: MorphShape,
        ) {
            if (at.size < n) {
                at = IntArray(n)
                share = DoubleArray(n)
                past = DoubleArray(n)
            }
            for (i in 0 until n) {
                val own = (side.back((i - pad) * step - before) + before) / of.step + of.pad
                val on = clamp(own, 0.0, (count - 1).toDouble())
                val low = min(floor(on).toInt(), count - 2)
                at[i] = low
                share[i] = on - low
                past[i] = (own - on) * of.step
            }
        }
    }

    internal companion object {
        /** The engine's grid starts this far left of the slot and above it, dp. */
        const val LEFT = 7.0
        const val TOP = 13.0

        /** How deep inside the slot the outline, the highlight and what moves them can lie, dp. */
        private const val RIM = 16.0

        /** How deep in the words' zone, which has 6 dp of its own round them, a flow line is gone, dp. */
        private const val ROOM = 4.0

        /** The furthest a node of a block is from its middle, of the block's side. */
        private const val HALF_DIAGONAL = .7071

        /** The grid grows for a body that bulges past it, as the generator's does (B-97), dp. */
        private const val PAD = 8.0
        private const val MOST_PAD = 32.0
    }
}
