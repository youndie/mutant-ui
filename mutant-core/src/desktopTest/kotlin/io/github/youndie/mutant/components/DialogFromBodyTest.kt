package io.github.youndie.mutant.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.surface.MorphLook
import io.github.youndie.mutant.surface.MorphStage
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantMorphKey
import io.github.youndie.mutant.surface.Shown
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-274: a dialog runs out of the body on the screen that opened it, and back into it. */
@OptIn(ExperimentalTestApi::class)
class DialogFromBodyTest {
    private var open by mutableStateOf(false)
    private var there by mutableStateOf(true)
    private var enabled by mutableStateOf(true)

    /** A button 40 dp high at (24, 180) of a stage of 320 × 240, and the dialog in the stage's middle. */
    private fun stage(
        look: MorphLook = MorphLook(),
        from: Any? = "erase",
        test: (MorphStage, Shown) -> Unit,
    ) {
        open = false
        there = true
        enabled = true
        MorphStage(MutantClock(startMs = 5_000.0).also { it.paused = look.reduceMotion }, look) {
            Box(Modifier.fillMaxSize().background(MutantTheme.colors.background)) {
                MutantMorphGroup(Modifier.padding(start = 24.dp, top = 170.dp)) {
                    if (there) MutantMorphKey("erase") { MutantButton("Стереть", {}, enabled = enabled, key = "open") }
                }
                MutantDialog(open, "Стереть запись?", {}, key = "dlg", from = from) {
                    MutantDialogAction("Да", {}, key = "yes")
                }
            }
        }.use { s ->
            s.frames(8)
            test(s, s.settled())
        }
    }

    /** The acid of the button, by which it is told where it is: its lowest and its highest row. */
    private fun Shown.acid(): IntRange? {
        val rows =
            (0 until MorphStage.TALL).filter { y -> (0 until MorphStage.WIDE).count { this[it, y] == ACID } > 40 }
        return if (rows.isEmpty()) null else rows.first()..rows.last()
    }

    @Test
    fun `the window leaves the button's place in its first frame and nothing is left there`() {
        for (browser in listOf(false, true)) {
            stage(MorphLook(browser)) { s, rest ->
                val at = checkNotNull(rest.acid())
                open = true
                val film = List(45) { s.settled() }
                val first = checkNotNull(film.first().acid())
                assertTrue(abs(first.first - at.first) <= 14 && abs(first.last - at.last) <= 6, "$at, then $first")
                // Half-way it is higher than it was, and the button is not under it.
                val half = checkNotNull(film[8].acid())
                assertTrue(half.first < at.first - 20, "$at, half-way $half")
                // The words come at the end of the way, on the window's own fill.
                assertEquals(null, film[23].acid(), "the pour is over with the way")
                assertEquals(null, film.last().acid(), "the button is not seen beside the dialog")
                // Nor through the scrim: under the window the page has no green left.
                val end = film.last()
                val green =
                    (215 until MorphStage.TALL).sumOf { y ->
                        (0 until MorphStage.WIDE).count { x ->
                            val p = end[x, y]
                            (p shr 8 and 255) > (p and 255) + 30
                        }
                    }
                assertEquals(0, green, "the button is seen through the scrim")
            }
        }
    }

    @Test
    fun `closed, it runs back over the scrim and the button is as it was`() =
        stage { s, rest ->
            val at = checkNotNull(rest.acid())
            open = true
            s.frames(60)
            val stood = s.settled()
            open = false
            val film = List(60) { s.settled() }
            // The window draws no mosaic, and none of it shows as it leaves.
            val top = (0 until MorphStage.TALL).first { stood[200, it] == stood[200, MorphStage.TALL / 2] }
            assertEquals(0, film.first().differs(stood, 60..250, top + 2..top + 8), "the window's edge as it leaves")
            // Under a scrim still half dark the acid is not the acid any more: it is drawn over it.
            val way = checkNotNull(film[8].acid())
            assertTrue(way.first < at.first - 5, "$at, on its way $way")
            val last = checkNotNull(film.last().acid())
            assertTrue(abs(last.first - at.first) <= 3 && abs(last.last - at.last) <= 6, "$at, then $last")
        }

    @Test
    fun `turned back half-way it goes on from where it is, each way`() =
        stage { s, _ ->
            var was: IntRange? = null

            fun go(
                to: Boolean,
                frames: Int,
            ) {
                open = to
                repeat(frames) {
                    val now = checkNotNull(s.settled().acid()) { "$to, frame $it" }
                    was?.let { w ->
                        assertTrue(now.last - w.last in -FASTEST..FASTEST, "$to, frame $it: $w, then $now")
                    }
                    was = now
                }
            }
            go(true, 6)
            go(false, 5)
            go(true, 5)
            go(false, 30)
        }

