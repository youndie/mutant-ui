package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Two bodies or more at their places, and what [FieldJoin] draws of them: the scene [FieldJoinTest] moves about. */
internal class JoinScene(
    val bodies: List<JoinBody>,
    val k: Double,
) {
    private val join = FieldJoin()
    val parts = bodies.map { JoinedBody() }
    val joined = BooleanArray(bodies.size)

    fun draw(order: List<Int> = bodies.indices.toList()): JoinScene {
        val list = order.map { bodies[it] }
        for ((at, q) in order.withIndex()) joined[q] = join.join(list, at, k, parts[q])
        return this
    }

    /** Gives the first two bodies the neck of [life] that where they stand makes, and returns the gap between them. */
    fun neck(life: Double): Double {
        val (a, b) = bodies
        val p =
            a.g.slot.let { v ->
                b.g.slot.let { w -> NeckPlace.of(v.w, v.h, v.r, w.w, w.h, w.r, b.dx - a.dx, b.dy - a.dy) }
            }
        val arms = p.arms(life, k)
        a.arms = listOfNotNull(arms?.first)
        b.arms = listOfNotNull(arms?.second)
        a.pulls = List(bodies.size) { life }
        b.pulls = a.pulls
        return p.gap
    }

    /** The bodies where they stand with nothing joined. */
    fun alone(): Outline {
        joined.fill(false)
        return outline()
    }

    /** The outline of all, in the group's dp: the parts of the joined bodies, the frames' own contours of the rest. */
    fun outline(): Outline {
        val lines = ArrayList<DoubleArray>()
        val open = ArrayList<DoubleArray>()
        for ((q, b) in bodies.withIndex()) {
            val part = if (joined[q]) parts[q].outline else null
            for (l in 0 until (part?.count ?: b.frame.contour.loops.size)) {
                val at = part?.starts?.get(l) ?: 0
                val end =
                    part?.starts?.get(l + 1) ?: b.frame.contour.loops[l]
                        .size
                val data = part?.data ?: b.frame.contour.loops[l]
                lines += DoubleArray(end - at) { data[at + it] / 10.0 + if (it % 2 == 0) b.dx else b.dy }
                if (part != null && !part.isClosed(l)) {
                    val p = lines.last()
                    open += doubleArrayOf(p[0], p[1], q.toDouble())
                    open += doubleArrayOf(p[p.size - 2], p[p.size - 1], q.toDouble())
                }
            }
        }
        val fills =
            bodies.mapIndexed { q, b ->
                val part = if (joined[q]) parts[q].fill else null
                List(part?.count ?: b.frame.contour.loops.size) { l ->
                    val at = part?.starts?.get(l) ?: 0
                    val end =
                        part?.starts?.get(l + 1) ?: b.frame.contour.loops[l]
                            .size
                    val data = part?.data ?: b.frame.contour.loops[l]
                    DoubleArray(end - at) { data[at + it] / 10.0 + if (it % 2 == 0) b.dx else b.dy }
                }
            }
        return Outline(lines, open, fills)
    }

    companion object {
        val gen = MutantGenerator("tape")

        fun slot(
            w: Double,
            h: Double,
            r: Double,
            over: Double,
            zone: DoubleArray = doubleArrayOf(0.0, 0.0, 0.0, 0.0),
        ) = Slot(
            ox = 0.0,
            oy = 0.0,
            w = w,
            h = h,
            r = r,
            over = over,
            dripShare = .5,
            wobble = 1.0,
            round = false,
            calm = 1.0,
            dead = false,
            marks = false,
            edge = true,
            textZone = doubleArrayOf(-99.0, -99.0, 0.0, 0.0),
            cleanZone = zone,
        )

        /** A button, an icon button, a card and a chip. */
        val slots =
            listOf(
                slot(120.0, 48.0, 14.0, 14.0),
                slot(56.0, 48.0, 20.0, 14.0),
                slot(160.0, 72.0, 16.0, 14.0),
                slot(80.0, 32.0, 12.0, 10.0),
            )

        fun body(
            slot: Slot,
            key: String,
            k: Double,
            t: Double = 5000.0,
        ): JoinBody {
            val g = gen.instance(slot, key)
            return JoinBody(g, gen.frame(g, FieldCache().also { it.joinRadius = k }, t))
        }

        /** The sides and corners a body comes from. */
        val sides = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1, 1 to 1, -1 to 1, 1 to -1, -1 to -1)

        /** [b] on [side] of [a], their slots [gap] dp apart: along the side, or both ways at a corner. */
        fun place(
            a: JoinBody,
            b: JoinBody,
            side: Pair<Int, Int>,
            gap: Double,
        ) {
            val g = if (side.first != 0 && side.second != 0) gap * .70711 else gap
            b.dx =
                when (side.first) {
                    1 -> a.g.slot.w + g
                    -1 -> -b.g.slot.w - g
                    else -> 17.37
                }
            b.dy =
                when (side.second) {
                    1 -> a.g.slot.h + g
                    -1 -> -b.g.slot.h - g
                    else -> 5.61
                }
        }
    }
}

