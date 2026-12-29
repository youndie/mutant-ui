package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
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
 * B-234: a joined pair drawn by the shader against the same pair by paths, at eight gaps in both themes, held to the line a body alone is
 * ([BodyShaderParityTest]): at most 0.5 % of the pixels differ by more than 32 levels. A sheet of both goes to `build/b-234/`.
 */
@OptIn(ExperimentalTestApi::class)
class JoinShaderParityTest {
    private val skip = setOf(BodyPart.Speckle, BodyPart.Mosaic, BodyPart.DeadPixels, BodyPart.FlowLines)

    private fun render(
        gap: Float,
        onGpu: Boolean,
        density: Float,
        print: Boolean,
        parts: Set<BodyPart>,
        under: Boolean,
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
                    val colors = LocalMutantColors.current
                    ProvideMutantClock(remember { MutantClock(startMs = 5000.0, frozen = true) }) {
                        Box(Modifier.size(W.dp, H.dp).background(colors.background).testTag("stage")) {
                            MutantMorphGroup {
                                Box {
                                    // Two colours, one of them with a shadow, the later lying over the earlier.
                                    MutantSurface(
                                        MutantBody.Card,
                                        "b234/a",
                                        Modifier.absoluteOffset(24.dp, 40.dp).size(120.dp, 48.dp),
                                    ) {}
                                    val at =
                                        if (under) {
                                            Modifier.absoluteOffset(60.dp, (88 + gap).dp)
                                        } else {
                                            Modifier
                                                .absoluteOffset((144 + gap).dp, 44.dp)
                                        }
                                    MutantSurface(MutantBody.Fab, "b234/b", at.size(56.dp, 56.dp)) {}
                                }
                            }
                        }
                    }
                }
            }
            out = onNodeWithTag("stage").captureToImage().toAwtImage()
        }
        return checkNotNull(out)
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
                if ((0..16 step 8).any { abs((p shr it and 255) - (q shr it and 255)) > 32 }) n++
            }
        }
        return 100.0 * n / (a.width * a.height)
    }

    private fun check(
        parts: Set<BodyPart>,
        most: Double,
        name: String,
    ) {
        val dir = File("build/b-234").apply { mkdirs() }
        val seen = ArrayList<String>()
        var worst = 0.0
        for (density in listOf(1f, 2.625f)) {
            for (print in listOf(false, true)) {
                for (gap in GAPS) {
                    val under = gap == GAPS[3] || gap == GAPS[5]
                    val paths = render(gap, false, density, print, parts, under)
                    val shader = render(gap, true, density, print, parts, under)
                    val s = share(paths, shader)
                    // Not the same way twice: a body the shader does not take is drawn by paths.
                    assertTrue(s > 0, "$density $gap: drawn by paths")
                    seen += "$density ${if (print) "Kopiya" else "Efir"} $gap: ${"%.3f".format(s)}"
                    worst = maxOf(worst, s)
                    if (density > 2) {
                        val sheet = BufferedImage(paths.width * 2, paths.height, BufferedImage.TYPE_INT_RGB)
                        sheet.graphics.drawImage(paths, 0, 0, null)
                        sheet.graphics.drawImage(shader, paths.width, 0, null)
                        ImageIO.write(sheet, "png", File(dir, "$name-${if (print) "kopiya" else "efir"}-$gap.png"))
                    }
                }
            }
        }
        println("B-234 $name, % of pixels over 32 levels: $seen")
        assertTrue(worst <= most, "worst $worst % of $seen")
    }

    @Test
    fun `the shader draws a joined pair as the paths do, within half a percent`() = check(skip, .5, "bare")

    @Test
    fun `with every decoration, within 0_8 percent`() = check(emptySet(), .8, "whole")

    private companion object {
        const val W = 260
        const val H = 200
        val GAPS = listOf(-20f, -6f, 0f, 2f, 5f, 8f, 12f, 30f)
    }
}