    @Test
    fun `turned back after the screen was long held, it is home in time`() =
        stage { s, rest ->
            val at = checkNotNull(rest.acid())
            // The dialog's clock is a second ahead of the screen's by now.
            open = true
            s.frames(60)
            open = false
            s.frames(6)
            open = true
            s.frames(5)
            open = false
            s.frames(24)
            val home = checkNotNull(s.settled().acid())
            assertTrue(abs(home.first - at.first) <= 3 && abs(home.last - at.last) <= 6, "$at, then $home")
        }

    @Test
    fun `with no body of the key, or one with no slime, it tunes in as without one`() {
        fun film(
            from: Any?,
            set: () -> Unit,
        ): List<Shown> {
            var out = emptyList<Shown>()
            stage(from = from) { s, _ ->
                set()
                s.frames(4)
                open = true
                val come = List(30) { s.settled() }
                open = false
                out = come + List(30) { s.settled() }
            }
            return out
        }
        for (set in listOf({ there = false }, { enabled = false })) {
            val own = film(null, set)
            val asked = film("erase", set)
            for ((i, p) in own.withIndex()) {
                assertEquals(
                    0,
                    p.differs(asked[i]),
                    "there $there, enabled $enabled, frame $i",
                )
            }
        }
    }

    @Test
    fun `where the body has gone meanwhile the window steps out by itself`() {
        /** How far each picture of its way out is from the window as it stood, in its middle. */
        fun exit(
            from: Any?,
            go: () -> Unit,
        ): List<Int> {
            var out = emptyList<Int>()
            stage(from = from) { s, _ ->
                open = true
                s.frames(60)
                val stood = s.settled()
                go()
                open = false
                out = List(45) { s.settled() }.map { it.differs(stood, 60..250, 80..160) }
            }
            // It may hear of it a frame late, and stands whole till then.
            return out.distinct() - 0
        }
        for (go in listOf({ there = false }, { enabled = false })) {
            val own = exit(null, go)
            assertTrue(own.size == 2 && own[0] < own[1], "a mosaic, then nothing: $own")
            assertEquals(own, exit("erase", go), "there $there, enabled $enabled")
        }
    }

    @Test
    fun `opened again while the body it goes back into is gone, the window shows`() {
        for (go in listOf({ there = false }, { enabled = false })) {
            stage { s, _ ->
                open = true
                s.frames(60)
                val stood = s.settled()
                open = false
                s.frames(5)
                go()
                s.frames(3)
                open = true
                s.frames(60)
                val top = (0 until MorphStage.TALL).first { stood[200, it] == stood[200, MorphStage.TALL / 2] }
                val end = s.settled()
                assertEquals(0, end.differs(stood, 60..250, top + 2..top + 8), "there $there, enabled $enabled")
            }
        }
    }

    @Test
    fun `under reduce motion one stands for the other at once`() =
        stage(MorphLook(reduceMotion = true)) { s, rest ->
            open = true
            s.frames(2)
            assertEquals(null, s.settled().acid())
            open = false
            s.frames(2)
            assertEquals(0, s.settled().differs(rest))
        }

    @Test
    fun `focus and the clicks are as without it, and the screen goes on as it begins to close`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            var clicks = 0
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    MutantTheme {
                        val opener = remember { FocusRequester() }
                        Box(Modifier.fillMaxSize()) {
                            MutantMorphGroup(Modifier.offset(24.dp, 170.dp)) {
                                MutantMorphKey("erase") {
                                    MutantButton(
                                        "Стереть",
                                        {
                                            clicks++
                                            open = true
                                        },
                                        Modifier.testTag("open").focusRequester(opener),
                                    )
                                }
                            }
                            MutantDialog(open, "Стереть?", { open = false }, returnFocusTo = opener, from = "erase") {
                                MutantDialogAction("Да", { open = false })
                            }
                        }
                    }
                }
            }
            mainClock.advanceTimeBy(100)
            repeat(2) {
                val at = onNodeWithTag("open").fetchSemanticsNode().boundsInRoot
                onNodeWithTag("open").performClick()
                mainClock.advanceTimeBy(700)
                assertTrue(open)
                assertEquals(at, onNodeWithTag("open").fetchSemanticsNode().boundsInRoot, "it keeps its place")
                onNode(hasText("Да") and hasClickAction()).performClick()
                mainClock.advanceTimeByFrame()
                assertTrue(!open)
                mainClock.advanceTimeBy(700)
                onNodeWithText("Стереть?").assertDoesNotExist()
                onNodeWithTag("open").assertIsFocused()
            }
            assertEquals(2, clicks)
        }

    private companion object {
        const val ACID = 0xffb6ff1a.toInt()

        /** The most the acid's foot goes in a frame, px: with the drips it draws up. */
        const val FASTEST = 9
    }
}