/** Lines in the group's dp, and the ends of those that are open with the body each is of. */
internal class Outline(
    val lines: List<DoubleArray>,
    val open: List<DoubleArray>,
    /** Every body's fill, filled even-odd each. */
    val fills: List<List<DoubleArray>>,
) {
    /**
     * How far the shape moved to become [other], dp: the side of the largest square that changed sides, whole. A line that
     * moves by d sweeps a band d wide, and a hole that closes changes no more than its own width, wherever the next line is.
     * Read only around the points further than [over] from the other's lines, so 0 says it is below that everywhere.
     */
    fun movedTo(
        other: Outline,
        over: Double,
    ): Double {
        val away = awayFrom(other, over) + other.awayFrom(this, over)
        if (away.isEmpty()) return 0.0
        val x0 = away.minOf { it.first } - MARGIN
        val y0 = away.minOf { it.second } - MARGIN
        val nx = ((away.maxOf { it.first } + MARGIN - x0) / CELL).toInt() + 1
        val ny = ((away.maxOf { it.second } + MARGIN - y0) / CELL).toInt() + 1
        val a = mask(x0, y0, nx, ny)
        val b = other.mask(x0, y0, nx, ny)
        val square = IntArray(nx * ny)
        var most = 0
        for (o in a.indices) {
            if (a[o] == b[o]) continue
            square[o] =
                if (o < nx || o % nx == 0) 1 else 1 + min(square[o - 1], min(square[o - nx], square[o - nx - 1]))
            most = max(most, square[o])
        }
        return most * CELL
    }

    /** How many pieces the ground is in between (x0, y0) and (x1, y1): a web that shuts, or a neck, changes it. */
    fun groundPieces(
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double,
    ): Int {
        val n = ((x1 - x0) / CELL).toInt()
        val m = mask(x0, y0, n, ((y1 - y0) / CELL).toInt())
        val seen = BooleanArray(m.size)
        val stack = ArrayList<Int>()
        var ground = 0
        for (o in m.indices) {
            if (seen[o] || m[o]) continue
            ground++
            stack += o
            seen[o] = true
            while (stack.isNotEmpty()) {
                val c = stack.removeAt(stack.size - 1)
                for (d in 0 until 4) {
                    val q =
                        when (d) {
                            0 -> if (c % n > 0) c - 1 else -1
                            1 -> if (c % n < n - 1) c + 1 else -1
                            2 -> c - n
                            else -> c + n
                        }
                    if (q < 0 || q >= m.size || seen[q] || m[q] != m[c]) continue
                    seen[q] = true
                    stack += q
                }
            }
        }
        return ground
    }

    /** The narrowest the shape is, dp, across the columns between [xa] and [xb]. */
    fun narrowest(
        xa: Double,
        xb: Double,
        ya: Double,
        yb: Double,
    ): Double {
        val nx = ((xb - xa) / CELL).toInt() + 1
        val ny = ((yb - ya) / CELL).toInt()
        val m = mask(xa, ya, nx, ny)
        return (0 until nx).minOf { i -> (0 until ny).count { j -> m[j * nx + i] } } * CELL
    }

    /** The longest way, dp, from the edge of the whole shape to the nearest outline: over half the ink's width it would show. */
    fun unlined(): Double {
        var most = 0.0
        for ((q, loops) in fills.withIndex()) {
            for (p in loops) {
                for (i in p.indices step 2) {
                    if (fills.withIndex().any { (o, f) -> o != q && inside(f, p[i], p[i + 1]) }) continue
                    var d = 1e9
                    for (l in lines) {
                        var s = 0
                        while (s + 3 < l.size) {
                            if (abs(l[s] - p[i]) < 20) d = min(d, toSegment(l, s, p[i], p[i + 1]))
                            s += 2
                        }
                        if (d <= most) break
                    }
                    most = max(most, d)
                }
            }
        }
        return most
    }

    /** Whether (x, y) is inside [loops], filled even-odd. */
    fun inside(
        loops: List<DoubleArray>,
        x: Double,
        y: Double,
    ): Boolean = row(loops, y).has(x)

    /** What [loops], filled even-odd, have along the line at [y]: one of these answers for every x of a scan (B-258). */
    fun row(
        loops: List<DoubleArray>,
        y: Double,
    ): Row {
        val at = ArrayList<Double>()
        for (p in loops) {
            var q = p.size - 2
            for (i in p.indices step 2) {
                if ((p[i + 1] > y) != (p[q + 1] > y)) at += crossing(p, i, q, y)
                q = i
            }
        }
        return Row(at.toDoubleArray())
    }

    class Row(
        private val crossings: DoubleArray,
    ) {
        fun has(x: Double): Boolean {
            var inside = false
            for (c in crossings) if (x < c) inside = !inside
            return inside
        }
    }

    /** Where the edge of [p] between its points at [i] and [q] is at [y]. */
    private fun crossing(
        p: DoubleArray,
        i: Int,
        q: Int,
        y: Double,
    ) = p[i] + (y - p[i + 1]) * (p[q] - p[i]) / (p[q + 1] - p[i + 1])

    private fun mask(
        x0: Double,
        y0: Double,
        nx: Int,
        ny: Int,
    ): BooleanArray {
        val out = BooleanArray(nx * ny)
        for (loops in fills) {
            // Each edge is asked for the rows it is in alone, not each row for every edge.
            val turns = Array(ny) { ArrayList<Int>(4) }
            for (p in loops) {
                var q = p.size - 2
                for (i in p.indices step 2) {
                    val a = p[i + 1]
                    val b = p[q + 1]
                    val from = max(0, ((min(a, b) - y0) / CELL).toInt() - 1)
                    val to = min(ny - 1, ((max(a, b) - y0) / CELL).toInt() + 1)
                    for (j in from..to) {
                        val y = y0 + j * CELL
                        if ((a > y) == (b > y)) continue
                        // The crossing turns every cell to its right.
                        val at = max(0, ceil((crossing(p, i, q, y) - x0) / CELL).toInt())
                        if (at < nx) turns[j] += at
                    }
                    q = i
                }
            }
            for ((j, row) in turns.withIndex()) {
                row.sort()
                for (n in row.indices step 2) out.fill(true, j * nx + row[n], j * nx + (row.getOrNull(n + 1) ?: nx))
            }
        }
        return out
    }

    /** The points of this that lie further than [reach] from every line of [other], as x, y. */
    fun awayFrom(
        other: Outline,
        reach: Double,
    ): List<Pair<Double, Double>> {
        // No segment that begins further off than this comes within [reach].
        val far = min(12.0, reach + other.longest)
        val out = ArrayList<Pair<Double, Double>>()
        var hintL = 0
        var hintI = 0
        for (p in lines) {
            for (i in p.indices step 2) {
                val x = p[i]
                val y = p[i + 1]
                // The next point is near where the last one was found, so look there first.
                val h = other.lines.getOrNull(hintL)
                var found = false
                var d = -8
                while (!found && h != null && d <= 12) {
                    val s = hintI + 2 * d++
                    if (s >= 0 && s + 3 < h.size && toSegment(h, s, x, y) <= reach) {
                        hintI = s
                        found = true
                    }
                }
                if (!found) {
                    val at = other.nearest(x, y, far, reach)
                    if (at == null) {
                        out += x to y
                    } else {
                        hintL = at.first
                        hintI = at.second
                    }
                }
            }
        }
        return out
    }

    /** A segment of [lines] within [reach] of (x, y) that begins no further than [far] from it. */
    private fun nearest(
        x: Double,
        y: Double,
        far: Double,
        reach: Double,
    ): Pair<Int, Int>? {
        for (cx in cell(x - far)..cell(x + far)) {
            for (cy in cell(y - far)..cell(y + far)) {
                for (at in starts[cx to cy].orEmpty()) {
                    val q = lines[at.first]
                    val s = at.second
                    if (abs(q[s] - x) < 12 && abs(q[s + 1] - y) < 12 && toSegment(q, s, x, y) <= reach) return at
                }
            }
        }
        return null
    }

    /** The segments of [lines], as a line's number and a point's place in it, by the cell they begin in; and the longest, dp. */
    private val starts: Map<Pair<Int, Int>, List<Pair<Int, Int>>> by lazy {
        val out = HashMap<Pair<Int, Int>, ArrayList<Pair<Int, Int>>>()
        for ((l, q) in lines.withIndex()) {
            for (s in 0..q.size - 4 step 2) out.getOrPut(cell(q[s]) to cell(q[s + 1])) { ArrayList() } += l to s
        }
        out
    }

    private val longest: Double by lazy {
        lines.maxOfOrNull { q ->
            (0..q.size - 4 step 2).maxOfOrNull { s -> hypot(q[s + 2] - q[s], q[s + 3] - q[s + 1]) } ?: 0.0
        } ?: 0.0
    }

    private fun cell(v: Double) = floor(v / START).toInt()

    private fun toSegment(
        q: DoubleArray,
        s: Int,
        x: Double,
        y: Double,
    ): Double {
        val vx = q[s + 2] - q[s]
        val vy = q[s + 3] - q[s + 1]
        val t = min(1.0, max(0.0, ((x - q[s]) * vx + (y - q[s + 1]) * vy) / max(vx * vx + vy * vy, 1e-9)))
        return hypot(q[s] + vx * t - x, q[s + 1] + vy * t - y)
    }

    companion object {
        const val CELL = .25
        const val MARGIN = 6.0

        /** The side of a cell the segments are sorted into, dp. */
        const val START = 2.0
    }
}
