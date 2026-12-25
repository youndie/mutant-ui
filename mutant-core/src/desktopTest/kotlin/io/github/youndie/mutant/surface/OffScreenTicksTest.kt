package io.github.youndie.mutant.surface

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-87: a body off the screen builds no tick — a scrolled-away body, or one outside a box it is laid out in — and
 * ticks again once it shows, whether it was scrolled into view or a box grew to it.
 */
@OptIn(ExperimentalTestApi::class)
class OffScreenTicksTest {
    private class Count {
        var frames = 0
    }

    /** A 360 × [viewport] dp scrolled column with one card [gap] dp down it, and 3 000 dp under it to scroll by. */
    private fun ComposeUiTest.column(
        count: Count,
        gap: Int,
        scroll: ScrollState,
        viewport: () -> Int,
    ) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(1f),
                LocalMutantFrameProbe provides { _, _, _ -> count.frames++ },
            ) {
                ProvideMutantClock(remember { MutantClock() }) {
                    Box(Modifier.size(360.dp, viewport().dp)) {
                        Column(Modifier.verticalScroll(scroll)) {
                            Spacer(Modifier.height(gap.dp))
                            MutantSurface(MutantBody.Card, "card/b87", Modifier.size(328.dp, 80.dp)) {}
                            Spacer(Modifier.height(3_000.dp))
                        }
                    }
                }
            }
        }
    }

    /** The body's frames over [ms] of clock, in whole frames, real time between them for the builds ahead. */
    private fun ComposeUiTest.framesOver(
        count: Count,
        ms: Int,
    ): Int {
        val from = count.frames
        repeat(ms / 16) {
            mainClock.advanceTimeByFrame()
            Thread.sleep(4)
        }
        return count.frames - from
    }

    @Test
    fun `a body scrolled away builds no tick and ticks again once scrolled back`() =
        runComposeUiTest {
            val count = Count()
            val scroll = ScrollState(0)
            column(count, gap = 10, scroll) { 300 }
            framesOver(count, 1_000)
            val shown = framesOver(count, 2_000)
            assertTrue(shown >= 14, "on the screen, a tick's frame eight times a second: $shown in 2 s")
            runBlocking { scroll.scrollTo(2_000) }
            framesOver(count, 250)
            assertEquals(0, framesOver(count, 2_000), "frames of a body scrolled 2 000 dp away")
            runBlocking { scroll.scrollTo(0) }
            framesOver(count, 250)
            val back = framesOver(count, 2_000)
            assertTrue(back >= 14, "scrolled back, it ticks again: $back in 2 s")
        }

    @Test
    fun `a body a box grows to ticks again`() =
        runComposeUiTest {
            val count = Count()
            var viewport by mutableIntStateOf(300)
            // The test's window is 768 dp tall: the box grows inside it.
            column(count, gap = 500, ScrollState(0)) { viewport }
            framesOver(count, 1_000)
            assertEquals(0, framesOver(count, 2_000), "frames of a body 500 dp down a 300 dp box")
            // The box grows past the body. The body does not move; the box's layout places it again, and tells it.
            viewport = 700
            framesOver(count, 250)
            val grown = framesOver(count, 2_000)
            assertTrue(grown >= 14, "once the box reaches it, it ticks again: $grown in 2 s")
        }

    /** An `offset` lays its content out past its own box, which clips nothing: B-237 found such a body drawn once and then never. */
    @Test
    fun `a body offset past its own box ticks`() =
        runComposeUiTest {
            val count = Count()
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalMutantFrameProbe provides { _, _, _ -> count.frames++ },
                ) {
                    ProvideMutantClock(remember { MutantClock() }) {
                        Box(Modifier.size(400.dp, 300.dp)) {
                            MutantSurface(MutantBody.Btn, "b237", Modifier.offset(300.dp, 200.dp).size(48.dp)) {}
                        }
                    }
                }
            }
            framesOver(count, 1_000)
            val shown = framesOver(count, 2_000)
            assertTrue(shown >= 14, "on the screen, a tick's frame eight times a second: $shown in 2 s")
        }

    /**
     * A sheet, a drawer and a snackbar slide in by their layers, and no layout runs: the layout callback still comes,
     * and tells the body it shows (read on [BodyView] itself: a body under the window inside a layer is not drawn).
     */
    @Test
    fun `a body a layer slides in from under the window is told it shows`() =
        runComposeUiTest {
            val view = BodyView()
            var shift by mutableFloatStateOf(900f)
            var at: androidx.compose.ui.layout.LayoutCoordinates? = null
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    Box(Modifier.size(360.dp, 100.dp).graphicsLayer { translationY = shift }) {
                        Box(
                            Modifier.size(328.dp, 80.dp).onGloballyPositioned {
                                at = it
                                view.place(it, 64f)
                            },
                        )
                    }
                }
            }
            waitForIdle()
            val laid = checkNotNull(at)
            assertEquals(OFF_WINDOW, laid.standing(64f), "under the 768 dp window")
            val flips = view.flips
            shift = 100f
            waitForIdle()
            assertEquals(SHOWN, checkNotNull(at).standing(64f), "slid in")
            assertTrue(view.flips > flips, "the slide told the body: flips $flips → ${view.flips}")
        }

    @Test
    fun `a body just past the edge, its drips in reach, still ticks`() =
        runComposeUiTest {
            val count = Count()
            // The card's top 40 dp under the box's bottom: inside its 64 dp reach.
            column(count, gap = 340, ScrollState(0)) { 300 }
            framesOver(count, 1_000)
            val near = framesOver(count, 2_000)
            assertTrue(near >= 14, "a body within its reach of the edge ticks: $near in 2 s")
        }

    /** Frames in 2 s of a 48 dp body in a box of 1 024 × 768 dp, the test's window, laid out by [moved]. */
    private fun framesMoved(
        moved: Modifier,
        round: Modifier = Modifier.fillMaxSize(),
    ): Int {
        var frames = 0
        runComposeUiTest {
            val count = Count()
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalMutantFrameProbe provides { _, _, _ -> count.frames++ },
                ) {
                    ProvideMutantClock(remember { MutantClock() }) {
                        // The window's root is as large as what is laid out in it.
                        Box(Modifier.size(1_024.dp, 768.dp)) {
                            Box(round) {
                                MutantSurface(MutantBody.Btn, "b255", moved.size(48.dp)) {}
                            }
                        }
                    }
                }
            }
            framesOver(count, 1_000)
            frames = framesOver(count, 2_000)
        }
        return frames
    }

    @Test
    fun `a body moved anywhere in the window ticks as one at rest`() {
        val rest = framesMoved(Modifier)
        assertTrue(rest >= 14, "at rest: $rest in 2 s")
        val off = LinkedHashMap<String, Int>()
        for (by in listOf(100, 300, 960)) {
            val half = (by / 2).dp
            off["an offset of $by"] = framesMoved(Modifier.offset(by.dp))
            off["two offsets of $by"] = framesMoved(Modifier.offset(half).offset { IntOffset(half.roundToPx(), 0) })
            off["a layer moved $by"] = framesMoved(Modifier.graphicsLayer { translationX = by.toFloat() })
        }
        assertTrue(off.values.all { it >= rest - 1 }, "$rest at rest, $off")
    }

    /** Moved out of its own boxes and up to a clip's edge, the drips still in reach: the clip hides the box, not the drips. */
    @Test
    fun `a body moved far and standing just past a clip's edge ticks`() {
        val clip = Modifier.padding(top = 200.dp).size(400.dp).clipToBounds()
        // The body's bottom is 10 dp over the clip's top: its drips hang into it.
        val near = framesMoved(Modifier.offset(200.dp, (-58).dp), clip)
        assertTrue(near >= 14, "drips in the clip: $near in 2 s")
        assertEquals(0, framesMoved(Modifier.offset(200.dp, (-190).dp), clip), "142 dp over the clip")
        // The clip itself moved out of its own box: the box missed is not the one that clips.
        val moved =
            framesMoved(Modifier.offset(0.dp, (-58).dp), Modifier.offset(500.dp, 200.dp).size(300.dp).clipToBounds())
        assertTrue(moved >= 14, "drips in a clip moved far: $moved in 2 s")
    }

    /** Frames in 2 s of a body that is all its window of 1 024 × 768 dp has in it, so the window's root is no larger than it. */
    private fun framesAlone(
        by: Modifier,
        slot: Modifier = Modifier.size(48.dp),
    ): Int {
        var frames = 0
        runComposeUiTest {
            val count = Count()
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalMutantFrameProbe provides { _, _, _ -> count.frames++ },
                ) {
                    ProvideMutantClock(remember { MutantClock() }) {
                        MutantSurface(MutantBody.Btn, "b262", by.then(slot)) {}
                    }
                }
            }
            framesOver(count, 1_000)
            frames = framesOver(count, 2_000)
        }
        return frames
    }

    @Test
    fun `a window's only body ticks wherever it is moved`() {
        val rest = framesAlone(Modifier)
        assertTrue(rest >= 14, "at rest: $rest in 2 s")
        val off = LinkedHashMap<String, Int>()
        for (by in 100..900 step 200) off["$by across"] = framesAlone(Modifier.offset(by.dp))
        for (by in listOf(300, 700)) off["$by down"] = framesAlone(Modifier.offset(0.dp, by.dp))
        assertTrue(off.values.all { it >= rest - 1 }, "$rest at rest, $off")
    }

    @Test
    fun `a window's only body draws nothing once out of the window`() {
        for ((x, y) in listOf(1_200 to 0, -200 to 0, 0 to 940, 0 to -200)) {
            assertEquals(0, framesAlone(Modifier.offset(x.dp, y.dp)), "moved $x, $y")
        }
        // Its box is out, its drips in reach.
        val near = framesAlone(Modifier.offset(0.dp, (-58).dp))
        assertTrue(near >= 14, "10 dp over the window: $near in 2 s")
    }

    /** The window alone grows to it: nothing in it is laid out anew, so its draw hears of the window's size itself. */
    @Test
    fun `a window's only body ticks again once the window grows to it`() =
        runComposeUiTest {
            val count = Count()
            var size by mutableStateOf(IntSize(400, 300))
            val window =
                object : WindowInfo {
                    override val isWindowFocused = true
                    override val containerSize get() = size
                }
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalWindowInfo provides window,
                    LocalMutantFrameProbe provides { _, _, _ -> count.frames++ },
                ) {
                    ProvideMutantClock(remember { MutantClock() }) {
                        MutantSurface(MutantBody.Btn, "b262", Modifier.offset(700.dp).size(48.dp)) {}
                    }
                }
            }
            framesOver(count, 1_000)
            assertEquals(0, framesOver(count, 2_000), "700 dp across a window of 400")
            size = IntSize(1_000, 300)
            framesOver(count, 250)
            val grown = framesOver(count, 2_000)
            assertTrue(grown >= 14, "once the window reaches it: $grown in 2 s")
        }

    @Test
    fun `slid by its layer into the window, out of a small root, it is told once`() =
        runComposeUiTest {
            val view = BodyView { IntSize(1_024, 768) }
            var shift by mutableFloatStateOf(1_300f)
            var at: LayoutCoordinates? = null
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    Box(
                        Modifier.graphicsLayer { translationX = shift }.size(48.dp).onGloballyPositioned {
                            at = it
                            view.place(it, 64f)
                        },
                    )
                }
            }
            waitForIdle()
            assertEquals(OFF_WINDOW, view.whereNow(at, 64f))
            val flips = view.flips
            for (x in listOf(700f, 600f, 500f)) {
                shift = x
                waitForIdle()
            }
            assertEquals(1, view.flips - flips)
        }

    /** B-86: what a tall body's image covers goes by the window too, or the body moved out of a small root has none there. */
    @Test
    fun `the window round a small root is told in the body's own pixels`() =
        runComposeUiTest {
            var at: LayoutCoordinates? = null
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    Box(Modifier.offset(500.dp, 100.dp).size(60.dp).onGloballyPositioned { at = it })
                }
            }
            waitForIdle()
            val body = checkNotNull(at)
            assertEquals(Rect(-500f, -100f, 524f, 668f), windowIn(body, IntSize(1_024, 768)))
            // A root larger than its window, as in a list of another toolkit's: all of it, as before.
            assertEquals(Rect(-500f, -100f, -440f, -40f), windowIn(body, IntSize(10, 10)))
        }
}
