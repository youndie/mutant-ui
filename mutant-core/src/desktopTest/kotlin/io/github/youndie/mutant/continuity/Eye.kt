package io.github.youndie.mutant.continuity

import kotlin.math.abs

/** What changed too much between two frames: the side of the largest square of pixels all changed, and its corner. */
internal class Leap(
    val side: Int,
    val x: Int,
    val y: Int,
) {
    override fun toString() = "$side px at $x, $y"
}

/**
 * Reads the frames of a movement [WIDE] pixels wide for what no movement on a curve does. An edge that moves by d changes
 * a strip d wide, so the largest square of changed pixels is as wide as the furthest edge moved in the frame; a body that
 * comes, goes or changes its fill at once changes a square of its own height.
 */
internal class Eye(
    private val tall: Int,
) {
    private var above = IntArray(WIDE + 1)
    private var row = IntArray(WIDE + 1)
    private val near = IntArray(WIDE * tall)

    // The box of what changed between the two frames [look] was given: nothing outside it is read.
    private var x0 = 0
    private var x1 = -1
    private var y0 = 0
    private var y1 = -1

    /** Reads where [a] and [b] differ at all: the frames every other question is then asked of. */
    fun look(
        a: IntArray,
        b: IntArray,
    ) {
        x0 = WIDE
        x1 = -1
        y0 = tall
        y1 = -1
        for (y in 0 until tall) {
            val from = y * WIDE
            val first = java.util.Arrays.mismatch(a, from, from + WIDE, b, from, from + WIDE)
            if (first < 0) continue
            var last = WIDE - 1
            while (a[from + last] == b[from + last]) last--
            x0 = minOf(x0, first)
            x1 = maxOf(x1, last)
            y0 = minOf(y0, y)
            y1 = y
        }
    }

    /** The largest square of pixels [changed]. */
    private inline fun largest(changed: (Int) -> Boolean): Leap {
        var side = 0
        var at = 0
        above.fill(0)
        for (y in y0..y1) {
            row[x0] = 0
            for (x in x0..x1) {
                val i = y * WIDE + x
                row[x + 1] = if (changed(i)) 1 + minOf(above[x], above[x + 1], row[x]) else 0
                if (row[x + 1] > side) {
                    side = row[x + 1]
                    at = i
                }
            }
            val t = above
            above = row
            row = t
        }
        return Leap(side, at % WIDE, at / WIDE)
    }

    /**
     * The furthest an edge moved from [a] to [b]. With [heat], a flat fill turned another flat colour within [HEAT_STEP]
     * is passed over: a hot body's flicker, and its running mosaic's blocks, step on the hot tick. How far its colour
     * itself may go in a frame is `HotColourTest`'s (B-241).
     */
    fun leap(
        a: IntArray,
        b: IntArray,
        heat: Boolean,
    ): Leap {
        val turned = ArrayList<Pair<Int, Int>>()
        while (true) {
            val l =
                largest { i ->
                    a[i] != b[i] && off(a[i], b[i]) > SEEN &&
                        turned.none { off(a[i], it.first) <= SEEN && off(b[i], it.second) <= SEEN }
                }
            if (!heat || l.side < 3 || turned.size == HEAT_FILLS) return l
            val fill = fillOf(a, b, l)
            if (off(fill.first, fill.second) > HEAT_STEP || fill in turned) return l
            turned += fill
        }
    }

    /** The colour most of [l]'s pixels had in [a] and have in [b]: its body's fill, whatever is drawn over it. */
    private fun fillOf(
        a: IntArray,
        b: IntArray,
        l: Leap,
    ): Pair<Int, Int> {
        val count = HashMap<Pair<Int, Int>, Int>()
        for (y in l.y - l.side + 1..l.y) {
            for (x in l.x - l.side + 1..l.x) count.merge(a[y * WIDE + x] to b[y * WIDE + x], 1, Int::plus)
        }
        return count.maxBy { it.value }.key
    }

    /** What [b] alone shows, [a] before it and [c] after it being alike. */
    fun flick(
        a: IntArray,
        b: IntArray,
        c: IntArray,
    ): Leap =
        largest { i -> b[i] != a[i] && off(a[i], c[i]) <= SEEN && off(a[i], b[i]) > SEEN && off(b[i], c[i]) > SEEN }

    /**
     * How far from any ink of [a], or from the frame of the scene, the furthest ink of [b] lies: ink come from nowhere.
     * Its place, and the distance as the side; words, icons and lines too, which are too thin for [leap]. Further than
     * [reach] is only known to be further.
     */
    fun nowhere(
        a: IntArray,
        b: IntArray,
        reach: Int,
    ): Leap {
        val far = WIDE + tall
        val left = maxOf(0, x0 - reach - 1)
        val right = minOf(WIDE - 1, x1 + reach + 1)
        val top = maxOf(0, y0 - reach - 1)
        val foot = minOf(tall - 1, y1 + reach + 1)
        for (y in top..foot) {
            for (x in left..right) {
                val i = y * WIDE + x
                val edge = x < EDGE || y < EDGE || x >= WIDE - EDGE || y >= tall - EDGE
                near[i] = if (edge || ink(a[i])) 0 else far
            }
        }
        for (y in top + 1 until foot) {
            for (x in left + 1 until right) {
                val i = y * WIDE + x
                val n = minOf(near[i - WIDE - 1], near[i - WIDE], near[i - WIDE + 1], near[i - 1]) + 1
                if (n < near[i]) near[i] = n
            }
        }
        var best = Leap(0, 0, 0)
        for (y in foot - 1 downTo top + 1) {
            for (x in right - 1 downTo left + 1) {
                val i = y * WIDE + x
                val n = minOf(near[i + WIDE - 1], near[i + WIDE], near[i + WIDE + 1], near[i + 1]) + 1
                if (n < near[i]) near[i] = n
                if (near[i] > best.side && ink(b[i]) && off(a[i], b[i]) > SEEN) best = Leap(near[i], x, y)
            }
        }
        return best
    }

    private fun ink(px: Int): Boolean = maxOf(px and 255, (px shr 8) and 255, (px shr 16) and 255) > GROUND

    private fun off(
        a: Int,
        b: Int,
    ): Int =
        maxOf(
            abs((a and 255) - (b and 255)),
            abs(((a shr 8) and 255) - ((b shr 8) and 255)),
            abs(((a shr 16) and 255) - ((b shr 16) and 255)),
        )

    companion object {
        /** The least a channel changes by to be seen: under the difference between a card's fill and the page (20). */
        const val SEEN = 14

        /** The brightest channel of the page, its scrim and an outline is under this; every fill's is over it. */
        const val GROUND = 54

        /** The most a hot fill's channel changes in a tick: as it was before B-241, when the whole colour stepped on it. */
        const val HEAT_STEP = 125

        /** At most this many fills turn in one frame. */
        const val HEAT_FILLS = 12
    }
}
