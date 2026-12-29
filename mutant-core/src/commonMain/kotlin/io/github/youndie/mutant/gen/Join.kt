package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
    /** B-235: which bodies of the list it is drawn over: it ends where it meets them. Null: none. */
    var over: List<Boolean>? = null,
    /** The width of its outline, dp. */
    var ink: Double = 3.0,
    /** Whether it needs [JoinedBody.shape]: a shadow of its own is not to fall on a neighbour. */
    var casts: Boolean = false,
    /** Whether it needs [JoinedBody.still]: it is in error. */
    var red: Boolean = false,
    /** B-237: the body of the list it is on its way out of, or into: it shows only past that one's edge. −1: none. */
    var outOf: Int = -1,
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
    private var widths = IntArray(64)
    var count = 0
        private set

    fun isClosed(line: Int): Boolean = closed[line]

    /** How wide [line] is inked, in quarters of a dp (B-235). */
    fun width(line: Int): Int = widths[line]

    internal fun clear() {
        count = 0
        starts[0] = 0
    }

    internal fun begin(
        isClosed: Boolean,
        width: Int = 0,
    ) {
        if (count + 2 > starts.size) {
            starts = starts.copyOf(starts.size * 2)
            closed = closed.copyOf(closed.size * 2)
            widths = widths.copyOf(widths.size * 2)
        }
        widths[count] = width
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
 * of its own frame. The bodies are drawn one after the other: the later one ends at the seam, where it and the other are
 * equally near, and the earlier one goes on under it some way, with its outline, so nothing shows between them (B-233, B-235).
 */
internal class JoinedBody {
    /** The fill: the body's side of the joined shape and, under a later neighbour's, what lies within `k / 4 + 2` dp of the body. */
    val fill = JoinLines()

    /** The joined shape as far from the body as its shadow reaches, whoever is drawn later, where [JoinBody.casts]. */
    val shape = JoinLines()

    /** The part of the edge that is the body's own whatever its neighbours do, where [JoinBody.red]: the red runs there alone (B-235). */
    val still = JoinLines()

    /** The outline: the edge of the joined shape where [fill] reaches it, and not where the fill ends inside the shape. */
    val outline = JoinLines()

    /** The highlight's line, without the rows this body's own clip never shows, as [BodyFrame.highlight] is. */
    val highlight = JoinLines()
}

/** A joined body at the nodes of its field, in arrays that may be longer and are the next join's: the lines of [JoinedBody] are in them. */
internal class JoinedValues(
    /** The fill, inside below 0. */
    val fill: FloatArray,
    /** The joined shape whoever ends in it: the highlight's line is this one's. */
    val deep: FloatArray,
    /** How far past the fill's own edge a node is: no outline where it is above 0. */
    val past: FloatArray,
    /** What the body's shadow does not fall on. */
    val shape: FloatArray,
    /** How wide the outline is, dp. */
    val ink: FloatArray,
)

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
    private var shape = FloatArray(0)
    private var wide = FloatArray(0)
    private var stir = FloatArray(0)
    private var kx = DoubleArray(0)
    private var ky = DoubleArray(0)
    private var ks = DoubleArray(0)
    private var kw = IntArray(0)

    // Where the last [at] fell in its cell.
    private var gu = 0.0
    private var gv = 0.0

    // One point of every body whose reach the node lies in, itself first.
    private var near = Array(8) { Near() }
    private var others = arrayOfNulls<JoinBody>(8)
    private var othersAt = IntArray(8)

    // The strands' halves, eight numbers each: the capsule in the group's dp, how far it is felt, and whose it is.
    private val arms = ArrayList<Arm>()
    private var armCount = 0

    // The nearest of them at the last [armsAt], any body's and the body's own.
    private var arm = NO_ARM
    private var ownArm = NO_ARM

    // The nearest of each body's.
    private var armOf = DoubleArray(8)

    // What a row of nodes is near to, found once a row (B-234): every node asked it of every strand, clean zone and drip.
    private val rowArms = ArrayList<Arm>()

    private val zones = ArrayList<Zone>()
    private var zoneCount = 0
    private val rowZones = ArrayList<Zone>()

    // The others the row is in reach of, by their place in [others].
    private var rowOthers = IntArray(8)
    private var rowOtherCount = 0

    // Every body's drips, and the row's.
    private var drips = Array(8) { Drips() }

    // How much of the radius each body is joined over with each, a row a body.
    private var pullOf = DoubleArray(64)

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
     * What [read] makes of the values [join] draws its lines from, at every node of [bodies]`[me]`'s field; null when no neighbour
     * changes it. For the shader, which draws the lines itself (B-234).
     */
    fun <T> joined(
        bodies: List<JoinBody>,
        me: Int,
        k: Double,
        read: (JoinedValues) -> T,
    ): T? = if (fields(bodies, me, k)) read(JoinedValues(values, deep, side, shape, wide)) else null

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
            near = Array(bodies.size) { Near() }
            armOf = DoubleArray(bodies.size)
            rowOthers = IntArray(bodies.size)
            drips = Array(bodies.size) { Drips() }
            pullOf = DoubleArray(bodies.size * bodies.size)
        }
        armCount = 0
        for (a in body.arms) {
            val o = put(a, body, me)
            // To the end of the fill past it, and as far as it blends.
            val r = o.felt + 2 * s
            i0 = min(i0, max(0, floor((min(o.x0, o.x1) - r - body.dx - left) / s).toInt()))
            i1 = max(i1, min(nx - 1, ceil((max(o.x0, o.x1) + r - body.dx - left) / s).toInt()))
            j0 = min(j0, max(0, floor((min(o.y0, o.y1) - r - body.dy - top) / s).toInt()))
            j1 = max(j1, min(f.ny - 1, ceil((max(o.y0, o.y1) + r - body.dy - top) / s).toInt()))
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
            for (h in o.arms) put(h, o, q)
            othersAt[m] = q
            others[m++] = o
            i0 = min(i0, a)
            i1 = max(i1, b)
            j0 = min(j0, c)
            j1 = max(j1, d)
        }
        if (m == 0 && armCount == 0) return false
        gather(bodies)
        val n = nx * f.ny
        if (values.size < n) {
            values = FloatArray(n)
            side = FloatArray(n)
            deep = FloatArray(n)
            shape = FloatArray(n)
            wide = FloatArray(n)
            stir = FloatArray(n)
        }
        f.values.copyInto(values, 0, 0, n)
        f.values.copyInto(deep, 0, 0, n)
        f.values.copyInto(shape, 0, 0, n)
        side.fill(OURS, 0, n)
        stir.fill(OURS, 0, n)
        wide.fill(body.ink.toFloat(), 0, n)
        val layers = checkNotNull(f.layers) { "a joined body's frame is built with its cache's joinRadius set" }
        val cap = k / 4 + FILL_OVER
        val skip = cap + 2 * s + if (body.casts) SHADE else 0.0
        var any = false
        for (j in j0..j1) {
            val y = top + j * s + body.dy
            row(m, y, reach, bodies.size)
            // Nothing of a neighbour's is felt in this row: only where the body's own fill ends is to be told.
            val alone = rowOtherCount == 0 && rowArms.isEmpty()
            for (i in i0..i1) {
                val o = j * nx + i
                val own = f.values[o].toDouble()
                // Deeper in, a join only deepens it, and no line runs there. Further out the point is a neighbour's.
                if (own <= DEEP && body.outOf < 0) continue
                val x = left + i * s + body.dx
                if (alone && !body.red) {
                    if (own > skip) {
                        side[o] = THEIRS
                        stir[o] = THEIRS
                    }
                    continue
                }
                armsAt(x, y, me, bodies.size)
                // The body goes as far as its half of a strand, and a fill ends sooner past that.
                val out = min(own, ownArm + cap - FILL_OVER)
                if (out > skip) {
                    side[o] = THEIRS
                    stir[o] = THEIRS
                    continue
                }
                val mine = near[0]
                mine.body = body
                mine.at = me
                mine.bare = layers.body[o].toDouble()
                mine.whole = layers.whole[o].toDouble()
                mine.noise = layers.noise[o].toDouble()
                mine.give = layers.give[o].toDouble()
                var c = 1
                var drawn = own
                for (r in 0 until rowOtherCount) {
                    val q = rowOthers[r]
                    val b = checkNotNull(others[q])
                    val el = b.g.slot
                    val bx = x - b.dx
                    val by = y - b.dy
                    if (bx < el.ox - reach || bx > el.ox + el.w + reach) continue
                    if (othersAt[q] != body.outOf && further(b.frame.field, bx, by, own + k + UNFELT)) continue
                    val its = near[c++]
                    its.body = b
                    its.at = othersAt[q]
                    its.own = read(b.frame.field, bx, by, its)
                    drawn = min(drawn, its.own)
                }
                if (body.red) stir[o] = stirred(others, m, body, me, bodies.size, x, y, k).toFloat()
                if (c == 1 && arm >= own + NeckPlace.ARM_BLEND) continue
                val zone = clear(x)
                val joined = joinedAt(c, x, y, k, drawn, zone, bodies.size, j)
                // No fill of a neighbour's goes into a clean zone: the words under it would be covered.
                val reached = out - cap * zone
                val end = max(reached, meet(body, c, x, y, cap, own, zone, o, me * bodies.size))
                side[o] = (end - joined).toFloat()
                if (joined != own || end > own) {
                    deep[o] = joined.toFloat()
                    values[o] = max(joined, end).toFloat()
                    shape[o] = max(joined, reached - SHADE).toFloat()
                    any = true
                }
            }
        }
        return any
    }

    /**
     * Where [body] and the [count] − 1 others in [near] meet, at node [o], (x, y) of the group. Returns how far the node is past
     * the seam with those drawn before it: there the later one ends, if the other's fill, [cap] dp past it and kept out by
     * [zone], is there to be seen. Into [wide] goes the outline's width, which comes to the thinner of two on the way to the
     * seam.
     */
    private fun meet(
        body: JoinBody,
        count: Int,
        x: Double,
        y: Double,
        cap: Double,
        own: Double,
        zone: Double,
        o: Int,
        pulls: Int,
    ): Double {
        var past = OURS.toDouble()
        var width = body.ink
        // As drawn, drips and edge noise and all: so the seam is no straight line, and boils as they do.
        val self = near[0]
        val mine = min(self.whole, ownArm)
        val wave = SEAM_WAVE * jsSin((x - body.dx + y - body.dy) * SEAM_TURNS)
        for (q in 1 until count) {
            val its = near[q]
            val b = its.body
            val theirs = armOf[its.at]
            val to = (mine - min(its.whole, theirs)) / 2
            if (its.at == body.outOf) {
                // The other's edge, and past it the seam: beside each other the two are one line. The wave is not there yet at the
                // edge, where it would cut a crumb off.
                val waved = to + wave * clamp01(its.own / SEAM_WAVE)
                past = max(past, max(min(waved, cap * zone - its.own), -its.own) - COVER)
            } else if (body.over?.get(its.at) == true && b.outOf != self.at) {
                val covered = cap * zone - min(its.own, theirs + cap - FILL_OVER) - COVER
                // What is its own it keeps: a button laid over a card is whole.
                past = max(past, min(min(to + wave, covered), own))
            }
            if (b.ink < body.ink) {
                val near = 1 - smoothstep(0.0, INK_THINS, -to)
                width = min(width, body.ink + (b.ink - body.ink) * near * pullOf[pulls + its.at])
            }
        }
        wide[o] = width.toFloat()
        return past
    }

    /**
     * Above 0 where one of the first [count] of [others] may move [body]'s edge at (x, y): by where its slot and the strand are and not by its
     * boil, so what is below 0 stays so while they stand.
     */
    private fun stirred(
        others: Array<JoinBody?>,
        count: Int,
        body: JoinBody,
        me: Int,
        of: Int,
        x: Double,
        y: Double,
        k: Double,
    ): Double {
        var most = NeckPlace.ARM_BLEND - arm
        for (q in 0 until count) {
            val b = checkNotNull(others[q])
            val pull = pullOf[me * of + othersAt[q]]
            val el = b.g.slot
            val ax = max(max(b.dx + el.ox - x, x - b.dx - el.ox - el.w), 0.0)
            val ay = max(max(b.dy + el.oy - y, y - b.dy - el.oy - el.h - el.over), 0.0)
            most = max(most, pull * (k + DRIP_BLEND) - jsHypot(ax, ay))
        }
        return most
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
        of: Int,
        row: Int,
    ): Double {
        // The nearest body, each taken without its edge noise.
        var first = near[0]
        var alone = first.whole
        for (q in 1 until count) {
            val b = near[q]
            if (b.bare - b.noise < first.bare - first.noise) first = b
            alone = min(alone, b.whole)
        }
        val unmoved = first.bare
        // The lowest of the pairs' smooth minima, each over as much of the radius as that pair's neck has come to.
        var neck = unmoved
        var weight = 0.0
        for (q in 0 until count) {
            val one = near[q]
            val a = one.bare - one.noise
            for (o in q + 1 until count) {
                val two = near[o]
                val pull = pullOf[one.at * of + two.at]
                if (pull <= 0) continue
                val b = two.bare - two.noise
                val over = k * pull
                val w = max(over - abs(a - b), 0.0) / over
                if (w == 0.0) continue
                neck = min(neck, smoothMin(a, b, over) + if (b < a) two.noise else one.noise)
                weight = max(weight, w * pull)
            }
        }
        var joined = neck
        for (q in 0 until count) {
            val b = near[q]
            // A web between two drips is about to shut by itself, and any pull would shut it: the pull lets it be.
            val body = unmoved - (unmoved - neck) * b.give
            joined =
                min(
                    joined,
                    when {
                        // Nothing moved the body here: its drips lie as they were.
                        body == b.bare -> b.whole

                        // No drip here, or none near enough to blend with the neck.
                        b.whole >= b.bare - 1e-4 || b.whole > body + DRIP_BLEND -> body

                        else -> dripsAt(body, b, row, x, y)
                    },
                )
        }
        // A strand runs over it all, whoever has its half: the nearest one, so that three need no order either.
        if (arm < joined + NeckPlace.ARM_BLEND) {
            joined = smoothMin(joined, arm, NeckPlace.ARM_BLEND)
        }
        // The mosaic is laid over the join and melts where the neck is: a block is one level, so a pull that grows across
        // it would fill its far side first and leave a strip.
        val blocks = drawn - alone
        val pulled = min(joined, alone)
        if (pulled == alone && (blocks == 0.0 || weight == 0.0)) return drawn
        val melted = (1 - weight) * (1 - weight)
        return drawn + (pulled + blocks * melted * melted - drawn) * zone
    }

    /** Takes [a], a half of [b]'s strand, into [arms] where it stands in the group; the one it is there. */
    private fun put(
        a: NeckArm,
        b: JoinBody,
        whose: Int,
    ): Arm {
        if (armCount == arms.size) arms += Arm()
        val o = arms[armCount++]
        val x = b.dx + b.g.slot.ox
        val y = b.dy + b.g.slot.oy
        o.x0 = x + a.x0
        o.y0 = y + a.y0
        o.x1 = x + a.x1
        o.y1 = y + a.y1
        o.root = a.root
        o.tip = a.tip
        o.felt = max(a.root, a.tip) + NeckPlace.ARM_BLEND + FILL_OVER
        o.whose = whose
        // Further than this it is not felt: past the deepest a line is drawn and the blend.
        val r = o.felt + ARM_FELT
        o.left = min(o.x0, o.x1) - r
        o.right = max(o.x0, o.x1) + r
        o.top = min(o.y0, o.y1) - r
        o.bottom = max(o.y0, o.y1) + r
        return o
    }

    /** The distance to the nearest strand's half at (x, y) into [arm], to body [me]'s own into [ownArm], to each of [of] bodies' into [armOf]. */
    private fun armsAt(
        x: Double,
        y: Double,
        me: Int,
        of: Int,
    ) {
        if (rowArms.isEmpty()) return
        arm = NO_ARM
        armOf.fill(NO_ARM, 0, of)
        for (r in rowArms.indices) {
            val o = rowArms[r]
            if (x < o.left || x > o.right) continue
            val d = unequalCapsule(x, y, o.x0, o.y0, o.x1, o.y1, o.root, o.tip)
            arm = min(arm, d)
            armOf[o.whose] = min(armOf[o.whose], d)
        }
        ownArm = armOf[me]
    }

    /** The drips and drops of [its] body run over a body of distance [body] at (x, y) of the group, as `distanceField` runs them. */
    private fun dripsAt(
        body: Double,
        its: Near,
        row: Int,
        x: Double,
        y: Double,
    ): Double {
        val px = x - its.body.dx
        val py = y - its.body.dy
        val all = drips[its.at]
        if (all.row != row) all.near(row, py)
        var d = body
        val at = all.rowOf
        for (r in at.indices) {
            val p = at[r]
            if (px < p.left || px > p.right) continue
            d = smoothMin(d, unequalCapsule(px, py, p.x0, p.y0, p.x1, p.y1, p.ra, p.rb) + its.noise, p.blend)
        }
        return d
    }

    /** How much of the join is left at (x, y): 1 clear of every body's clean zone, nothing at a zone's edge and in it (D5). */
    private fun clear(x: Double): Double {
        var left = 1.0
        for (r in rowZones.indices) {
            val z = rowZones[r]
            val ax = max(max(z.x - x, x - z.x - z.w), 0.0)
            if (ax >= ZONE_FADE) continue
            left = min(left, smoothstep(0.0, ZONE_FADE, jsHypot(ax, z.away)))
        }
        return left
    }

    /** What of [bodies] every row asks for: the drips, the clean zones, the pulls. */
    private fun gather(bodies: List<JoinBody>) {
        zoneCount = 0
        for (q in bodies.indices) {
            val b = bodies[q]
            val el = b.g.slot
            val z = el.cleanZone
            if (z[2] > 0) {
                if (zoneCount == zones.size) zones += Zone()
                val o = zones[zoneCount++]
                o.x = b.dx + el.ox + z[0]
                o.y = b.dy + el.oy + z[1]
                o.w = z[2]
                o.h = z[3]
            }
            for (o in bodies.indices) pullOf[q * bodies.size + o] = b.pulls?.get(o) ?: 1.0
            drips[q].of(b.frame.primitives)
        }
    }

    /** Of the first [count] of [others], the strands and the clean zones, those the row at [y] of the group is near. */
    private fun row(
        count: Int,
        y: Double,
        reach: Double,
        of: Int,
    ) {
        rowOtherCount = 0
        for (q in 0 until count) {
            val b = checkNotNull(others[q])
            val el = b.g.slot
            val by = y - b.dy
            if (by < el.oy - reach || by > el.oy + el.h + el.over + reach) continue
            rowOthers[rowOtherCount++] = q
        }
        rowArms.clear()
        for (q in 0 until armCount) if (y >= arms[q].top && y <= arms[q].bottom) rowArms += arms[q]
        if (rowArms.isEmpty()) {
            arm = NO_ARM
            ownArm = NO_ARM
            armOf.fill(NO_ARM, 0, of)
        }
        rowZones.clear()
        // By number: an iterator a row is what a moving pair would then allocate.
        for (q in 0 until zoneCount) {
            val z = zones[q]
            z.away = max(max(z.y - y, y - z.y - z.h), 0.0)
            if (z.away < ZONE_FADE) rowZones += z
        }
    }

    /**
     * Its four layers into [its], between the nodes of [f] around (x, y); past the grid, its
     * edge's and the way there. Returns the distance as the body is drawn, under its mosaic.
     */
    private fun read(
        f: DistanceField,
        x: Double,
        y: Double,
        its: Near,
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
        its.bare = between(layers.body, f.nx, o, cx - i, cy - j) + past
        its.whole = between(layers.whole, f.nx, o, cx - i, cy - j) + past
        its.noise = between(layers.noise, f.nx, o, cx - i, cy - j)
        its.give = between(layers.give, f.nx, o, cx - i, cy - j)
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
        out.still.clear()
        out.shape.clear()
        for (l in 0 until march.count) {
            val n = thin(l, OUTLINE_STEP)
            if (n < 3) continue
            closed(out.fill, n)
            for (i in 0 until n) at(f, i).let { o -> kw[i] = (between(wide, f.nx, o, gu, gv) * 4).roundToInt() }
            even(n)
            inked(out.outline, n, ends(f, n, side))
            if (body.red) {
                kw.fill(0, 0, n)
                inked(out.still, n, ends(f, n, stir))
            }
        }
        if (body.casts) {
            march.lines(f, shape, 0.0)
            for (l in 0 until march.count) {
                val n = thin(l, OUTLINE_STEP)
                if (n >= 3) closed(out.shape, n)
            }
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
            kw = IntArray(march.xs.size)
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
        width: Int = 0,
    ) {
        out.begin(true, width)
        out.put((kx[n - 1] + kx[0]) / 2, (ky[n - 1] + ky[0]) / 2)
        for (i in 0 until n) {
            val q = if (i + 1 == n) 0 else i + 1
            out.put(kx[i], ky[i])
            out.put((kx[i] + kx[q]) / 2, (ky[i] + ky[q]) / 2)
        }
    }

    /** The cell of [f] that point [i] of [kx] and [ky] is in, and where in it into [gu] and [gv]. */
    private fun at(
        f: DistanceField,
        i: Int,
    ): Int {
        val gx = clamp((kx[i] - f.x0) / f.step + f.pad, 0.0, f.nx - 1.0)
        val gy = clamp((ky[i] - f.y0) / f.step + f.pad, 0.0, f.ny - 1.0)
        val a = min(gx.toInt(), f.nx - 2)
        val b = min(gy.toInt(), f.ny - 2)
        gu = gx - a
        gv = gy - b
        return b * f.nx + a
    }

    /**
     * How far past the end of a line each of the [n] points in [kx] and [ky] is by [past], into [ks]: above 0 it is not drawn.
     * Returns such a point to walk the loop from, or [NO_END].
     */
    private fun ends(
        f: DistanceField,
        n: Int,
        past: FloatArray,
    ): Int {
        var from = NO_END
        for (i in 0 until n) {
            val o = at(f, i)
            ks[i] = between(past, f.nx, o, gu, gv)
            if (ks[i] > 0) from = i
        }
        return from
    }

    /**
     * The loop in [kx] and [ky] where [ks] lets it be drawn: whole, or its runs. Where its width in [kw] changes a new line
     * goes on from where the last one ended.
     */
    private fun inked(
        out: JoinLines,
        n: Int,
        from: Int,
    ) {
        if (from == NO_END) {
            var one = true
            for (i in 1 until n) if (kw[i] != kw[0]) one = false
            if (one) return closed(out, n, kw[0])
            out.begin(false, kw[0])
            out.put((kx[n - 1] + kx[0]) / 2, (ky[n - 1] + ky[0]) / 2)
            for (i in 0 until n) {
                val q = if (i + 1 == n) 0 else i + 1
                widen(out, i, (kx[(i + n - 1) % n] + kx[i]) / 2, (ky[(i + n - 1) % n] + ky[i]) / 2)
                out.put(kx[i], ky[i])
                out.put((kx[i] + kx[q]) / 2, (ky[i] + ky[q]) / 2)
            }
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
            if (si <= 0) {
                val b = (i + n - 1) % n
                if (ks[b] <= 0) widen(out, i, (kx[b] + kx[i]) / 2, (ky[b] + ky[i]) / 2)
            }
            if (si <= 0 && sq <= 0) {
                out.put(kx[i], ky[i])
                out.put(mx, my)
                continue
            }
            val t = si / (si - sq)
            val ex = kx[i] + (kx[q] - kx[i]) * t
            val ey = ky[i] + (ky[q] - ky[i]) * t
            if (si > 0) {
                out.begin(false, kw[q])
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

    /** Lets no width in [kw] be more than a step over the one before or after it: a drip's end is near a line all at once. */
    private fun even(n: Int) {
        for (i in 1 until 2 * n) kw[i % n] = min(kw[i % n], kw[(i - 1) % n] + 1)
        for (i in 2 * n - 1 downTo 1) kw[(i - 1) % n] = min(kw[(i - 1) % n], kw[i % n] + 1)
    }

    /** From (x, y), where [out]'s line has come to, on at point [i]'s width. */
    private fun widen(
        out: JoinLines,
        i: Int,
        x: Double,
        y: Double,
    ) {
        if (out.width(out.count - 1) == kw[i]) return
        out.begin(false, kw[i])
        out.put(x, y)
    }

    companion object {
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

        /**
         * The way to the seam over which a thicker outline comes to the thinner one's width, dp. At the edge the neighbour is
         * twice as far as the seam, and no drip of its is felt past 6 dp or so: further, the width would leap beside one.
         */
        const val INK_THINS = 3.0

        /** How far under the later fill the earlier one is to be before the later one ends, dp: the two grids' difference. */
        const val COVER = .5

        /** How much further than its fill a body's shadow is kept off a neighbour, dp: its shift of 4 both ways. */
        const val SHADE = 6.0

        /**
         * The seam's wave: the height of a pour's front (`pourFront`), in turns twice as short, for it is as long as a neck is
         * thick.
         */
        const val SEAM_WAVE = 1.6
        const val SEAM_TURNS = .42

        const val NO_END = -1

        /** A strand's distance where there is none. */
        const val NO_ARM = 1e6

        /** A fill's end may lie this far from a strand, dp, past the blend: what its cap and two nodes come to. */
        const val ARM_FELT = 4.0

        const val OURS = -99f
        const val THEIRS = 99f
    }
}

// What a node is asked about, as objects and not as numbers in arrays: compiled to wasm, an array checks every index by a call, and
// a third of the time of a join went there (B-234).

/** One body at a node: its layers there ([FieldLayers]), the distance it is drawn at, and which of the list it is. */
private class Near {
    lateinit var body: JoinBody
    var at = 0
    var bare = 0.0
    var whole = 0.0
    var noise = 0.0
    var give = 0.0
    var own = 0.0
}

/** Half of a strand where it stands in the group, how far it is felt, whose it is, and the box it is felt in. */
private class Arm {
    var x0 = 0.0
    var y0 = 0.0
    var x1 = 0.0
    var y1 = 0.0
    var root = 0.0
    var tip = 0.0
    var felt = 0.0
    var whose = 0
    var left = 0.0
    var right = 0.0
    var top = 0.0
    var bottom = 0.0
}

/** A clean zone in the group, and how far above or below it the row is. */
private class Zone {
    var x = 0.0
    var y = 0.0
    var w = 0.0
    var h = 0.0
    var away = 0.0
}

/** A drip or a drop as the generator gives it, and the box it changes anything in. */
private class Drop(
    p: DoubleArray,
    reach: Double,
) {
    val x0 = p[0]
    val y0 = p[1]
    val x1 = p[2]
    val y1 = p[3]
    val ra = p[4]
    val rb = p[5]
    val blend = p[6]
    val left = p[0] - reach
    val right = p[0] + reach
    val top = min(p[1], p[3]) - reach
    val bottom = max(p[1], p[3]) + reach
}

/** The drips of one body, kept while they are the same frame's, and those the row at hand is near. */
private class Drips {
    private var from: List<Primitive>? = null
    private var all = emptyList<Drop>()
    val rowOf = ArrayList<Drop>()
    var row = -1

    fun of(prims: List<Primitive>) {
        row = -1
        if (from === prims) return
        from = prims
        // Further than this a shape changes nothing at the level the lines run.
        all = prims.map { Drop(it, max(it[4], it[5]) + it[6] + FieldJoin.FILL_OVER + FieldJoin.DRIP_BLEND) }
    }

    fun near(
        row: Int,
        y: Double,
    ) {
        this.row = row
        rowOf.clear()
        for (q in all.indices) if (y >= all[q].top && y <= all[q].bottom) rowOf += all[q]
    }
}
