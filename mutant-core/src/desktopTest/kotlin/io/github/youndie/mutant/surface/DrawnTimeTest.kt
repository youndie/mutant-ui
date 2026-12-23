package io.github.youndie.mutant.surface

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-220: while its clock runs on, a body never draws a frame of an earlier time than its last, whatever heats it, holds it
 * or takes it off the window, in the browser's way of drawing and in the desktop's.
 */
@OptIn(ExperimentalTestApi::class)
class DrawnTimeTest {
    /** One frame drawn: the clock's time, the frame's own, and whether it was built for this draw. */
    private data class Drawn(
        val now: Double,
        val time: Double,
        val builtNow: Boolean,
    )

    private class Stage(
        val test: ComposeUiTest,
        val clock: MutantClock,
        val source: MutableInteractionSource,
        val scroll: ScrollState,
        val drawn: List<Drawn>,
    ) {
        lateinit var scope: CoroutineScope

        /** [ms] of clock in whole frames, real time between them for the builds ahead. */
        fun run(ms: Int) =
            repeat(ms / 16) {
                Thread.sleep(4)
                test.mainClock.advanceTimeByFrame()
            }

        fun emit(i: androidx.compose.foundation.interaction.Interaction) {
            scope.launch { source.emit(i) }
        }
    }

    private fun drawn(
        browser: Boolean,
        act: Stage.() -> Unit,
    ): List<Drawn> {
        val drawn = ArrayList<Drawn>()
        BodyPool.clear()
        runComposeUiTest {
            mainClock.autoAdvance = false
            val clock = MutantClock()
            val stage = Stage(this, clock, MutableInteractionSource(), ScrollState(0), drawn)
            setContent {
                stage.scope = rememberCoroutineScope()
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalMutantFirstFrameWaits provides if (browser) false else null,
                    LocalMutantBodyOnGpu provides browser,
                    LocalMutantBodyAsImage provides !browser,
                    LocalMutantDrawnTimeProbe provides { t, now -> drawn += Drawn(clock.nowMs, t, now) },
                ) {
                    ProvideMutantClock(clock) {
                        Box(Modifier.size(240.dp, 140.dp)) {
                            Column(Modifier.verticalScroll(stage.scroll)) {
                                MutantSurface(
                                    MutantBody.Card,
                                    "card/b220",
                                    Modifier.padding(30.dp).size(160.dp, 60.dp),
                                    interactionSource = stage.source,
                                ) {}
                                Spacer(Modifier.height(2_000.dp))
                            }
                        }
                    }
                }
            }
            stage.run(1_500)
            stage.act()
        }
        return drawn
    }

    private fun assertOnlyForward(
        drawn: List<Drawn>,
        what: String,
    ) {
        assertTrue(drawn.size > 8, "$what: too few frames drawn to tell: ${drawn.size}")
        for ((a, b) in drawn.zipWithNext()) {
            assertTrue(b.time >= a.time, "$what: at ${b.now} ms the body draws its frame of ${b.time}, after that of ${a.time}")
        }
    }

    private fun pressed(browser: Boolean) {
        // The two ticks meet every 250 ms: a press and a release at every phase between.
        for (phase in 0 until 256 step 48) {
            var from = 0
            val all =
                drawn(browser) {
                    run(phase)
                    val p = PressInteraction.Press(Offset(80f, 30f))
                    emit(p)
                    run(1_000 + phase / 2)
                    emit(PressInteraction.Release(p))
                    run(440)
                    from = drawn.size
                    run(800)
                }
            assertOnlyForward(all, "a press at phase $phase, browser $browser")
            // Back at rest, the body is at its tick again, and in the browser no tick is built in the frame.
            val end = all.last()
            assertTrue(end.now - end.time < 260, "at rest the body keeps up: ${end.time} at ${end.now}")
            if (browser) {
                val cooled = all.drop(from).dropWhile { it.builtNow }
                assertEquals(0, cooled.count { it.builtNow }, "ticks built in the frame once cooled, phase $phase")
                assertTrue(cooled.size >= 4, "resting ticks seen at phase $phase: ${cooled.size}")
            }
        }
    }

    @Test
    fun `a pressed and released body never steps back in the browser`() = pressed(browser = true)

    @Test
    fun `a pressed and released body never steps back on the desktop`() = pressed(browser = false)

    @Test
    fun `a hovered and left body never steps back`() {
        for (browser in listOf(true, false)) {
            val all =
                drawn(browser) {
                    val h = HoverInteraction.Enter()
                    emit(h)
                    run(1_040)
                    emit(HoverInteraction.Exit(h))
                    run(1_000)
                }
            assertOnlyForward(all, "a hover, browser $browser")
        }
    }

    @Test
    fun `a body held by a dialog while it is hot never steps back`() {
        for (browser in listOf(true, false)) {
            val all =
                drawn(browser) {
                    val p = PressInteraction.Press(Offset(80f, 30f))
                    emit(p)
                    run(400)
                    test.runOnUiThread { clock.holds++ }
                    emit(PressInteraction.Release(p))
                    run(1_000)
                    test.runOnUiThread { clock.holds-- }
                    run(1_200)
                }
            assertOnlyForward(all, "a dialog's hold, browser $browser")
        }
    }

    @Test
    fun `a body scrolled off the window and back never steps back`() {
        for (browser in listOf(true, false)) {
            val all =
                drawn(browser) {
                    val p = PressInteraction.Press(Offset(80f, 30f))
                    emit(p)
                    run(400)
                    test.runOnUiThread { scroll.dispatchRawDelta(900f) }
                    emit(PressInteraction.Release(p))
                    run(1_000)
                    test.runOnUiThread { scroll.dispatchRawDelta(-900f) }
                    run(1_200)
                }
            assertOnlyForward(all, "off the window, browser $browser")
        }
    }
}
