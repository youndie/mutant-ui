package io.github.youndie.mutant.gen

/**
 * A closed, smoothed outline as `pathBuf` and `pathOf` emit it: per loop a move to the midpoint of its
 * last and first points, then one quadratic per point through the midpoints, then close. Coordinates are
 * kept in whole tenths of a dp, exactly as the JS rounds them into its SVG string, so the port draws the
 * same numbers and [toSvg] reproduces the string.
 *
 * Each loop is `[mx, my, c1x, c1y, e1x, e1y, c2x, …]` in tenths.
 */
internal class GenPath(
    val loops: List<IntArray>,
) {
    val isEmpty: Boolean get() = loops.isEmpty()

    /** The SVG path data `mutant-generator.js` would return for the same input. */
    fun toSvg(): String =
        buildString {
            for (loop in loops) {
                append('M').append(tenths(loop[0])).append(',').append(tenths(loop[1]))
                var i = 2
                while (i < loop.size) {
                    append('Q').append(tenths(loop[i])).append(',').append(tenths(loop[i + 1]))
                    append(' ').append(tenths(loop[i + 2])).append(',').append(tenths(loop[i + 3]))
                    i += 4
                }
                append('Z')
            }
        }

    operator fun plus(other: GenPath): GenPath = GenPath(loops + other.loops)

    companion object {
        val Empty: GenPath = GenPath(emptyList())

        /** `Math.round(v * 10)` — the tenths the JS writes. */
        fun toTenths(v: Double): Int = jsRound(v * 10).toInt()

        /** A number of tenths as JS prints `Math.round(v * 10) / 10`: `14`, `14.3`, `-0.5`, never `-0`. */
        fun tenths(t: Int): String {
            if (t == 0) return "0"
            val neg = t < 0
            val a = if (neg) -t else t
            val whole = a / 10
            val frac = a % 10
            return (if (neg) "-" else "") + whole + (if (frac != 0) ".$frac" else "")
        }
    }
}

/** Accumulates loops of points into a [GenPath], the way `pathOf` smooths them. */
internal class GenPathBuilder {
    private val loops = ArrayList<IntArray>()

    /**
     * Adds one smoothed loop through the points ([x], [y]) from [from] until [to]: points closer than [minStep] in
     * Manhattan distance to the last kept one are dropped; fewer than three kept points add nothing. The points are gone through
     * twice, to count those kept and to write them, so that nothing is made but the loop itself (B-287).
     */
    inline fun addLoop(
        from: Int,
        to: Int,
        minStep: Double,
        x: (Int) -> Double,
        y: (Int) -> Double,
    ) {
        var n = 0
        var lastX = 0.0
        var lastY = 0.0
        for (i in from until to) {
            val px = x(i)
            val py = y(i)
            if (n == 0 || kotlin.math.abs(px - lastX) + kotlin.math.abs(py - lastY) > minStep) {
                lastX = px
                lastY = py
                n++
            }
        }
        if (n < 3) return
        val firstX = x(from)
        val firstY = y(from)
        val out = IntArray(2 + 4 * n)
        out[0] = GenPath.toTenths((lastX + firstX) / 2)
        out[1] = GenPath.toTenths((lastY + firstY) / 2)
        var at = 2
        lastX = firstX
        lastY = firstY
        for (i in from + 1..to) {
            // After the last point kept comes the first again.
            val px = if (i < to) x(i) else firstX
            val py = if (i < to) y(i) else firstY
            if (i < to && !(kotlin.math.abs(px - lastX) + kotlin.math.abs(py - lastY) > minStep)) continue
            out[at] = GenPath.toTenths(lastX)
            out[at + 1] = GenPath.toTenths(lastY)
            out[at + 2] = GenPath.toTenths((lastX + px) / 2)
            out[at + 3] = GenPath.toTenths((lastY + py) / 2)
            at += 4
            lastX = px
            lastY = py
        }
        add(out)
    }

    fun add(loop: IntArray) {
        loops += loop
    }

    /** A dot: nothing to fill, and its stroke with round joins is a disc as wide as the line (B-267). */
    fun addDot(
        x: Double,
        y: Double,
    ) {
        val px = GenPath.toTenths(x)
        val py = GenPath.toTenths(y)
        // A tenth long, as what has no length has no stroke.
        loops += intArrayOf(px, py, px, py, px + 1, py)
    }

    fun build(): GenPath = GenPath(loops.toList())
}
