package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.MutantGenerator
import io.github.youndie.mutant.gen.Slot
import io.github.youndie.mutant.surface.HeldInstance
import io.github.youndie.mutant.surface.LocalMutantSetOut
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.surface.SetOut
import io.github.youndie.mutant.surface.onUiThread
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Bitmap
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** B-277: a sheet and a drawer stand past the edge until their bodies are built, and come in from there. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class PanelSetOutTest {
    /** The one body of a window, its build held up by [gate]. */
    private class Slow {
        val gate = CountDownLatch(1)
        val body = HeldInstance()

        private val slot =
            Slot(
                ox = 0.0,
                oy = 0.0,
                w = 100.0,
                h = 40.0,
                r = 12.0,
                over = 24.0,
                dripShare = .55,
                wobble = 1.0,
                round = false,
                calm = 1.0,
                dead = false,
                marks = true,
                edge = true,
                textZone = doubleArrayOf(-99.0, -99.0, 0.0, 0.0),
                cleanZone = doubleArrayOf(0.0, 0.0, 0.0, 0.0),
            )

        fun start() =
            body.startFirst(listOf("slow"), CoroutineScope(Dispatchers.Default)) {
                gate.await()
                Triple(MutantGenerator("mutant-01").instance(slot, "slow"), FieldCache(), null) to null
            }
    }

    private fun scene(content: @Composable () -> Unit) = ImageComposeScene(360, 640, Density(1f)) { content() }

    private class Frames(
        private val scene: ImageComposeScene,
    ) {
        private var n = 0L

        fun next(): Bitmap =
            Bitmap().apply {
                val image = scene.render(n++ * 16_666_667L)
                allocN32Pixels(image.width, image.height)
                image.readPixels(this)
            }
    }

    @Test
    fun it_sets_out_in_the_frame_that_finds_its_bodies() =
        onUiThread {
            val slow = Slow()
            val out = SetOut(waits = true)
            var left = 0
            val scene = scene { out.Watch { left++ } }
            val frames = Frames(scene)
            slow.start()
            assertTrue(out.holds(slow.body), "a body being built is held")
            repeat(4) { frames.next() }
            assertTrue(out.waiting)
            assertEquals(0, left)
            slow.gate.countDown()
            while (!slow.body.firstDone) Thread.sleep(1)
            frames.next()
            assertFalse(out.waiting)
            assertFalse(out.holds(slow.body), "nothing is held once it has set out")
            repeat(4) { frames.next() }
            assertEquals(1, left, "it leaves once")
            scene.close()
        }

    @Test
    fun it_sets_out_without_a_body_that_never_comes() =
        onUiThread {
            val slow = Slow()
            val out = SetOut(waits = true)
            val scene = scene { out.Watch { } }
            val frames = Frames(scene)
            slow.start()
            out.holds(slow.body)
            repeat(8) { frames.next() }
            assertTrue(out.waiting)
            repeat(8) { frames.next() }
            assertFalse(out.waiting)
            slow.gate.countDown()
            scene.close()
        }

    @Test
    fun a_body_draws_nothing_until_its_window_sets_out() =
        onUiThread {
            val out = SetOut(waits = true)
            var watched by mutableStateOf(false)
            val scene =
                scene {
                    MutantTheme(reduceMotion = false) {
                        CompositionLocalProvider(LocalMutantSetOut provides out) {
                            MutantSurface(MutantBody.Card, "set-out-card", Modifier.size(200.dp, 80.dp)) { }
                        }
                        if (watched) out.Watch { }
                    }
                }
            val frames = Frames(scene)
            repeat(6) {
                assertEquals(0, shown(frames.next()), "frame $it")
                // Time enough for the build to be done: it is not what keeps the body away.
                Thread.sleep(20)
            }
            watched = true
            repeat(3) { frames.next() }
            assertTrue(shown(frames.next()) > 2_000, "and is there once it has")
            scene.close()
        }

    private fun opens(panel: @Composable (Boolean) -> Unit) =
        onUiThread {
            var open by mutableStateOf(false)
            val scene =
                scene { MutantTheme(reduceMotion = false) { Box(Modifier.fillMaxSize()) { panel(open) } } }
            val frames = Frames(scene)
            repeat(3) { frames.next() }
            val shut = shown(frames.next())
            assertEquals(0, shut)
            open = true
            val inked = ArrayList<Int>()
            repeat(60) {
                inked += shown(frames.next())
                // A frame's time, so that a build has it.
                Thread.sleep(8)
            }
            val full = inked.last()
            assertTrue(full > 2_000, "it stands open: $full")
            val first = inked.first { it > 0 }
            assertTrue(first < full / 3, "it comes in from the edge: $first of $full px in its first frame that shows")
            // Up to its place it only gains: no frame shows it further in than the next.
            val rise = inked.dropWhile { it == 0 }.take(8)
            assertEquals(rise.sorted(), rise, "it leaps on its way in")
            scene.close()
        }

    /** The pixels that are nearly opaque: the panel's, not the scrim's. */
    private fun shown(b: Bitmap): Int =
        (0 until b.height).sumOf { y -> (0 until b.width).count { x -> b.getColor(x, y) ushr 24 > 240 } }

    @Test
    fun a_sheet_comes_in_from_the_edge_with_its_body() =
        opens { open ->
            MutantBottomSheet(open, { }, windowInsets = WindowInsets(0), key = "set-out-sheet") {
                Box(Modifier.fillMaxWidth().height(120.dp))
            }
        }

    @Test
    fun a_drawer_comes_in_from_the_edge_with_its_body() =
        opens { open ->
            MutantNavigationDrawer(open, { }, listOf(MutantDrawerItem("CH 01", "Эфир")), 0, { }, key = "set-out-drawer")
        }

    @Test
    fun a_panel_shut_before_it_set_out_never_shows() =
        onUiThread {
            var open by mutableStateOf(false)
            val scene =
                scene {
                    MutantTheme(reduceMotion = false) {
                        MutantBottomSheet(open, { }, windowInsets = WindowInsets(0), key = "set-out-shut") {
                            Box(Modifier.fillMaxWidth().height(400.dp))
                        }
                    }
                }
            val frames = Frames(scene)
            repeat(3) { frames.next() }
            open = true
            frames.next()
            open = false
            repeat(30) { assertEquals(0, shown(frames.next()), "frame $it") }
            scene.close()
        }
}
