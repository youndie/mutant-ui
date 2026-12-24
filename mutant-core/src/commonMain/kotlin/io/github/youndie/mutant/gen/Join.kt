package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * One body of a group at its place (B-231): what its [frame] has at (x, y) stands at (x + [dx], y + [dy]) of the group.
 * The frame is built with [FieldCache.joinRadius] set to the group's.
 */
internal class JoinBody(
    val g: Instance,
    var frame: BodyFrame,
    var dx: Double = 0.0,
    var dy: Double = 0.0,
)

/**
 * Smoothed lines in whole tenths of a dp, as [GenPath] keeps its loops, in arrays that are kept: line `l` is
 * `data[starts[l] until starts[l + 1]]`, a start and then one quadratic after another. A line that is not [closed] ends
 * where another body's begins.
 */
internal class JoinLines {
    var data = IntArray(4096)
        private set
    var starts = IntArray(64)
        private set
    private var closed = BooleanArray(64)
    var count = 0
        private set

    fun isClosed(line: Int): Boolean = closed[line]

    internal fun clear() {
        count = 0
        starts[0] = 0
    }

    internal fun begin(isClosed: Boolean) {
        if (count + 2 > starts.size) {
            starts = starts.copyOf(starts.size * 2)
            closed = closed.copyOf(closed.size * 2)
        }
        closed[count++] = isClosed
        starts[count] = starts[count - 1]
    }

    internal fun put(
        x: Double,
        y: Double,
    ) {
        val at = starts[count]
        if (at + 2 > data.size) data = data.copyOf(data.size * 2)
        data[at] = GenPath.toTenths(x)
        data[at + 1] = GenPath.toTenths(y)
        starts[count] = at + 2
    }
}

/** One body's part of what it makes with its neighbours, in its own coordinates ([FieldJoin.join]). */
internal class JoinedBody {
    /** The fill: the body's side of the joined shape and [FILL_OVER] dp more, under its neighbour's, so no seam shows. */
    val fill = JoinLines()

    /** The outline, on the body's own side of the line between it and its neighbours and [LINE_OVER] past it. */
    val outline = JoinLines()

    /** The highlight's line, without the rows this body's own clip never shows, as [BodyFrame.highlight] is. */
    val highlight = JoinLines()

    /** The same line with every row: a neighbour's clip reaches over into them. */
    val highlightAround = JoinLines()
}

/**
 * B-231: bodies near each other as one shape (research D26). Each keeps its own grid. At its nodes the bodies, without
 * their drips, are joined by a smooth minimum of the group's radius k, which makes the neck; the drips of each then run
 * over what came out with the 4 dp the generator gives a drip. So a drip never pulls a neck. A web between two drips is
 * left as it is until the neck itself covers it ([FieldLayers.give]). A node no neighbour changes keeps the body's own value.
 *
 * Every step is the same whichever body asks and in whatever order they come: a neck is the lower of the pairs' smooth
 * minima, the drips the lowest of the bodies'. So two bodies agree on the line between them, and three need no order.
 *
 * The arrays are kept: one of these serves a group, on one thread.
 */
internal class FieldJoin {
    private val march = March()
    private var values = FloatArray(0)
    private var side = FloatArray(0)
    private var kx = DoubleArray(0)
    private var ky = DoubleArray(0)
    private var ks = DoubleArray(0)

    // One point of every body whose reach the node lies in, itself first.
    private var near = arrayOfNulls<JoinBody>(8)
    private var bare = DoubleArray(8)
    private var whole = DoubleArray(8)
    private var noise = DoubleArray(8)
    private var give = DoubleArray(8)
    private var others = arrayOfNulls<JoinBody>(8)

    /**
     * What [bodies]`[me]` draws, joined with the others at radius [k], into [out]. False when no neighbour changes it:
     * [out] is then not written, and the body draws its own [BodyFrame] as if it were alone.
     */
    fun join(
        bodies: List<JoinBody>,
        me: Int,
        k: Double,
        out: JoinedBody,
    ): Boolean {
        val body = bodies[me]
        if (!fields(bodies, body, k)) return false
        draw(body, out)
        return true
    }

