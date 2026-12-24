package io.github.youndie.mutant.gen

import io.github.youndie.mutant.components.VENOM_OVER
import java.awt.BasicStroke
import java.awt.Color
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-246: the venom's outline has no moment at which it leaps, whichever way it plays through it. Its shapes and the full
 * pill are drawn at 1 px a dp, and the largest square of pixels that changed is as wide as the furthest edge went.
 */
class VenomLeapTest {
    /**
     * The segmented button's window by two segments and by one, the menu's row by one and by three, the drawer's
     * up by two, and the menu's up by six.
     */
    private val moves =
        listOf(
            doubleArrayOf(120.0, 2.0, 56.0, 38.0, 9.0, -116.0, 0.0),
            doubleArrayOf(62.0, 2.0, 101.0, 40.0, 9.0, -101.0, 0.0),
            doubleArrayOf(4.0, 40.0, 204.0, 36.0, 6.0, 0.0, -36.0),
            doubleArrayOf(4.0, 120.0, 204.0, 36.0, 6.0, 0.0, -108.0),
            doubleArrayOf(4.0, 0.0, 240.0, 48.0, 8.0, 0.0, 104.0),
            doubleArrayOf(4.0, 0.0, 204.0, 36.0, 6.0, 0.0, 216.0),
        )

    private val image = BufferedImage(WIDE, HIGH, BufferedImage.TYPE_BYTE_GRAY)
    private val pixels = (image.raster.dataBuffer as DataBufferByte).data

    private fun GenPath.toAwt(): Path2D {
        val out = Path2D.Double()
        for (part in Regex("([MLZ])([^MLZ]*)").findAll(toSvg())) {
            val n = Regex("-?[0-9.]+").findAll(part.groupValues[2]).map { it.value.toDouble() }.toList()
            for ((i, at) in n.chunked(2).withIndex()) {
                if (i == 0 && part.groupValues[1] == "M") out.moveTo(at[0], at[1]) else out.lineTo(at[0], at[1])
            }
            if (part.groupValues[1] == "Z") out.closePath()
        }
        return out
    }

