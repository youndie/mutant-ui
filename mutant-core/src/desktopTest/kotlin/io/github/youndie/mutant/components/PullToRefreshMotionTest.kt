package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-95: the content's offset moves on eased curves of the screen clock, every frame, with no jump between the phases
 * (pull, let go short, let go past the line, refreshing, done, back). Density 1: a dp is a pixel.
 */
@OptIn(ExperimentalTestApi::class)
class PullToRefreshMotionTest {
    /** The steepest a glide of [distance] dp moves in [ms]: the eased-out cubic's slope at its start, 3 / duration. */
    private fun steepest(
        distance: Float,
        ms: Double,
    ): Double = 3.0 * abs(distance) / GLIDE_MS * ms

    private fun ComposeUiTest.screen(reduceMotion: Boolean = false): (Boolean) -> Unit {
        var refreshing by mutableStateOf(false)
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                MutantTheme(reduceMotion = reduceMotion) {
                    Box(Modifier.size(320.dp, 400.dp).testTag("s")) {
                        // A caller refreshing as soon as it is asked, as a screen's state does.
                        MutantPullToRefresh(refreshing, { refreshing = true }) {
                            Column(Modifier.verticalScroll(rememberScrollState()).testTag("list")) {
                                repeat(20) { BasicText("Строка $it", Modifier.size(300.dp, 40.dp)) }
                            }
                        }
                    }
                }
            }
        }
        mainClock.advanceTimeByFrame()
        return { refreshing = it }
    }

    /** The gap the content stands under, dp: the list's top less the 2 dp tear line. */
    private fun ComposeUiTest.gap(): Float = onNodeWithTag("list").fetchSemanticsNode().positionInRoot.y - 2f

    private fun ComposeUiTest.pull(by: Float) {
        onNodeWithTag("list").performTouchInput {
            down(Offset(150f, 60f))
            var left = by
            while (left > 0) {
                moveBy(Offset(0f, minOf(20f, left)))
                left -= 20f
            }
        }
        mainClock.advanceTimeByFrame()
    }

    /** The gap at each of [frames] frames from now. */
    private fun ComposeUiTest.frames(frames: Int): List<Float> =
        List(frames) {
            mainClock.advanceTimeByFrame()
            gap()
        }

    /**
     * Asserts that [gaps], read a frame apart, go from [from] to [to] without a step steeper than the curve allows
     * (plus a pixel of rounding), through at least one frame between, and land.
     */
    private fun assertGlides(
        phase: String,
        from: Float,
        to: Float,
        gaps: List<Float>,
    ) {
        val bound = steepest(to - from, FRAME_MS) + 1
        var last = from
        gaps.forEachIndexed { i, g ->
            assertTrue(
                abs(g - last) <= bound,
                "$phase: frame $i stepped ${g - last} dp (from $last to $g), over $bound",
            )
            last = g
        }
        assertTrue(gaps.any { abs(it - from) > 1 && abs(it - to) > 1 }, "$phase: no frame between $from and $to: $gaps")
        assertEquals(to, gaps.last(), "$phase: landed")
    }

    @Test
    fun `let go short, the list glides back up, every frame within the curve`() =
        runComposeUiTest {
            screen()
            pull(100f)
            val held = gap()
            assertTrue(held in 40f..60f, "held at $held")
            onNodeWithTag("list").performTouchInput { up() }
            assertGlides("back", held, 0f, frames(FRAMES))
        }

    @Test
    fun `let go past the line, it glides to 74, done to 52, then back to 0, every frame within the curve`() =
        runComposeUiTest {
            val set = screen()
            pull(MAX_PULL * 2 + 40f)
            val held = gap()
            assertEquals(MAX_PULL, held, "held at the most")
            onNodeWithTag("list").performTouchInput { up() }
            assertGlides("to the long tongue", held, REFRESH_AT, frames(FRAMES))
            set(false)
            assertGlides("to the pill", REFRESH_AT, DONE_GAP, frames(FRAMES))
            // The pill stands its second from the end of refreshing, then the list goes back up: no frame jumps.
            val rest = frames(((DONE_MS + GLIDE_MS) / FRAME_MS).toInt() + 4)
            val standing = rest.takeWhile { it == DONE_GAP }
            val stood = (FRAMES + standing.size) * FRAME_MS
            assertTrue(stood in DONE_MS - 2 * FRAME_MS..DONE_MS + 2 * FRAME_MS, "the pill stood $stood ms")
            assertGlides("back", DONE_GAP, 0f, rest.drop(standing.size))
        }

    @Test
    fun `after its second the pill goes back up with the list, and no tongue grows in the closing gap`() =
        runComposeUiTest {
            val set = screen()
            set(true)
            mainClock.advanceTimeBy(GLIDE_MS.toLong() * 2)
            set(false)
            // B-105: it is drawn back into the line as the gap closes, its word fading in the first 40 % of the way.
            mainClock.advanceTimeBy(DONE_MS.toLong() + 2 * FRAME_MS.toLong())
            val riding = gap()
            assertTrue(riding > 0f && riding < DONE_GAP, "on the way back: $riding")
            assertTrue(shows("ОБНОВЛЕНО"), "the pill goes back up with the list")
            mainClock.advanceTimeBy(GLIDE_MS.toLong())
            assertEquals(0f, gap())
            assertTrue(!shows("ОБНОВЛЕНО"), "gone once back")
        }

    private fun ComposeUiTest.shows(word: String): Boolean =
        onAllNodes(
            androidx.compose.ui.test
                .hasText(word),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `under reduce motion every move is at once`() =
        runComposeUiTest {
            val set = screen(reduceMotion = true)
            pull(60f)
            onNodeWithTag("list").performTouchInput { up() }
            mainClock.advanceTimeByFrame()
            assertEquals(0f, gap(), "let go short: back at once")
            pull(MAX_PULL * 2 + 40f)
            onNodeWithTag("list").performTouchInput { up() }
            mainClock.advanceTimeByFrame()
            assertEquals(REFRESH_AT, gap(), "let go past the line: at 74 at once")
            set(false)
            mainClock.advanceTimeByFrame()
            assertEquals(DONE_GAP, gap(), "done: at 52 at once")
            mainClock.advanceTimeBy(DONE_MS.toLong() + 2 * FRAME_MS.toLong())
            assertEquals(0f, gap(), "after the pill: back at once")
        }

    @Test
    fun `the glide is continuous over every millisecond, across a change of phase half way`() {
        val glide = PullGlide(0f)
        glide.follow(false, 0.0, 0f, still = false)
        val gaps = mutableListOf<Float>()
        glide.hold(MAX_PULL)
        // Let go at 1000 toward the long tongue; refreshing ends half way, and the pill's gap is taken up from there.
        for (t in 1000..3000) {
            val now = t.toDouble()
            val target = if (t < 1150) REFRESH_AT else DONE_GAP
            glide.toward(target, now, still = false)
            gaps += glide.at(now, still = false)
        }
        val bound = steepest(MAX_PULL - DONE_GAP, 1.0) + 1e-3
        gaps.zipWithNext().forEachIndexed { i, (a, b) ->
            assertTrue(abs(b - a) <= bound, "ms ${1000 + i}: stepped ${b - a} dp, over $bound")
        }
        assertEquals(MAX_PULL, gaps.first())
        assertEquals(DONE_GAP, gaps.last())
    }

    /**
     * What hangs at every ms from the one refreshing ends at: [turn] ms after it, it starts [again], or a finger pulls on
     * from where the content stands.
     */
    private fun hangs(
        turn: Int,
        again: Boolean,
    ): List<Hung> {
        val glide = PullGlide(REFRESH_AT)
        glide.follow(true, 0.0, REFRESH_AT, still = false)
        glide.toward(REFRESH_AT, 0.0, still = false)
        var dragged = Float.NaN
        return (0..turn + 2 * GLIDE_MS.toInt()).map { ms ->
            val now = 1_000.0 + ms
            val refreshing = again && ms >= turn
            if (!again && ms == turn) {
                dragged = glide.at(now, still = false)
                glide.pulled(now, dragged, still = false)
            } else if (!dragged.isNaN()) {
                dragged = (dragged + HAND).coerceAtMost(MAX_PULL)
            }

            fun gap() = if (dragged.isNaN()) glide.at(now, still = false) else dragged
            glide.follow(refreshing, now, gap(), still = false)
            val pill = glide.pill(now, still = false)
            if (dragged.isNaN()) {
                glide
                    .toward(
                        if (refreshing) {
                            REFRESH_AT
                        } else if (pill) {
                            DONE_GAP
                        } else {
                            0f
                        },
                        now,
                        still = false,
                    )
            }
            glide.hung(now, gap(), still = false)
        }
    }

    @Test
    fun `the tongue's word is gone half way to the pill`() {
        for (it in hangs(GLIDE_MS.toInt(), again = true).take(GLIDE_MS.toInt())) {
            assertEquals((1f - 2 * it.pill).coerceAtLeast(0f), it.tongueWord, 1e-6f)
        }
    }

    @Test
    fun `under reduce motion a finger takes the pill for a tongue at once`() =
        runComposeUiTest {
            val refreshing = screen(reduceMotion = true)
            refreshing(true)
            mainClock.advanceTimeByFrame()
            refreshing(false)
            mainClock.advanceTimeBy(200)
            onNodeWithText("ОБНОВЛЕНО", useUnmergedTree = true).assertExists()
            pull(60f)
            mainClock.advanceTimeByFrame()
            onNodeWithText("ОБНОВЛЕНО", useUnmergedTree = true).assertDoesNotExist()
        }

    @Test
    fun `turned at any moment of the pill, what hangs goes on from there`() {
        // Twice the slope of the ease: it goes to what glides too.
        val bound = 2 * steepest(1f, 1.0) + 1e-3
        for (again in listOf(true, false)) {
            for (turn in 1..(DONE_MS + GLIDE_MS).toInt() - 10 step 7) {
                val seen = hangs(turn, again)
                seen.zipWithNext().forEachIndexed { ms, (a, b) ->
                    val steps =
                        listOf(
                            b.pill * b.scale - a.pill * a.scale,
                            (b.tongueWord - a.tongueWord) / 2,
                            // The word's own 40 % of the way up is steeper still.
                            if (a.whole < 1f && b.whole < 1f && a.pill == 1f &&
                                b.pill == 1f
                            ) {
                                0f
                            } else {
                                (b.pillWord - a.pillWord) / 2
                            },
                            // Under a hundredth of its size nothing shows, and so hangs nowhere.
                            if (minOf(a.scale, b.scale) < .01f) {
                                0f
                            } else {
                                (b.top(2, DONE_GAP.toInt(), 1f) - a.top(2, DONE_GAP.toInt(), 1f)) / TALL /
                                    2
                            },
                            (b.size(PILL, TALL).width - a.size(PILL, TALL).width) / WIDEST,
                            (b.size(PILL, TALL).height - a.size(PILL, TALL).height) / TALL,
                        )
                    assertTrue(steps.all { abs(it) <= bound }, "again $again at $turn, ms $ms: $steps, $a, then $b")
                }
                assertTrue(
                    seen.all { it.tongueWord == 0f || it.pillWord == 0f },
                    "again $again at $turn: one word at a time",
                )
                assertEquals(0f, seen.last().pill, "again $again at $turn: a tongue in the end")
                assertEquals(if (again) 1f else 0f, seen.last().word, "again $again at $turn: its word")
            }
        }
    }

    /** How much of the tongue's word shows, [hz] frames a second, from refreshing begun with the content at [gap] on. */
    private fun wordFrom(
        gap: Float,
        hz: Int,
    ): List<Float> {
        val glide = PullGlide(0f)
        glide.follow(false, 0.0, 0f, still = false)
        glide.hold(gap)
        val step = 1000.0 / hz
        return List((GLIDE_MS / step).toInt() + 3) { i ->
            val now = 1_000.0 + i * step
            glide.follow(true, now, glide.at(now, still = false), still = false)
            glide.toward(REFRESH_AT, now, still = false)
            glide.hung(now, glide.at(now, still = false), still = false).tongueWord
        }
    }

    @Test
    fun `refreshing begun, the tongue's word comes in no faster than its ease`() {
        // By code, with the list at its top or on its way back to it, and by a finger let go past the line.
        for (gap in listOf(0f, 10f, 20f, 40f, 60f, REFRESH_AT, 90f, MAX_PULL)) {
            for (hz in listOf(60, 120)) {
                val seen = wordFrom(gap, hz)
                assertEquals(0f, seen.first(), "from $gap at $hz Hz")
                assertEquals(1f, seen.last(), "from $gap at $hz Hz")
                val steps = seen.zipWithNext { a, b -> b - a }
                val bound = steepest(1f, 1000.0 / hz) + 1e-3
                assertTrue(steps.all { it in 0.0..bound }, "from $gap at $hz Hz, over $bound: $steps")
            }
        }
    }

    @Test
    fun `a word that is not all there goes from as much of it as there was`() {
        val glide = PullGlide(MAX_PULL)
        glide.follow(false, 0.0, MAX_PULL, still = false)
        glide.follow(true, 1_000.0, MAX_PULL, still = false)
        val was = glide.hung(1_050.0, MAX_PULL, still = false).tongueWord
        assertTrue(was > .2f && was < .8f, "on its way: $was")
        glide.follow(false, 1_050.0, MAX_PULL, still = false)
        assertEquals(was, glide.hung(1_050.0, MAX_PULL, still = false).tongueWord)
    }

    @Test
    fun `begun under the pause, the word is there at once and does not come in after it`() {
        val glide = PullGlide(0f)
        glide.follow(false, 0.0, 0f, still = true)
        glide.follow(true, 1_000.0, 0f, still = true)
        assertEquals(1f, glide.hung(1_000.0, REFRESH_AT, still = true).tongueWord)
        assertEquals(1f, glide.hung(1_016.0, REFRESH_AT, still = false).tongueWord)
    }

    /** How dark the darkest of the tongue's middle is beside its lightest, 0 with no word on it. */
    private fun ComposeUiTest.wordShows(): Double {
        val m = onNodeWithTag("s").captureToImage().toPixelMap()
        val seen = (120 until 200).flatMap { x -> (12 until 22).map { y -> m[x, y].luminance() } }
        return 1.0 - seen.min() / seen.max()
    }

    @Test
    fun `a tongue no longer than the short one has no word`() {
        assertEquals(0f, hung(40f, refreshing = true).tongueWord)
        assertEquals(.5f, hung((40f + REFRESH_AT) / 2, refreshing = true).tongueWord)
        assertEquals(1f, hung(REFRESH_AT, refreshing = true).tongueWord)
    }

    /**
     * Frames of the word from refreshing begun on: how much of it shows in each, which is no frame's jump, and in the end is all.
     * One word, at its own size, is there from the first of them that has the tongue.
     */
    private fun ComposeUiTest.wordComes(
        how: String,
        readFrom: Float,
    ) {
        val sizes = HashSet<IntSize>()
        val seen =
            List(2 * FRAMES) {
                mainClock.advanceTimeByFrame()
                val nodes = onAllNodes(hasText("ОБНОВЛЯЕМ"), useUnmergedTree = true).fetchSemanticsNodes()
                assertTrue(nodes.size <= 1, "$how, frame $it: the word is drawn ${nodes.size} times")
                sizes += nodes.map { word -> word.size }
                if (gap() >= readFrom) wordShows() else Double.NaN
            }.filterNot { it.isNaN() }
        val steps = seen.zipWithNext { a, b -> b - a }
        assertTrue(steps.all { abs(it) <= steepest(1f, FRAME_MS) + .05 }, "$how: $seen")
        assertTrue(seen.takeLast(FRAMES).all { it > .9 }, "$how, there to stay: $seen")
        assertEquals(1, sizes.size, "$how, the word's sizes: $sizes")
    }

    @Test
    fun `let go past the line, the word comes in over the frames and stays`() {
        // At the line itself nothing glides: the word alone moves.
        for (held in listOf(MAX_PULL, REFRESH_AT)) {
            runComposeUiTest {
                screen()
                pull(2 * held + SLOP)
                assertEquals(held, gap())
                mainClock.advanceTimeBy(500)
                val bare = wordShows()
                assertTrue(bare < .4, "no word under the finger: $bare")
                onNodeWithTag("list").performTouchInput { up() }
                mainClock.advanceTimeByFrame()
                assertTrue(wordShows() - bare <= steepest(1f, FRAME_MS) + .05, "held at $held: ${wordShows()} at once")
                wordComes("held at $held", REFRESH_AT)
            }
        }
    }

    @Test
    fun `refreshing by code, the word comes in over the frames and stays`() =
        runComposeUiTest {
            val refreshing = screen()
            refreshing(true)
            // The tongue is there to be read once it is all but the long one.
            wordComes("by code", REFRESH_AT - 2)
        }

    @Test
    fun `the glide eases out, landing at rest`() {
        val glide = PullGlide(0f)
        glide.toward(REFRESH_AT, 0.0, still = false)
        // The eased-out cubic: seven eighths of the way at half time, and its last frame moves under a twentieth of a dp.
        assertEquals(REFRESH_AT * .875f, glide.at(GLIDE_MS / 2, still = false), 1e-3f)
        val lastFrame = glide.at(GLIDE_MS, still = false) - glide.at(GLIDE_MS - FRAME_MS, still = false)
        assertTrue(lastFrame < .05f, "the last frame moved $lastFrame dp")
    }

    @Test
    fun `the tongue grows out of nothing from 16 dp, with no step of its size`() {
        assertEquals(0f, tongueSize(SHOWN_FROM, 34f).width, "nothing at 16 dp")
        assertEquals(0f, tongueSize(SHOWN_FROM, 34f).height, "nothing at 16 dp")
        var last = tongueSize(0f, 34f)
        var gap = 0f
        while (gap <= MAX_PULL) {
            val s = tongueSize(gap, 34f)
            // The steepest the page's sizes allow over 0.01 dp: the short tongue's 64 dp grown over 24 dp.
            assertTrue(abs(s.width - last.width) <= .03f, "width at $gap: ${last.width} to ${s.width}")
            assertTrue(abs(s.height - last.height) <= .03f, "height at $gap: ${last.height} to ${s.height}")
            last = s
            gap += .01f
        }
    }

    private companion object {
        const val FRAME_MS = 16.0

        /** A finger's pull, dp of the gap a ms; the pill's width with the label of the page, the long tongue's size. */
        const val HAND = .2f

        /** What a finger moves before it pulls, px. */
        const val SLOP = 18f
        const val PILL = 102f
        const val WIDEST = 124f
        const val TALL = 34f
        val FRAMES = (GLIDE_MS / FRAME_MS).toInt() + 3
    }
}