    /** The joined values at [body]'s nodes into [values], and which side each is on into [side]. False: none moved. */
    private fun fields(
        bodies: List<JoinBody>,
        body: JoinBody,
        k: Double,
    ): Boolean {
        val f = body.frame.field
        val s = f.step
        val nx = f.nx
        val left = f.x0 - f.pad * s
        val top = f.y0 - f.pad * s
        val reach = 1.25 * k + BULGE
        // The nodes any neighbour is felt at.
        var i0 = nx
        var i1 = -1
        var j0 = f.ny
        var j1 = -1
        var m = 0
        if (others.size < bodies.size) {
            others = arrayOfNulls(bodies.size)
            near = arrayOfNulls(bodies.size)
            bare = DoubleArray(bodies.size)
            whole = DoubleArray(bodies.size)
            noise = DoubleArray(bodies.size)
            give = DoubleArray(bodies.size)
        }
        for (q in bodies.indices) {
            val o = bodies[q]
            if (o === body) continue
            val el = o.g.slot
            val x = o.dx + el.ox - body.dx - left
            val y = o.dy + el.oy - body.dy - top
            val a = max(0, ceil((x - reach) / s).toInt())
            val b = min(nx - 1, floor((x + el.w + reach) / s).toInt())
            val c = max(0, ceil((y - reach) / s).toInt())
            val d = min(f.ny - 1, floor((y + el.h + el.over + reach) / s).toInt())
            if (a > b || c > d) continue
            others[m++] = o
            i0 = min(i0, a)
            i1 = max(i1, b)
            j0 = min(j0, c)
            j1 = max(j1, d)
        }
        if (m == 0) return false
        val n = nx * f.ny
        if (values.size < n) {
            values = FloatArray(n)
            side = FloatArray(n)
        }
        f.values.copyInto(values, 0, 0, n)
        side.fill(OURS, 0, n)
        val layers = checkNotNull(f.layers) { "a joined body's frame is built with its cache's joinRadius set" }
        val cap = k / 4 + FILL_OVER
        var any = false
        for (j in j0..j1) {
            val y = top + j * s + body.dy
            for (i in i0..i1) {
                val o = j * nx + i
                val own = f.values[o].toDouble()
                // Deeper in, a join only deepens it, and no line runs there. Further out the point is a neighbour's.
                if (own <= DEEP) continue
                if (own > cap + 2 * s) {
                    side[o] = THEIRS
                    continue
                }
                val x = left + i * s + body.dx
                near[0] = body
                bare[0] = layers.body[o].toDouble()
                whole[0] = layers.whole[o].toDouble()
                noise[0] = layers.noise[o].toDouble()
                give[0] = layers.give[o].toDouble()
                var c = 1
                var most = -1e9
                var drawn = own
                for (q in 0 until m) {
                    val b = checkNotNull(others[q])
                    val el = b.g.slot
                    val bx = x - b.dx
                    val by = y - b.dy
                    if (bx < el.ox - reach || bx > el.ox + el.w + reach) continue
                    if (by < el.oy - reach || by > el.oy + el.h + el.over + reach) continue
                    if (further(b.frame.field, bx, by, own + k + UNFELT)) continue
                    near[c] = b
                    drawn = min(drawn, read(b.frame.field, bx, by, c))
                    most = max(most, whole[0] - whole[c])
                    c++
                }
                if (c == 1) continue
                side[o] = most.toFloat()
                val joined = joinedAt(bodies, c, x, y, k, drawn)
                if (joined != own) {
                    values[o] = max(joined, own - cap).toFloat()
                    any = true
                }
            }
        }
        return any
    }

