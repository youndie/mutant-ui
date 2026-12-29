package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.continuity.top
import io.github.youndie.mutant.continuity.waitForBuilds
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** How a [MorphStage] draws: as the desktop does, as the browser does, and with what probes. */
internal class MorphLook(
    val browser: Boolean = false,
    val pool: Boolean = false,
    val reduceMotion: Boolean = false,
    val asImage: Boolean = true,
)

/** B-233's scene: [WIDE] × [TALL] px at 1 dp a pixel, its frames 16 ms apart, its clock [clock]. It lives on the UI's thread. */
internal class MorphStage(
    val clock: MutantClock = MutantClock(startMs = 5_000.0, frozen = true),
    look: MorphLook = MorphLook(),
    content: @Composable () -> Unit,
) : AutoCloseable {
    /** The bodies' draws so far, and those of them from an image. */
    var draws = 0
        private set
    var images = 0
        private set

    /** The frames of bodies built in the frame that drew them (B-286). */
    var builtHere = 0
        private set
    private var now = 0L
    private var pixels by mutableFloatStateOf(1f)
    private var root: Job? = null
    private val faults = SceneFaults()
    private val scene =
        onUiThread {
            ImageComposeScene(WIDE, TALL, Density(1f), coroutineContext = faults.context) {
                root = rememberCoroutineScope().coroutineContext.job.top()
                CompositionLocalProvider(
                    LocalDensity provides Density(pixels),
                    LocalMutantFirstFrameWaits provides if (look.browser) false else null,
                    LocalMutantBodyOnGpu provides look.browser,
                    LocalMutantPoolBodies provides (look.browser || look.pool),
                    LocalMutantTickWaits provides !look.browser,
                    LocalMutantBodyAsImage provides look.asImage,
                    LocalMutantFrameProbe provides { _, image, _ ->
                        draws++
                        if (image) images++
                    },
                    LocalMutantBuiltHereProbe provides { _, first -> if (!first) builtHere++ },
                ) {
                    MutantTheme(reduceMotion = look.reduceMotion) {
                        ProvideMutantClock(clock) {
                            Box(Modifier.fillMaxSize().background(MutantTheme.colors.background)) { content() }
                        }
                    }
                }
            }
        }

    /** The next frame's pixels. */
    fun frame(): Shown =
        onUiThread {
            now += 16
            val bitmap = Bitmap.makeFromImage(scene.render(now * 1_000_000))
            val px = IntArray(WIDE * TALL)
            val argb = ImageInfo(WIDE, TALL, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
            ByteBuffer
                .wrap(checkNotNull(bitmap.readPixels(argb)))
                .order(ByteOrder.LITTLE_ENDIAN)
                .asIntBuffer()
                .get(px)
            bitmap.close()
            faults.raise()
            Shown(px)
        }

    /** The page is scaled: [density] pixels a dp from the next frame on, everything laid out again (B-293). */
    fun rescale(density: Float) = onUiThread { pixels = density }

    /** The next frame once all that was asked for off the frame is built, however busy the machine. */
    fun settled(): Shown {
        root?.waitForBuilds()
        return frame()
    }

    /** [n] frames, with real time between them for what is built off the frame; the last one's pixels. */
    fun frames(n: Int): Shown {
        repeat(n - 1) {
            frame()
            Thread.sleep(REAL_MS)
        }
        return frame()
    }

    /** Whether something asks for another frame. */
    fun asks(): Boolean = scene.hasInvalidations()

    /** A press and its release at ([x], [y]) with nothing between them. */
    fun click(
        x: Int,
        y: Int,
    ) = onUiThread {
        for (type in listOf(PointerEventType.Press, PointerEventType.Release)) {
            scene.sendPointerEvent(type, Offset(x.toFloat(), y.toFloat()))
        }
    }

    override fun close() = onUiThread { scene.close() }

    companion object {
        const val WIDE = 320
        const val TALL = 240
        private const val REAL_MS = 4L
    }
}

/** A picture of a [MorphStage]. */
internal class Shown(
    val px: IntArray,
) {
    operator fun get(
        x: Int,
        y: Int,
    ): Int = px[y * MorphStage.WIDE + x]

    /** For looking at: the picture as a PNG at [path]. */
    fun save(path: String) {
        val image =
            java.awt.image.BufferedImage(MorphStage.WIDE, MorphStage.TALL, java.awt.image.BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, MorphStage.WIDE, MorphStage.TALL, px, 0, MorphStage.WIDE)
        javax.imageio.ImageIO.write(image, "png", java.io.File(path))
    }

    /** Lime, or lime for the most part: a strand drawn out is 1.5 px of it between two lines (B-232). */
    private fun lime(i: Int): Boolean {
        val green = px[i] shr 8 and 255
        return green >= MOSTLY && green > 3 * (px[i] and 255)
    }

    /** How many separate pieces of lime there are, of [least] px and more: a drop or a sliver is none. */
    fun pieces(least: Int = 400): Int {
        val seen = BooleanArray(px.size)
        val stack = ArrayDeque<Int>()
        var pieces = 0
        for (from in px.indices) {
            if (seen[from] || !lime(from)) continue
            var size = 0
            seen[from] = true
            stack += from
            while (stack.isNotEmpty()) {
                val i = stack.removeLast()
                size++
                val x = i % MorphStage.WIDE
                for (o in intArrayOf(
                    i - MorphStage.WIDE,
                    i + MorphStage.WIDE,
                    if (x > 0) i - 1 else -1,
                    if (x < MorphStage.WIDE - 1) i + 1 else -1,
                )) {
                    if (o !in px.indices || seen[o] || !lime(o)) continue
                    seen[o] = true
                    stack += o
                }
            }
            if (size >= least) pieces++
        }
        return pieces
    }

    /** The pixels in [xs] × [ys] that differ from [other]'s by more than [over] in a channel. */
    fun differs(
        other: Shown,
        xs: IntRange = 0 until MorphStage.WIDE,
        ys: IntRange = 0 until MorphStage.TALL,
        over: Int = 0,
    ): Int =
        ys.sumOf { y ->
            xs.count { x ->
                val a = this[x, y]
                val b = other[x, y]
                (0..16 step 8).any { abs((a shr it and 255) - (b shr it and 255)) > over }
            }
        }

    companion object {
        /** A third of the lime's green: a strand between two rows of pixels gives each half, and less where two bodies' lines meet. */
        const val MOSTLY = 90
    }
}

/** A lime body [width] × [height] dp named [name]. */
@Composable
internal fun Lime(
    name: String,
    modifier: Modifier = Modifier,
    width: Int = 90,
    height: Int = 56,
    state: BodyState = BodyState.Rest,
    content: @Composable () -> Unit = {},
) = MutantSurface(
    MutantBody.Btn,
    name,
    modifier.size(width.dp, height.dp),
    fill = MutantTheme.colors.primary,
    state = state,
) { content() }