    private fun drawn(
        m: DoubleArray,
        key: Int,
        p: Double,
        over: Double,
        ink: Boolean = false,
    ): ByteArray {
        val from = VenomFrom(m[5], m[6], (key % 5 - 2) * 20.0, (key % 3 - 1) * 8.0)
        val v = MutantGenerator("5").venomShapes(m[0], m[1], m[2], m[3], m[4], "k$key", from, p, over)
        pixels.fill(0)
        val g = image.createGraphics()
        g.color = Color.WHITE
        g.translate(LEFT, TOP)

        fun put(shape: java.awt.Shape) {
            g.fill(shape)
            if (ink) g.draw(shape)
        }
        g.stroke = BasicStroke(INK, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        for (q in v.fat) {
            put(
                when (q) {
                    is VenomPart.Stroke -> {
                        q.path.toAwt()
                    }

                    is VenomPart.Circle -> {
                        Ellipse2D.Double(q.cx - q.r, q.cy - q.r, 2 * q.r, 2 * q.r)
                    }

                    is VenomPart.Rect -> {
                        RoundRectangle2D
                            .Double(q.x, q.y, q.width, q.height, 2 * q.radius, 2 * q.radius)
                    }
                },
            )
        }
        for (q in v.thin) put(q.toAwt())
        if (v.full) put(RoundRectangle2D.Double(m[0], m[1], m[2], m[3], 2 * m[4], 2 * m[4]))
        g.dispose()
        return pixels.copyOf()
    }

    /** The side of the largest square of pixels that differ: a pixel's row along an edge is its rounding. */
    private fun leap(
        a: ByteArray,
        b: ByteArray,
    ): Int {
        var above = IntArray(WIDE + 1)
        var row = IntArray(WIDE + 1)
        var most = 0
        for (y in 0 until HIGH) {
            val from = y * WIDE
            if (java.util.Arrays.equals(a, from, from + WIDE, b, from, from + WIDE)) {
                above.fill(0)
                continue
            }
            for (x in 0 until WIDE) {
                row[x + 1] = if (a[from + x] != b[from + x]) 1 + minOf(above[x], above[x + 1], row[x]) else 0
                most = maxOf(most, row[x + 1])
            }
            val t = above
            above = row
            row = t
        }
        return most
    }

    /**
     * The moments at which the picture changes by more than [LEAST] pixels at once: each five-hundredth of the run is halved,
     * always on to the half that changes more, until what is left of it is a ten-millionth.
     */
    private fun leaps(
        m: DoubleArray,
        key: Int,
        over: Double,
    ): Map<Double, Int> {
        val out = LinkedHashMap<Double, Int>()
        var last = drawn(m, key, 0.0, over)
        for (i in 1..STEPS) {
            val next = drawn(m, key, i / STEPS.toDouble(), over)
            var a = last
            var b = next
            var p0 = (i - 1) / STEPS.toDouble()
            var p1 = i / STEPS.toDouble()
            while (p1 - p0 > MOMENT && leap(a, b) > LEAST) {
                val p = (p0 + p1) / 2
                val mid = drawn(m, key, p, over)
                if (leap(a, mid) > leap(mid, b)) {
                    b = mid
                    p1 = p
                } else {
                    a = mid
                    p0 = p
                }
            }
            if (leap(a, b) > LEAST) out[p1] = leap(a, b)
            last = next
        }
        return out
    }

    /** How many pixels of it, outline and all, change within a [MOMENT] or two of [p]. */
    private fun changed(
        m: DoubleArray,
        key: Int,
        p: Double,
        over: Double,
    ): Int {
        val a = drawn(m, key, p - 2 * MOMENT, over, ink = true)
        val b = drawn(m, key, p + 2 * MOMENT, over, ink = true)
        return a.indices.count { a[it] != b[it] }
    }

    /**
     * The engine leaps at three moments of each move: it takes hold, lets go, and is full. There the picture here changes by
     * a [SPECK], or as the tail lets go by a [SLIVER] along its edges. What else leaps by more than [JOIN] is a tentacle
     * that folds over itself, on the engine's way as far and at the same moment.
     */
    @Test
    fun `it has no moment at which it leaps where the engine has three`() {
        for ((i, m) in moves.withIndex()) {
            val seen = HashSet<Double>()
            for (key in 0 until 3) {
                val engine = leaps(m, key, 0.0)
                val what = "move $i, seed $key"
                for (at in listOf(.2, LET_GO[i], .8)) {
                    val p = engine.keys.find { abs(it - at) < NEAR } ?: continue
                    seen += at
                    assertTrue(changed(m, key, p, 0.0) > 2 * SLIVER, "$what: the engine's at $at")
                    val here = changed(m, key, p, VENOM_OVER)
                    assertTrue(here <= if (at == LET_GO[i]) SLIVER else SPECK, "$what: $here px at $at")
                }
                for ((at, far) in leaps(m, key, VENOM_OVER)) {
                    val folds = engine.any { (p, there) -> abs(p - at) < NEAR && there >= far }
                    assertTrue(far <= JOIN || folds, "$what: $far px at $at, the engine's $engine")
                }
            }
            // A window next to the old one is full with no flare left on it.
            assertEquals(if (i == 1 || i == 2) setOf(.2, LET_GO[i]) else setOf(.2, LET_GO[i], .8), seen, "move $i")
        }
    }

    private companion object {
        const val WIDE = 270
        const val HIGH = 280
        const val LEFT = 10.0
        const val TOP = 10.0
        const val STEPS = 500

        /** The outline as the menu's rows have it, on both sides of the edge, px. */
        const val INK = 5f

        /** The least that is a leap, px: a square of 2 is an edge's rounding in both ways. */
        const val LEAST = 2

        /** The most it may leap by anywhere else, px: a fold of the flare, which the engine has dropped by then. */
        const val JOIN = 5

        /** The most pixels that may change in a moment, where the engine changes 151 to 3922. */
        const val SPECK = 5
        const val SLIVER = 70

        /** Where each move's old pill is let go, a share of the run (`venomShapes`' `pd`). */
        val LET_GO = listOf(.588, .588, .648, .648, .66, .648)

        /** How far from a moment it is still that moment. */
        const val NEAR = .001

        /** What a moment is narrowed down to, a share of the run. */
        const val MOMENT = 1e-7
    }
}
