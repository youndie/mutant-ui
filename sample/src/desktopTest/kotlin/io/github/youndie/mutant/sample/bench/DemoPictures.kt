package io.github.youndie.mutant.sample.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import io.github.youndie.mutant.sample.DemoScreen
import io.github.youndie.mutant.sample.DemoScreenFrame
import io.github.youndie.mutant.sample.SampleLanguage
import io.github.youndie.mutant.sample.SampleStrings
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantPalettes
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.system.exitProcess

/**
 * B-283: the demo's own pictures, for the README and for the site: `./gradlew :sample:demoPictures --args="<out dir>"`. Its screens
 * in both palettes, and `joins.gif`, what a visitor does first and what comes of it. On the test's clock and with no window, so
 * the same each time. Needs `ffmpeg`.
 */
fun main(args: Array<String>) {
    val out = File(args[0]).absoluteFile.apply { mkdirs() }
    for ((palette, kopiya) in listOf("efir" to false, "kopiya" to true)) {
        for (screen in listOf(DemoScreen.Library, DemoScreen.Recording)) {
            phone(screen, kopiya, 2f) { shoot ->
                ImageIO.write(shoot(), "png", File(out, "${screen.name.lowercase()}-$palette.png"))
            }
        }
    }
    joins(File(out, "joins.gif"))
    exitProcess(0)
}

private val s = SampleStrings(SampleLanguage.English)

@OptIn(ExperimentalTestApi::class)
private fun phone(
    screen: DemoScreen,
    kopiya: Boolean,
    density: Float,
    play: ComposeUiTest.(shoot: () -> BufferedImage) -> Unit,
) = runSkikoComposeUiTest(Size(500 * density, 860 * density)) {
    mainClock.autoAdvance = false
    setContent {
        CompositionLocalProvider(LocalDensity provides Density(density)) {
            MutantTheme(if (kopiya) MutantPalettes.Kopiya else MutantPalettes.Efir, reduceMotion = false) {
                // No keyframe loss: it breaks the picture at a time of its own.
                Box { DemoScreenFrame(screen, s, dialogOpen = false, keyframeLoss = false) }
            }
        }
    }
    mainClock.advanceTimeBy(SETTLE_MS)
    play { onNodeWithTag("demo-${screen.name.lowercase()}", useUnmergedTree = true).captureToImage().toAwtImage() }
}

/** The button lets its actions out, one of them says so and lifts it, the search opens and closes, the queue's button joins. */
@OptIn(ExperimentalTestApi::class)
private fun joins(out: File) {
    val frames = File(out.parentFile, "frames").apply { mkdirs() }
    try {
        var n = 0
        phone(DemoScreen.Library, kopiya = false, 1f) { shoot ->
            fun film(ms: Int) =
                repeat(ms / FRAME_MS) {
                    ImageIO.write(shoot(), "png", File(frames, "%04d.png".format(n++)))
                    mainClock.advanceTimeBy(FRAME_MS.toLong())
                }
            film(500)
            onNodeWithContentDescription(s.add).performClick()
            film(1_300)
            onNodeWithContentDescription(s.putInQueue).performClick()
            film(1_500)
            onNodeWithContentDescription(s.findRecording).performClick()
            film(1_500)
            onNodeWithContentDescription(s.close).performClick()
            film(700)
            onNodeWithText(s.queue).performClick()
            film(900)
            onNodeWithContentDescription(s.putInQueue).performClick()
            film(1_600)
        }
        val made =
            ProcessBuilder(
                "ffmpeg",
                "-loglevel",
                "error",
                "-y",
                "-framerate",
                "${1000 / FRAME_MS}",
                "-i",
                "$frames/%04d.png",
                "-vf",
                PALETTE,
                out.path,
            ).inheritIO().start().waitFor()
        check(made == 0) { "ffmpeg ended with $made" }
    } finally {
        frames.deleteRecursively()
    }
}

/** The bodies built, the bar's pill home, the recording's message in. */
private const val SETTLE_MS = 900L

/** 12.5 pictures a second, a GIF's hundredths of a second whole. */
private const val FRAME_MS = 80

/** The phone at 300 wide, in the colours of the film itself and with no dither, which the Tape's noise would set boiling. */
private const val PALETTE =
    "scale=300:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=64:stats_mode=full[p];[b][p]paletteuse=dither=none:diff_mode=rectangle"
