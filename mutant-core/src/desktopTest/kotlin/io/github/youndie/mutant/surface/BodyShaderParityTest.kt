package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.theme.LocalMutantColors
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.tokens.MutantPalettes
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-110, Q1 of the spike, held since B-128 to the line set before its first render: the same bodies at a frozen time
 * drawn by paths and by the shader, with the same parts (the decorations left out of both), at density 1 and 2.625, in
 * both themes; at most 0.5 % of the stage's pixels differ by more than 32 in any channel, in every case. B-110's shader,
 * reading its edge off the field, was at 1.86–3.55 %. A sheet of both renders goes to `build/b-110/`.
 */
@OptIn(ExperimentalTestApi::class)
class BodyShaderParityTest {
    private class Case(
        val name: String,
        val body: MutantBody,
        val w: Int,
        val h: Int,
    )

    private val cases =
        listOf(
            Case("card", MutantBody.Card, 328, 80),
            Case("button", MutantBody.Btn, 160, 48),
            Case("fab", MutantBody.Fab, 56, 56),
        )
    private val skip = setOf(BodyPart.Speckle, BodyPart.Mosaic, BodyPart.DeadPixels, BodyPart.FlowLines)

    private fun render(
        case: Case,
        onGpu: Boolean,
        density: Float,
        print: Boolean,
        parts: Set<BodyPart> = skip,
        focused: Boolean = false,
    ): BufferedImage {
        var out: BufferedImage? = null
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(density),
                    LocalMutantBodyOnGpu provides onGpu,
                    LocalMutantSkipBodyParts provides parts,
                    LocalMutantColors provides if (print) MutantPalettes.Kopiya else MutantPalettes.Efir,
                ) {
                    ProvideMutantClock(remember { MutantClock(startMs = 5000.0, frozen = true) }) {
                        Box(Modifier.size((case.w + 48).dp, (case.h + 80).dp).testTag("stage")) {
                            MutantSurface(
                                case.body,
                                "b110/${case.name}",
                                Modifier.offset(24.dp, 16.dp).size(case.w.dp, case.h.dp),
                                focused = focused,
                            ) {}
                        }
                    }
                }
            }
            out = onNodeWithTag("stage").captureToImage().toAwtImage()
        }
        return out!!
    }

    private fun share(
        a: BufferedImage,
        b: BufferedImage,
    ): Double {
        var n = 0
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                val p = a.getRGB(x, y)
                val q = b.getRGB(x, y)
                var far = false
                for (sh in intArrayOf(24, 16, 8, 0)) if (abs((p shr sh and 255) - (q shr sh and 255)) > 32) far = true
                if (far) n++
            }
        }
        return 100.0 * n / (a.width * a.height)
    }

    /**
     * B-132: the cases the owner accepted over the line of 0.5 % on 2026-11-18, each with its own ceiling. The shader draws
     * the marched polyline, the paths smooth it (quadratics through the midpoints, near points dropped), so a drip's end is
     * a little more angular there: 0.50–0.59 % when accepted. A case not listed is still held at 0.5 %; a listed one may not
     * grow past 0.6 %, and leaves the list once B-132 brings it back under the line.
     */
    private val known =
        mapOf(
            "button-kopiya-1.0" to 0.6,
            "card-kopiya-2.625" to 0.6,
            "button-kopiya-2.625" to 0.6,
            "fab-kopiya-2.625" to 0.6,
        )

    @Test
    fun `the shader draws what the paths draw, within half a percent`() {
        val dir = File("build/b-110").apply { mkdirs() }
        val lines = ArrayList<String>()
        val over = ArrayList<String>()
        for (print in listOf(false, true)) {
            for (d in listOf(1f, 2.625f)) {
                for (c in cases) {
                    val paths = render(c, onGpu = false, d, print)
                    val shader = render(c, onGpu = true, d, print)
                    val s = share(paths, shader)
                    val tag = "${c.name}-${if (print) "kopiya" else "efir"}-$d"
                    lines += "$tag ${"%.3f".format(s)} %"
                    if (s > (known[tag] ?: 0.5)) over += "$tag ${"%.3f".format(s)} % over ${known[tag] ?: 0.5} %"
                    val sheet = BufferedImage(paths.width * 2 + 8, paths.height, BufferedImage.TYPE_INT_ARGB)
                    sheet.graphics.apply {
                        drawImage(paths, 0, 0, null)
                        drawImage(shader, paths.width + 8, 0, null)
                    }
                    ImageIO.write(sheet, "png", File(dir, "$tag.png"))
                }
            }
        }
        File(dir, "shares.txt").writeText(lines.joinToString("\n") + "\n")
        println(lines.joinToString("\n"))
        assertTrue(over.isEmpty(), "cases over their line: ${over.joinToString("; ")}")
    }

    /** B-131: the same, every decoration drawn by both; the line, set before the first render, 0.8 %. */
    @Test
    fun `with every decoration, the shader draws what the paths draw, within 0_8 percent`() {
        val dir = File("build/b-131").apply { mkdirs() }
        val lines = ArrayList<String>()
        var worst = 0.0
        for (print in listOf(false, true)) {
            for (d in listOf(1f, 2.625f)) {
                for (c in cases) {
                    val paths = render(c, onGpu = false, d, print, emptySet())
                    val shader = render(c, onGpu = true, d, print, emptySet())
                    val s = share(paths, shader)
                    worst = maxOf(worst, s)
                    val tag = "${c.name}-${if (print) "kopiya" else "efir"}-$d"
                    lines += "$tag ${"%.2f".format(s)} %"
                    val sheet = BufferedImage(paths.width * 2 + 8, paths.height, BufferedImage.TYPE_INT_ARGB)
                    sheet.graphics.apply {
                        drawImage(paths, 0, 0, null)
                        drawImage(shader, paths.width + 8, 0, null)
                    }
                    ImageIO.write(sheet, "png", File(dir, "$tag.png"))
                }
            }
        }
        File(dir, "shares.txt").writeText(lines.joinToString("\n") + "\n")
        println(lines.joinToString("\n"))
        assertTrue(worst <= 0.8, "a case over the line of 0.8 %: ${lines.joinToString("; ")}")
    }

    /** B-234: its brackets kept a whole body on paths, the widest of a page while its search is open. */
    @Test
    fun `a focused body is drawn by the shader too, its brackets over it`() {
        for (case in cases) {
            for (print in listOf(false, true)) {
                val paths = render(case, onGpu = false, 2.625f, print, emptySet(), focused = true)
                val shader = render(case, onGpu = true, 2.625f, print, emptySet(), focused = true)
                val rest = render(case, onGpu = true, 2.625f, print, emptySet())
                val s = share(paths, shader)
                assertTrue(s in 1e-6..0.8, "${case.name}, print $print: $s %, 0 being the paths themselves")
                assertTrue(share(shader, rest) > 0.1, "${case.name}: no brackets")
            }
        }
    }
}