    /**
     * The joined distance at (x, y) of the group, from the [count] bodies in [near]; [drawn] is the nearest one's as it is
     * drawn alone, under its mosaic, and what comes back where none pulls.
     */
    private fun joinedAt(
        bodies: List<JoinBody>,
        count: Int,
        x: Double,
        y: Double,
        k: Double,
        drawn: Double,
    ): Double {
        // The two nearest bodies, each without its edge noise. The lowest of the pairs' smooth minima is theirs.
        var first = 0
        var low = bare[0] - noise[0]
        var next = Double.MAX_VALUE
        var alone = whole[0]
        for (q in 1 until count) {
            val b = bare[q] - noise[q]
            if (b < low) {
                next = low
                low = b
                first = q
            } else if (b < next) {
                next = b
            }
            alone = min(alone, whole[q])
        }
        val unmoved = bare[first]
        val weight = max(k - (next - low), 0.0) / k
        val neck = if (weight > 0) min(unmoved, smoothMin(low, next, k) + noise[first]) else unmoved
        var joined = neck
        for (q in 0 until count) {
            // A web between two drips is about to shut by itself, and any pull would shut it: the pull lets it be.
            val body = unmoved - (unmoved - neck) * give[q]
            joined =
                min(
                    joined,
                    when {
                        // Nothing moved the body here: its drips lie as they were.
                        body == bare[q] -> whole[q]

                        // No drip here, or none near enough to blend with the neck.
                        whole[q] >= bare[q] - 1e-4 || whole[q] > body + DRIP_BLEND -> body

                        else -> dripsAt(body, checkNotNull(near[q]), x, y, noise[q])
                    },
                )
        }
        // The mosaic is laid over the join and melts where the neck is: a block is one level, so a pull that grows across
        // it would fill its far side first and leave a strip.
        val blocks = drawn - alone
        val pulled = min(joined, alone)
        if (pulled == alone && (blocks == 0.0 || weight == 0.0)) return drawn
        val melted = (1 - weight) * (1 - weight)
        return drawn + (pulled + blocks * melted * melted - drawn) * clear(bodies, x, y)
    }

    /** The drips and drops of [b] run over a body of distance [body] at (x, y) of the group, as `distanceField` runs them. */
    private fun dripsAt(
        body: Double,
        b: JoinBody,
        x: Double,
        y: Double,
        noise: Double,
    ): Double {
        val prims = b.frame.primitives
        val px = x - b.dx
        val py = y - b.dy
        var d = body
        for (q in prims.indices) {
            val p = prims[q]
            // Further than this a shape changes nothing at the level the lines run.
            val rr = max(p[4], p[5]) + p[6] + FILL_OVER + DRIP_BLEND
            if (px < p[0] - rr || px > p[0] + rr || py < min(p[1], p[3]) - rr || py > max(p[1], p[3]) + rr) continue
            d = smoothMin(d, unequalCapsule(px, py, p[0], p[1], p[2], p[3], p[4], p[5]) + noise, p[6])
        }
        return d
    }

    /** How much of the join is left at (x, y): 1 clear of every body's clean zone, nothing at a zone's edge and in it (D5). */
    private fun clear(
        bodies: List<JoinBody>,
        x: Double,
        y: Double,
    ): Double {
        var left = 1.0
        for (q in bodies.indices) {
            val b = bodies[q]
            val el = b.g.slot
            val z = el.cleanZone
            if (z[2] <= 0) continue
            val zx = b.dx + el.ox + z[0]
            val zy = b.dy + el.oy + z[1]
            val ax = max(max(zx - x, x - zx - z[2]), 0.0)
            val ay = max(max(zy - y, y - zy - z[3]), 0.0)
            if (ax >= ZONE_FADE || ay >= ZONE_FADE) continue
            left = min(left, smoothstep(0.0, ZONE_FADE, jsHypot(ax, ay)))
        }
        return left
    }

    /**
     * [bare], [whole], [noise] and [give] of the body in [slot], between the nodes of [f] around (x, y); past the grid, its
     * edge's and the way there. Returns the distance as the body is drawn, under its mosaic.
     */
    private fun read(
        f: DistanceField,
        x: Double,
        y: Double,
        slot: Int,
    ): Double {
        val gx = (x - f.x0) / f.step + f.pad
        val gy = (y - f.y0) / f.step + f.pad
        val cx = clamp(gx, 0.0, f.nx - 1.0)
        val cy = clamp(gy, 0.0, f.ny - 1.0)
        val i = min(cx.toInt(), f.nx - 2)
        val j = min(cy.toInt(), f.ny - 2)
        val o = j * f.nx + i
        val past = if (cx == gx && cy == gy) 0.0 else jsHypot(gx - cx, gy - cy) * f.step
        val layers = checkNotNull(f.layers)
        bare[slot] = between(layers.body, f.nx, o, cx - i, cy - j) + past
        whole[slot] = between(layers.whole, f.nx, o, cx - i, cy - j) + past
        noise[slot] = between(layers.noise, f.nx, o, cx - i, cy - j)
        give[slot] = between(layers.give, f.nx, o, cx - i, cy - j)
        return between(f.values, f.nx, o, cx - i, cy - j) + past
    }

