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
    /** B-232: its halves of the strands that hold it to others. */
    var arms: List<NeckArm> = emptyList(),
    /** How much of the radius it is joined over with each body of the list, 0…1, itself counted; null: all of it. */
    var pulls: List<Double>? = null,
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

/**
 * One body's part of what it makes with its neighbours, in its own coordinates ([FieldJoin.join]): what it draws instead
 * of its own frame. It goes on some way over the neighbour's side, with its outline, so the bodies are drawn one after the
 * other in whatever order: the later one covers the earlier one's end by the same shape (B-233).
 */
internal class JoinedBody {
    /** The fill: the body's side of the joined shape and, over its neighbour's, what lies within `k / 4 + 2` dp of the body. */
    val fill = JoinLines()

    /** The outline: the edge of the joined shape where [fill] reaches it, and not where the fill ends inside the shape. */
    val outline = JoinLines()

    /** The highlight's line, without the rows this body's own clip never shows, as [BodyFrame.highlight] is. */
    val highlight = JoinLines()
}

/**
 * B-231: bodies near each other as one shape (research D26). Each keeps its own grid. At its nodes the bodies, without
 * their drips, are joined by a smooth minimum of the group's radius k, which makes the neck; the drips of each then run
 * over what came out with the 4 dp the generator gives a drip. So a drip never pulls a neck. A web between two drips is
 * left as it is until the neck itself covers it ([FieldLayers.give]). A node no neighbour changes keeps the body's own value.
 *
 * B-232: a neck catches and tears in time. How far a pair's join has come is its share of the radius ([JoinBody.pulls]), and
 * a strand ([JoinBody.arms]) runs over all the rest as a drip does, each body having the half that is on its side.
 *
 * Every step is the same whichever body asks and in whatever order they come: a neck is the lower of the pairs' smooth
 * minima, the drips the lowest of the bodies'. So two bodies draw the same shape where both do, and three need no order.
 *
 * The arrays are kept: one of these serves a group, on one thread.
 */
internal class FieldJoin {
    private val march = March()
    private var values = FloatArray(0)
    private var side = FloatArray(0)
    private var deep = FloatArray(0)
    private var kx = DoubleArray(0)
    private var ky = DoubleArray(0)
    private var ks = DoubleArray(0)

    // One point of every body whose reach the node lies in, itself first.
    private var near = arrayOfNulls<JoinBody>(8)
    private var nearAt = IntArray(8)
    private var bare = DoubleArray(8)
    private var whole = DoubleArray(8)
    private var noise = DoubleArray(8)
    private var give = DoubleArray(8)
    private var others = arrayOfNulls<JoinBody>(8)
    private var othersAt = IntArray(8)

    // The strands' halves, eight numbers each: the capsule in the group's dp, how far it is felt, and 1 for the body's own.
    private var arms = DoubleArray(64)
    private var armCount = 0

