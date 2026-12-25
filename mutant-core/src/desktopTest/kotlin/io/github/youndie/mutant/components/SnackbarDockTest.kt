package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.MorphLook
import io.github.youndie.mutant.surface.MorphStage
import io.github.youndie.mutant.surface.Shown
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-272: a snackbar that comes under a FAB lifts it, stands grown together with it, and lets it down as it goes. */
@OptIn(ExperimentalTestApi::class)
class SnackbarDockTest {
    private var shown by mutableStateOf(false)
    private var message by mutableStateOf("В очереди")
    private var there by mutableStateOf(true)
    private var hidden = 0
    private var added = 0

    /** The dock at the foot of a screen of 300 × 300 px at a density of [px] to a dp. */
    private fun dock(
        reduceMotion: Boolean = false,
        to: LayoutDirection = LayoutDirection.Ltr,
        px: Float = 1f,
        inset: Int = 0,
        test: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(px), LocalLayoutDirection provides to) {
                MutantTheme(reduceMotion = reduceMotion) {
                    Box(Modifier.size(300.dp), contentAlignment = Alignment.BottomStart) {
                        MutantSnackbarDock(
                            { MutantFab(MutantIcons.Add, "Добавить", { added++ }, Modifier.testTag("fab")) },
                            Modifier.testTag("dock"),
                            WindowInsets(bottom = inset),
                        ) {
                            if (there) {
                                MutantSnackbar(
                                    message,
                                    Modifier.testTag("snack"),
                                    shown,
                                    "ОТМЕНА",
                                    { shown = false },
                                    { hidden++ },
                                )
                            }
                        }
                    }
                }
            }
        }
        mainClock.advanceTimeBy(100)
        test()
    }

    private fun ComposeUiTest.at(tag: String): Rect = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    /** Where the snackbar's top is drawn, by its word, which stands in the middle of its 48 px; its own slot does not ride. */
    private fun ComposeUiTest.barTop(): Float =
        onNodeWithText(message, useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot.center.y - 24

    @Test
    fun `the FAB goes up by the snackbar's height and 8 dp, and nothing beside the dock moves`() {
        for (px in listOf(1f, 2f)) {
            shown = false
            dock(px = px) {
                assertEquals(Rect(228f, 226f, 284f, 282f).times(px), at("fab"), "alone")
                assertEquals(Rect(0f, 226f, 300f, 300f).times(px), at("dock"), "alone")
                shown = true
                mainClock.advanceTimeBy(600)
                assertEquals(Rect(16f, 234f, 284f, 282f).times(px), at("snack"), "shown")
                assertEquals(Rect(228f, 170f, 284f, 226f).times(px), at("fab"), "shown")
                assertEquals(Rect(0f, 226f, 300f, 300f).times(px), at("dock"), "shown")
                onNodeWithTag("fab").performClick()
                assertEquals(1, added.also { added = 0 }, "it answers where it stands")
                onNodeWithText("ОТМЕНА", useUnmergedTree = true).performClick()
                assertTrue(!shown)
                mainClock.advanceTimeBy(600)
                assertEquals(Rect(228f, 226f, 284f, 282f).times(px), at("fab"), "gone")
                assertEquals(1, hidden.also { hidden = 0 })
            }
        }
    }

    private fun Rect.times(k: Float) = Rect(left * k, top * k, right * k, bottom * k)

    @Test
    fun `it stands over the window's insets, and the FAB at the end from right to left too`() =
        dock(to = LayoutDirection.Rtl, inset = 30) {
            assertEquals(Rect(16f, 196f, 72f, 252f), at("fab"))
            assertEquals(300f - 74 - 30, at("dock").top)
        }

    @Test
    fun `on their way, turned back too, they never come nearer than 8 dp and neither leaps`() =
        dock {
            var last = at("fab").top
            var lowest = Float.POSITIVE_INFINITY

            fun go(frames: Int) =
                repeat(frames) {
                    mainClock.advanceTimeByFrame()
                    val fab = at("fab")
                    assertTrue(abs(fab.top - last) <= FASTEST, "$last, then ${fab.top}")
                    last = fab.top
                    lowest = minOf(lowest, barTop() - fab.bottom)
                }
            shown = true
            go(6)
            assertTrue(barTop() > 234 + 4, "the bar is still on its way: ${barTop()}")
            val up = last
            shown = false
            go(4)
            assertTrue(last > up + 4, "it turns back: $up, then $last")
            shown = true
            go(30)
            assertEquals(170f, last)
            assertEquals(8f, lowest, 1f)
            assertEquals(234f, barTop(), 1f)
        }

    @Test
    fun `under reduce motion both are in their places at once`() =
        dock(reduceMotion = true) {
            shown = true
            repeat(2) { mainClock.advanceTimeByFrame() }
            assertEquals(170f, at("fab").top)
            shown = false
            repeat(2) { mainClock.advanceTimeByFrame() }
            assertEquals(226f, at("fab").top)
        }

    /** Whether the page shows across the FAB's width between it and what comes under it. */
    private fun Shown.parted(page: Int): Boolean {
        val empty = (0 until FOOT).map { y -> (244..288).all { this[it, y] == page } }
        return empty.subList(empty.indexOf(false), empty.lastIndexOf(false)).any { it }
    }

    @Test
    fun `they stand as one body, through a new message too, and nothing of it shows under the foot`() {
        for (browser in listOf(false, true)) {
            shown = false
            message = "В очереди"
            MorphStage(MutantClock(startMs = 5_000.0), MorphLook(browser)) {
                Box(
                    Modifier.fillMaxSize().padding(bottom = (MorphStage.TALL - FOOT).dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    MutantSnackbarDock(
                        { MutantFab(MutantIcons.Add, null, {}, key = "fab") },
                        windowInsets = WindowInsets(0),
                    ) {
                        MutantSnackbar(message, visible = shown, key = "snack")
                    }
                }
            }.use { s ->
                val page = s.frames(8)[2, 2]
                val alone = s.settled()

                fun clean(p: Shown) =
                    assertEquals(0, p.differs(alone, ys = FOOT until MorphStage.TALL), "under the foot")
                shown = true
                val film = List(40) { s.settled().also(::clean) }
                assertTrue(film[2].parted(page), "apart as it comes")
                assertTrue(!film.last().parted(page), "joined")
                assertTrue(film[10].words() > 20, "it comes whole, its words with it: ${film[10].words()}")
                // The middle of the FAB's upper half, over the dock's own top.
                assertTrue(
                    film.last()[250, FOOT - 18 - 48 - 8 - 40] and 0xffffff != page and 0xffffff,
                    "nothing is cut over the dock",
                )
                message = "Снято с очереди"
                repeat(10) { assertTrue(!s.settled().parted(page), "a new message, frame $it") }
                shown = false
                repeat(30) { clean(s.settled()) }
            }
        }
    }

    /** The white pixels where the snackbar's message is. */
    private fun Shown.words(): Int =
        (FOOT - 66..FOOT).sumOf { y -> (32..110).count { x -> (0..16 step 8).all { this[x, y] shr it and 255 > 225 } } }

    @Test
    fun `a snackbar taken straight out of the composition lets the FAB down`() =
        dock {
            shown = true
            mainClock.advanceTimeBy(600)
            there = false
            repeat(2) { mainClock.advanceTimeByFrame() }
            assertEquals(226f, at("fab").top)
        }

    private companion object {
        /** Where the dock's foot is on the stage. */
        const val FOOT = 200

        /** The most the FAB goes in 16 ms, px: 56 by the cube's curve in 200 ms. */
        const val FASTEST = 3 * 56 * 16 / 200f + .5f
    }
}
