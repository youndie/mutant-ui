package io.github.youndie.mutant.surface

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.toPixelMap
import io.github.youndie.mutant.gen.DistanceField
import io.github.youndie.mutant.gen.INK_LINE
import io.github.youndie.mutant.gen.IsoLines
import io.github.youndie.mutant.gen.bodyOutline
import io.github.youndie.mutant.gen.march
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-267: a hole narrower than the ink's line is a spot of ink, not a ring with the fill in it. */
class InkedHoleTest {
    // Compose has its graphics only once a scene was made.
    init {
        onUiThread { ImageComposeScene(1, 1).close() }
    }

    @Test
    fun `a hole of any size shows no fill in it`() {
        val wrong = ArrayList<String>()
        for (step in listOf(.9, 1.5)) {
            for (wide in 2..30) {
                for (tall in 2..30) {
                    val rx = wide / 10.0
                    val ry = tall / 10.0
                    val left = fillIn(rx, ry, step) ?: continue
                    if (left > FAINT) wrong += "$rx by $ry dp, step $step: $left"
                }
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size}: ${wrong.take(12)}")
    }

    /** The same loop round a drop let go keeps its fill, as the engine draws it. */
    @Test
    fun `a drop is no hole`() {
        for (r in 5..14) {
            assertEquals(
                1,
                bodyOutline(spot(r / 10.0, r / 10.0, .9, drop = true), 0.0).loops.size,
                "a drop of $r tenths",
            )
        }
    }

    /** A hole of [rx] by [ry] dp each way in a body without end, or such a [drop] with none about it. */
    private fun spot(
        rx: Double,
        ry: Double,
        step: Double,
        drop: Boolean = false,
    ): IsoLines {
        val n = (SIZE / step).toInt()
        val values =
            FloatArray(n * n) { i ->
                val x = (i % n * step - MIDDLE) / rx
                val y = (i / n * step - MIDDLE) / ry
                ((1 - hypot(x, y)) * minOf(rx, ry) * if (drop) -1 else 1).toFloat()
            }
        return march(DistanceField(values, n, n, 0.0, 0.0, step), 0.0)
    }

    /** How much of the fill, 0…1, is left at most inside a hole of [rx] by [ry] dp each way; null where the grid sees none. */
    private fun fillIn(
        rx: Double,
        ry: Double,
        step: Double,
    ): Float? {
        val lines = spot(rx, ry, step)
        if (lines.count == 0) return null
        val path = bodyOutline(lines, 0.0).toPath()
        val image = ImageBitmap((SIZE * SCALE).toInt(), (SIZE * SCALE).toInt())
        val canvas = Canvas(image)
        canvas.scale(SCALE, SCALE)
        canvas.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), Paint().apply { color = Color.White })
        val ink =
            Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = INK_LINE.toFloat()
                strokeJoin = StrokeJoin.Round
            }
        canvas.drawPath(path, ink)
        // Where the hole is wider than its ink the ground shows there, not the fill.
        if (minOf(rx, ry) * 2 > INK_LINE - EDGE) canvas.drawPath(path, Paint().apply { color = Color.Black })
        val map = image.toPixelMap()
        var most = 0f
        for (j in 0 until image.height) {
            for (i in 0 until image.width) {
                val x = (i + .5) / SCALE - MIDDLE
                val y = (j + .5) / SCALE - MIDDLE
                if (hypot(x, y) < INK_LINE / 2 - EDGE) most = maxOf(most, map[i, j].red)
            }
        }
        return most
    }

    private companion object {
        const val SIZE = 24.0

        /** On no point of either grid, nor a spot's edge on one. */
        const val MIDDLE = 11.63
        const val SCALE = 4f

        /** The ink's own edge, dp, and what is left of the fill there by rounding. */
        const val EDGE = .6
        const val FAINT = .1f
    }
}
