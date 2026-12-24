package io.github.youndie.mutant.gen

import io.github.youndie.mutant.components.VENOM_OVER
import java.awt.Color
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-246: the venom's outline has no moment at which it leaps, whichever way it plays through it. Its shapes and the full
 * pill are drawn at 1 px a dp at every five-hundredth of the run, 1.4 ms, and the largest square of pixels that changed
 * from one to the next is as wide as the furthest edge went.
 */
class VenomLeapTest {
    /** The segmented button's window by two segments and by one, the menu's row by one and by three, the drawer's up. */
    private val moves =
        listOf(
            doubleArrayOf(120.0, 2.0, 56.0, 38.0, 9.0, -116.0, 0.0),
            doubleArrayOf(62.0, 2.0, 101.0, 40.0, 9.0, -101.0, 0.0),
            doubleArrayOf(4.0, 40.0, 204.0, 36.0, 6.0, 0.0, -36.0),
            doubleArrayOf(4.0, 120.0, 204.0, 36.0, 6.0, 0.0, -108.0),
            doubleArrayOf(4.0, 0.0, 240.0, 48.0, 8.0, 0.0, 104.0),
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
    ): ByteArray {
        val from = VenomFrom(m[5], m[6], (key % 5 - 2) * 20.0, (key % 3 - 1) * 8.0)
        val v = MutantGenerator("5").venomShapes(m[0], m[1], m[2], m[3], m[4], "k$key", from, p, over)
        pixels.fill(0)
        val g = image.createGraphics()
        g.color = Color.WHITE
        g.translate(LEFT, TOP)
        for (q in v.fat) {
            g.fill(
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
        for (q in v.thin) g.fill(q.toAwt())
        if (v.full) g.fill(RoundRectangle2D.Double(m[0], m[1], m[2], m[3], 2 * m[4], 2 * m[4]))
        g.dispose()
        return pixels.copyOf()
    }

    /** The side of the largest square of pixels that differ. */
    private fun leap(
        a: ByteArray,
        b: ByteArray,
    ): Int {
        var above = IntArray(WIDE + 1)
        var row = IntArray(WIDE + 1)
        var most = 0
        for (y in 0 until HIGH) {
            for (x in 0 until WIDE) {
                val i = y * WIDE + x
                row[x + 1] = if (a[i] != b[i]) 1 + minOf(above[x], above[x + 1], row[x]) else 0
                most = maxOf(most, row[x + 1])
            }
            val t = above
            above = row
            row = t
        }
        return most
    }

    /** Where in the run it leaps by more than [LEAST], with how far. */
    private fun leaps(
        m: DoubleArray,
        key: Int,
        over: Double,
    ): Map<Double, Int> {
        var last = drawn(m, key, FROM / STEPS, over)
        val out = LinkedHashMap<Double, Int>()
        for (i in FROM.toInt() + 1..STEPS.toInt()) {
            val now = drawn(m, key, i / STEPS, over)
            val far = leap(last, now)
            if (far > LEAST) out[i / STEPS] = far
            last = now
        }
        return out
    }

    @Test
    fun `no edge of it leaps at any moment of its run`() {
        for ((i, m) in moves.withIndex()) {
            for (key in 0 until SEEDS) {
                val leaps = leaps(m, key, VENOM_OVER)
                assertTrue(leaps.isEmpty(), "move $i, seed $key: $leaps")
            }
        }
    }

    /** What the test above would say of the engine's own: it takes hold, lets go and is full, each at once. */
    @Test
    fun `the engine's leaps at three moments`() {
        val at = (0 until SEEDS).flatMap { leaps(moves.last(), it, 0.0).keys }.toSet()
        assertEquals(setOf(.2, .66, .8), at)
    }

    private companion object {
        const val WIDE = 270
        const val HIGH = 180
        const val LEFT = 10.0
        const val TOP = 10.0
        const val SEEDS = 12
        const val STEPS = 500.0

        /** Nothing has caught before it. */
        const val FROM = 90.0

        /** What a lash's fold over itself fills or opens at once, px, on the engine's own way as well. */
        const val LEAST = 6
    }
}
