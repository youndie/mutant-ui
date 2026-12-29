package io.github.youndie.mutant.surface

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-158: the keyframe loss's band reads a bitmap's pixels and makes an image of them in one form on every target —
 * premultiplied RGBA, red in an `Int`'s low byte — whatever order the platform's bitmaps keep (the browser reads Skiko's
 * memory in one block).
 *
 * Inside a Compose host, as the band reads them: since Compose 1.13 an `ImageBitmap` off Android is made by the graphics
 * implementation a host registers (a window, a view controller, the test rule), and outside one there is none.
 */
@OptIn(ExperimentalTestApi::class)
class ImagePixelsTest {
    private fun ints(image: ImageBitmap) = IntArray(image.width * image.height).also { readImagePixels(image, it) }

    @Test
    fun `a bitmap's pixels read as premultiplied RGBA and an image of them reads the same`() =
        runComposeUiTest {
            val image = ImageBitmap(3, 2)
            val canvas = Canvas(image)
            val red = Paint().apply { color = Color(0xFFFF0000) }
            val blue = Paint().apply { color = Color(0xFF0000FF) }
            canvas.drawRect(0f, 0f, 1f, 2f, red)
            canvas.drawRect(1f, 0f, 2f, 2f, blue)
            val px = ints(image)
            assertEquals(0xFF0000FF.toInt(), px[0], "red: R in the low byte, A in the high")
            assertEquals(0xFFFF0000.toInt(), px[1], "blue: B in the third byte")
            assertEquals(0, px[2], "transparent")
            val again = ints(imageOfPixels(px, 3, 2))
            assertEquals(px.toList(), again.toList(), "an image of the pixels reads them back")
            // A drawn image: the band's way of handing its pixels to Skia.
            val copy = ImageBitmap(3, 2)
            Canvas(copy).drawImage(imageOfPixels(px, 3, 2), Offset.Zero, Paint())
            assertEquals(px.toList(), ints(copy).toList(), "drawn, the same pixels")
            assertEquals(Size(3f, 2f), Size(copy.width.toFloat(), copy.height.toFloat()))
        }

    /** B-295: a step of the loss worked out between two frames shows nothing until its own, and then what it always did. */
    @Test
    fun `a band worked out ahead is the band worked out in its frame and shows only then`() =
        runComposeUiTest {
            val w = 60
            val h = 40
            val r = Random(5)
            val direct = BandPixels(w, 10, 10 + h)
            for (i in direct.px.indices) direct.px[i] = if (r.nextInt(9) == 0) 0 else r.nextInt() or OPAQUE
            val ahead = direct.copy()
            val clean = direct.copy()
            val blank = Paint().apply { blendMode = BlendMode.Clear }

            fun shown(band: BandPixels): List<Int> {
                val out = ImageBitmap(w, h + 20)
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(out), Size(w.toFloat(), h + 20f)) {
                    band.draw(this)
                }
                return ints(out).toList()
            }

            fun drag(
                band: BandPixels,
                step: Int,
            ) {
                val q = Random(step)
                repeat(12) {
                    val size = IntSize(4 + q.nextInt(20), 3 + q.nextInt(12))
                    val at = IntOffset(q.nextInt(-4, w), q.nextInt(4, 10 + h))
                    band.drawPart(band, at, size, at + IntOffset(q.nextInt(-9, 9), q.nextInt(-3, 9)), Paint())
                }
                band.drawRect(3f + step, 12f, 20f + step, 30f, Paint().apply { color = Color(0x4DFF2E93) })
            }

            fun words(
                band: BandPixels,
                step: Int,
            ) {
                val at = IntOffset(5 + step, 14 + 2 * step)
                band.drawRect(at.x + 0f, at.y + 0f, at.x + 17f, at.y + 8f, blank)
                band.drawPart(clean, at, IntSize(17, 8), at, Paint())
            }
            var done = -1
            for (step in 0..11) {
                ahead.turn()
                if (done != step) drag(ahead, step)
                words(ahead, step)
                drag(direct, step)
                words(direct, step)
                val now = shown(direct)
                assertEquals(now, shown(ahead), "step $step")
                // Every third is late: worked out in its frame. Of the others half are not handed over in time.
                if (step % 3 == 2) continue
                assertTrue(ahead.goAhead())
                drag(ahead, step + 1)
                done = step + 1
                assertEquals(now, shown(ahead), "nothing of step ${step + 1} is seen before it")
                if (step % 2 == 0) ahead.handOver()
                assertEquals(now, shown(ahead), "nor once it is handed over")
            }
        }

    private companion object {
        const val OPAQUE = 0xFF shl 24
    }
}