    /** Whether the body of [f] is more than [than] dp from (x, y), by the node beside it: too far to be felt, and quick to know. */
    private fun further(
        f: DistanceField,
        x: Double,
        y: Double,
        than: Double,
    ): Boolean {
        val i = ((x - f.x0) / f.step + f.pad).toInt()
        val j = ((y - f.y0) / f.step + f.pad).toInt()
        return i in 0 until f.nx && j in 0 until f.ny && f.values[j * f.nx + i] > than
    }

    private fun between(
        a: FloatArray,
        nx: Int,
        o: Int,
        u: Double,
        v: Double,
    ): Double {
        val top = a[o] + (a[o + 1] - a[o]) * u
        val bottom = a[o + nx] + (a[o + nx + 1] - a[o + nx]) * u
        return top + (bottom - top) * v
    }

    /**
     * The lines of [values], as [FrameSteps.frame] draws a body's own, and the outline cut where a neighbour's side begins.
     * A hole is drawn at any width: the body's own narrow ones are shut in its field ([IsoLines.shutHoles]), and one
     * between it and a neighbour closes by itself as they move, where leaving it out below 5 dp would be a jump. A piece
     * apart that is all a neighbour's, such as a drop of its, is left to the neighbour.
     */
    private fun draw(
        body: JoinBody,
        out: JoinedBody,
    ) {
        val f = body.frame.field
        val el = body.g.slot
        march.lines(f, values, 0.0)
        out.fill.clear()
        out.outline.clear()
        for (l in 0 until march.count) {
            val n = thin(l, OUTLINE_STEP)
            if (n < 3) continue
            val from = sides(f, n)
            if (from == THEIR_LOOP && !isHole(f, l)) continue
            closed(out.fill, n)
            if (from != THEIR_LOOP) ownSide(out.outline, n, from)
        }
        march.lines(
            f,
            values,
            HIGHLIGHT,
            ceil((el.r + 19) / f.step).toInt() + f.pad,
            floor((el.h + 7) / f.step).toInt() + f.pad,
        )
        loops(out.highlight)
        march.lines(f, values, HIGHLIGHT)
        loops(out.highlightAround)
    }

    private fun loops(out: JoinLines) {
        out.clear()
        for (l in 0 until march.count) {
            val n = thin(l, HIGHLIGHT_STEP)
            if (n >= 3) closed(out, n)
        }
    }

    /** Loop [l]'s points into [kx] and [ky], those nearer than [step] to the last one left out, as [GenPathBuilder] does. */
    private fun thin(
        l: Int,
        step: Double,
    ): Int {
        val a = march.starts[l]
        val b = march.starts[l + 1]
        if (kx.size < b - a) {
            kx = DoubleArray(march.xs.size)
            ky = DoubleArray(march.xs.size)
            ks = DoubleArray(march.xs.size)
        }
        var n = 0
        for (i in a until b) {
            val x = march.xs[i].toDouble()
            val y = march.ys[i].toDouble()
            if (n == 0 || abs(x - kx[n - 1]) + abs(y - ky[n - 1]) > step) {
                kx[n] = x
                ky[n] = y
                n++
            }
        }
        return n
    }

    private fun closed(
        out: JoinLines,
        n: Int,
    ) {
        out.begin(true)
        out.put((kx[n - 1] + kx[0]) / 2, (ky[n - 1] + ky[0]) / 2)
        for (i in 0 until n) {
            val q = if (i + 1 == n) 0 else i + 1
            out.put(kx[i], ky[i])
            out.put((kx[i] + kx[q]) / 2, (ky[i] + ky[q]) / 2)
        }
    }