    // The nearest of them at the last [armsAt], any body's and the body's own.
    private var arm = NO_ARM
    private var ownArm = NO_ARM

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
        if (!fields(bodies, me, k)) return false
        draw(body, out)
        return true
    }

    /**
     * The joined values at [body]'s nodes into [deep]; into [values] the same as far as the body's fill goes, and into [side]
     * how far a node is past that. False: none moved.
     */
    private fun fields(
        bodies: List<JoinBody>,
        me: Int,
        k: Double,
    ): Boolean {
        val body = bodies[me]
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
            othersAt = IntArray(bodies.size)
            near = arrayOfNulls(bodies.size)
            nearAt = IntArray(bodies.size)
            bare = DoubleArray(bodies.size)
            whole = DoubleArray(bodies.size)
            noise = DoubleArray(bodies.size)
            give = DoubleArray(bodies.size)
        }
        armCount = 0
        for (a in body.arms) {
            val o = put(a, body, true)
            // To the end of the fill past it, and as far as it blends.
            val r = arms[o + 6] + 2 * s
            i0 = min(i0, max(0, floor((min(arms[o], arms[o + 2]) - r - body.dx - left) / s).toInt()))
            i1 = max(i1, min(nx - 1, ceil((max(arms[o], arms[o + 2]) + r - body.dx - left) / s).toInt()))
            j0 = min(j0, max(0, floor((min(arms[o + 1], arms[o + 3]) - r - body.dy - top) / s).toInt()))
            j1 = max(j1, min(f.ny - 1, ceil((max(arms[o + 1], arms[o + 3]) + r - body.dy - top) / s).toInt()))
        }
        for (q in bodies.indices) {
            val o = bodies[q]
            if (q == me) continue
            val el = o.g.slot
            val x = o.dx + el.ox - body.dx - left
            val y = o.dy + el.oy - body.dy - top
            val a = max(0, ceil((x - reach) / s).toInt())
            val b = min(nx - 1, floor((x + el.w + reach) / s).toInt())
            val c = max(0, ceil((y - reach) / s).toInt())
            val d = min(f.ny - 1, floor((y + el.h + el.over + reach) / s).toInt())
            if (a > b || c > d) continue
            for (h in o.arms) put(h, o, false)
            othersAt[m] = q
            others[m++] = o
            i0 = min(i0, a)
            i1 = max(i1, b)
            j0 = min(j0, c)
            j1 = max(j1, d)
        }
        if (m == 0 && armCount == 0) return false
        val n = nx * f.ny
        if (values.size < n) {
            values = FloatArray(n)
            side = FloatArray(n)
            deep = FloatArray(n)
        }
        f.values.copyInto(values, 0, 0, n)
        f.values.copyInto(deep, 0, 0, n)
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
                val x = left + i * s + body.dx
                armsAt(x, y)
                // The body goes as far as its half of a strand, and a fill ends sooner past that.
                val out = min(own, ownArm + cap - FILL_OVER)
                if (out > cap + 2 * s) {
                    side[o] = THEIRS
                    continue
                }
                near[0] = body
                nearAt[0] = me
                bare[0] = layers.body[o].toDouble()
                whole[0] = layers.whole[o].toDouble()
                noise[0] = layers.noise[o].toDouble()
                give[0] = layers.give[o].toDouble()
                var c = 1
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
                    nearAt[c] = othersAt[q]
                    drawn = min(drawn, read(b.frame.field, bx, by, c))
                    c++
                }
                if (c == 1 && arm >= own + NeckPlace.ARM_BLEND) continue
                val zone = clear(bodies, x, y)
                val joined = joinedAt(c, x, y, k, drawn, zone)
                // No fill of a neighbour's goes into a clean zone: the words under it would be covered.
                val end = out - cap * zone
                side[o] = (end - joined).toFloat()
                if (joined != own) {
                    deep[o] = joined.toFloat()
                    values[o] = max(joined, end).toFloat()
                    any = true
                }
            }
        }
        return any
    }

    /**
     * The joined distance at (x, y) of the group, from the [count] bodies in [near]; [drawn] is the nearest one's as it is
     * drawn alone, under its mosaic, and what comes back where none pulls; [zone] is how much of the join a clean zone leaves.
     */
    private fun joinedAt(
        count: Int,
        x: Double,
        y: Double,
        k: Double,
        drawn: Double,
        zone: Double,
    ): Double {
        // The nearest body, each taken without its edge noise.
        var first = 0
        var alone = whole[0]
        for (q in 1 until count) {
            if (bare[q] - noise[q] < bare[first] - noise[first]) first = q
            alone = min(alone, whole[q])
        }
        val unmoved = bare[first]
        // The lowest of the pairs' smooth minima, each over as much of the radius as that pair's neck has come to.
        var neck = unmoved
        var weight = 0.0
        for (q in 0 until count) {
            for (o in q + 1 until count) {
                val pull = near[q]?.pulls?.get(nearAt[o]) ?: 1.0
                if (pull <= 0) continue
                val a = bare[q] - noise[q]
                val b = bare[o] - noise[o]
                val over = k * pull
                val w = max(over - abs(a - b), 0.0) / over
                if (w == 0.0) continue
                neck = min(neck, smoothMin(a, b, over) + noise[if (b < a) o else q])
                weight = max(weight, w * pull)
            }
        }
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
        // A strand runs over it all, whoever has its half: the nearest one, so that three need no order either.
        if (arm < joined + NeckPlace.ARM_BLEND) {
            joined = smoothMin(joined, arm, NeckPlace.ARM_BLEND)
            weight = max(weight, clamp01(1 - arm / NeckPlace.ARM_BLEND))
        }
        // The mosaic is laid over the join and melts where the neck is: a block is one level, so a pull that grows across
        // it would fill its far side first and leave a strip.
        val blocks = drawn - alone
        val pulled = min(joined, alone)
        if (pulled == alone && (blocks == 0.0 || weight == 0.0)) return drawn
        val melted = (1 - weight) * (1 - weight)
        return drawn + (pulled + blocks * melted * melted - drawn) * zone
    }

    /** Takes [a], a half of [b]'s strand, into [arms] where it stands in the group; where it is there. */
    private fun put(
        a: NeckArm,
        b: JoinBody,
        own: Boolean,
    ): Int {
        val o = armCount++ * ARM
        if (o + ARM > arms.size) arms = arms.copyOf(arms.size * 2)
        val x = b.dx + b.g.slot.ox
        val y = b.dy + b.g.slot.oy
        arms[o] = x + a.x0
        arms[o + 1] = y + a.y0
        arms[o + 2] = x + a.x1
        arms[o + 3] = y + a.y1
        arms[o + 4] = a.root
        arms[o + 5] = a.tip
        arms[o + 6] = max(a.root, a.tip) + NeckPlace.ARM_BLEND + FILL_OVER
        arms[o + 7] = if (own) 1.0 else 0.0
        return o
    }

    /** The distance to the nearest strand's half at (x, y) into [arm], and to the body's own into [ownArm]. */
    private fun armsAt(
        x: Double,
        y: Double,
    ) {
        arm = NO_ARM
        ownArm = NO_ARM
        for (q in 0 until armCount) {
            val o = q * ARM
            // Further than this it is not felt: past the deepest a line is drawn and the blend.
            val r = arms[o + 6] + ARM_FELT
            if (x < min(arms[o], arms[o + 2]) - r || x > max(arms[o], arms[o + 2]) + r) continue
            if (y < min(arms[o + 1], arms[o + 3]) - r || y > max(arms[o + 1], arms[o + 3]) + r) continue
            val d =
                unequalCapsule(x, y, arms[o], arms[o + 1], arms[o + 2], arms[o + 3], arms[o + 4], arms[o + 5])
            arm = min(arm, d)
            if (arms[o + 7] > 0) ownArm = min(ownArm, d)
        }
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
     * The lines of [values], as [FrameSteps.frame] draws a body's own, the outline cut where the fill ends inside the shape;
     * the highlight's of [deep], which has no such end. A hole is drawn at any width: the body's own narrow ones are shut in
     * its field ([IsoLines.shutHoles]), and one between it and a neighbour closes by itself as they move, where leaving it
     * out below 5 dp would be a jump.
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
            closed(out.fill, n)
            inked(out.outline, n, ends(f, n))
        }
        march.lines(
            f,
            deep,
            HIGHLIGHT,
            ceil((el.r + 19) / f.step).toInt() + f.pad,
            floor((el.h + 7) / f.step).toInt() + f.pad,
        )
        out.highlight.clear()
        for (l in 0 until march.count) {
            val n = thin(l, HIGHLIGHT_STEP)
            if (n >= 3) closed(out.highlight, n)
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
     * How far past the end of the fill each of the [n] points in [kx] and [ky] is, into [ks]: above 0 it is that end, not the
     * shape's edge. Returns such a point to walk the loop from, or [NO_END].
     */
    private fun ends(
        f: DistanceField,
        n: Int,
    ): Int {
        var from = NO_END
        for (i in 0 until n) {
            val gx = clamp((kx[i] - f.x0) / f.step + f.pad, 0.0, f.nx - 1.0)
            val gy = clamp((ky[i] - f.y0) / f.step + f.pad, 0.0, f.ny - 1.0)
            val a = min(gx.toInt(), f.nx - 2)
            val b = min(gy.toInt(), f.ny - 2)
            ks[i] = between(side, f.nx, b * f.nx + a, gx - a, gy - b)
            if (ks[i] > 0) from = i
        }
        return from
    }

    /** The loop in [kx] and [ky] where it is the shape's edge: whole, or its runs, each ending where the fill does. */
    private fun inked(
        out: JoinLines,
        n: Int,
        from: Int,
    ) {
        if (from == NO_END) {
            closed(out, n)
            return
        }
        // From a point of the fill's end, round the loop: each run is smoothed as the whole line is.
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

        /** How far a fill goes on past what the neck adds, over the neighbour's side. */
        const val FILL_OVER = 2.0

        /** Past the blend radius, what the edge noise, a drip's blend, a mosaic block and a node's distance can add up to, dp. */
        const val UNFELT = 12.0

        /** Deeper than this no line is drawn: the highlight runs at 3.4 dp and a join only deepens. */
        const val DEEP = -8.0

        /** The widest blend a drip has, 4 dp at full scale (`primitives`). */
        const val DRIP_BLEND = 4.0

        /** The way from a clean zone's edge over which the join comes back, in dp. */
        const val ZONE_FADE = 4.0

        const val NO_END = -1

        /** The numbers a strand's half has in [arms], and its distance where there is none. */
        const val ARM = 8
        const val NO_ARM = 1e6

        /** A fill's end may lie this far from a strand, dp, past the blend: what its cap and two nodes come to. */
        const val ARM_FELT = 4.0

        const val OURS = -99f
        const val THEIRS = 99f
    }
}