    /**
     * Whose side each of the [n] points in [kx] and [ky] is on, into [ks]: above 0 a neighbour's. Returns one of a
     * neighbour's to walk the loop from, [OUR_LOOP] where there is none and [THEIR_LOOP] where they all are.
     */
    private fun sides(
        f: DistanceField,
        n: Int,
    ): Int {
        var from = OUR_LOOP
        var ours = false
        for (i in 0 until n) {
            val gx = clamp((kx[i] - f.x0) / f.step + f.pad, 0.0, f.nx - 1.0)
            val gy = clamp((ky[i] - f.y0) / f.step + f.pad, 0.0, f.ny - 1.0)
            val a = min(gx.toInt(), f.nx - 2)
            val b = min(gy.toInt(), f.ny - 2)
            ks[i] = between(side, f.nx, b * f.nx + a, gx - a, gy - b) - LINE_OVER
            if (ks[i] > 0) from = i else ours = true
        }
        return if (ours) from else THEIR_LOOP
    }

    /**
     * Whether loop [l] is a hole: the node just left of its leftmost point is in the shape. Its middle does not tell: a
     * piece of two lobes has it outside.
     */
    private fun isHole(
        f: DistanceField,
        l: Int,
    ): Boolean {
        var p = march.starts[l]
        for (q in p until march.starts[l + 1]) if (march.xs[q] < march.xs[p]) p = q
        val i = ceil((march.xs[p] - f.x0) / f.step - ON_NODE).toInt() - 1 + f.pad
        val j = jsRound((march.ys[p] - f.y0) / f.step).toInt() + f.pad
        return i >= 0 && values[j * f.nx + i] < 0
    }

    /** The loop in [kx] and [ky] where it is this body's: whole, or its runs, each ending on the line between the bodies. */
    private fun ownSide(
        out: JoinLines,
        n: Int,
        from: Int,
    ) {
        if (from == OUR_LOOP) {
            closed(out, n)
            return
        }
        // From a point of the neighbour's, round the loop: each run is smoothed as the whole line is.
        for (r in 0 until n) {
            val i = (from + r) % n
            val q = (from + r + 1) % n
            val si = ks[i]
            val sq = ks[q]
            if (si > 0 && sq > 0) continue
            val mx = (kx[i] + kx[q]) / 2
            val my = (ky[i] + ky[q]) / 2
            if (si <= 0 && sq <= 0) {
                out.put(kx[i], ky[i])
                out.put(mx, my)
                continue
            }
            val t = si / (si - sq)
            val ex = kx[i] + (kx[q] - kx[i]) * t
            val ey = ky[i] + (ky[q] - ky[i]) * t
            if (si > 0) {
                out.begin(false)
                out.put(ex, ey)
                if (t < .5) {
                    out.put((ex + mx) / 2, (ey + my) / 2)
                    out.put(mx, my)
                }
            } else {
                out.put(kx[i], ky[i])
                if (t < .5) {
                    out.put(ex, ey)
                } else {
                    out.put(mx, my)
                    out.put((ex + mx) / 2, (ey + my) / 2)
                    out.put(ex, ey)
                }
            }
        }
    }

    private companion object {
        /** How far, in dp, a body's outline can stand past its slot and its drips' reach, with room to spare. */
        const val BULGE = 10.0

        /** How far a fill goes on past what the neck adds, under the neighbour's. */
        const val FILL_OVER = 2.0

        /**
         * How much nearer, dp, a neighbour may be where the outline still goes on: about half of it past the line between
         * the two. Each marches its own grid, so where a neck is just about to stand or shut the two ends can miss.
         */
        const val LINE_OVER = 2.5

        /** Past the blend radius, what the edge noise, a drip's blend, a mosaic block and a node's distance can add up to, dp. */
        const val UNFELT = 12.0

        /** Deeper than this no line is drawn: the highlight runs at 3.4 dp and a join only deepens. */
        const val DEEP = -8.0

        /** The widest blend a drip has, 4 dp at full scale (`primitives`). */
        const val DRIP_BLEND = 4.0

        /** The way from a clean zone's edge over which the join comes back, in dp. */
        const val ZONE_FADE = 4.0

        /** A point this near a node, in cells, is on it. */
        const val ON_NODE = 1e-3

        const val OUR_LOOP = -1
        const val THEIR_LOOP = -2

        const val OURS = -99f
        const val THEIRS = 99f
    }
}
