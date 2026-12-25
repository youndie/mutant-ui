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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import io.github.youndie.mutant.tokens.MutantMotion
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
        var wide by mutableStateOf(false)

        /** [ms] of clock in whole frames, real time between them for the builds ahead. */
        fun run(ms: Int) =
            repeat(ms / FRAME_MS) {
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
                    LocalMutantDrawnTimeProbe provides { _, t, now -> drawn += Drawn(clock.nowMs, t, now) },
                ) {
                    ProvideMutantClock(clock) {
                        Box(Modifier.size(240.dp, 140.dp)) {
                            Column(Modifier.verticalScroll(stage.scroll)) {
                                MutantSurface(
                                    MutantBody.Card,
                                    "card/b220",
                                    Modifier.padding(30.dp).size(160.dp, 60.dp),
                                    interactionSource = stage.source,
                                ) {
                                    Box {
                                        Box(Modifier.mutantCleanZone().size(if (stage.wide) 90.dp else 40.dp, 20.dp))
                                    }
                                }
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
            assertTrue(
                b.time >= a.time,
                "$what: at ${b.now} ms the body draws its frame of ${b.time}, after that of ${a.time}",
            )
        }
    }

    @Test
    fun `a press at any phase of the two ticks steps nothing back`() {
        // A rest tick is 125 ms and a hot one 83.3: a press in the 42 ms of every 250 where the hot tick is the earlier one
        // used to step back to it. Two presses' worth of phases, a frame apart, in one run.
        for (browser in listOf(true, false)) {
            var earlier = 0
            val all =
                drawn(browser) {
                    repeat(16) {
                        if (clock.hotTimeMs() < clock.restTimeMs()) earlier++
                        val p = PressInteraction.Press(Offset(80f, 30f))
                        emit(p)
                        run(32)
                        emit(PressInteraction.Release(p))
                        // Cooled from under a tenth of the heat, then at rest to a phase one frame on from the last.
                        run(250 + 16 - 32 + 250)
                    }
                }
            assertTrue(earlier > 0, "no press fell where the hot tick is the earlier one")
            assertOnlyForward(all, "presses at every phase, browser $browser")
        }
    }

    @Test
    fun `a body pressed for a second and let go cools into a later frame, none built for it in the browser`() {
        for (browser in listOf(true, false)) {
            for (phase in listOf(0, 64, 128)) {
                var cooledAt = 0.0
                val all =
                    drawn(browser) {
                        val p = PressInteraction.Press(Offset(80f, 30f))
                        emit(p)
                        run(1_000 + phase)
                        emit(PressInteraction.Release(p))
                        // The release is seen within two frames of being let go.
                        cooledAt = clock.nowMs + MutantMotion.BOIL_OVER_OUT_MS + 32
                        run(1_000)
                    }
                assertOnlyForward(all, "a press let go at phase $phase, browser $browser")
                val end = all.last()
                assertTrue(end.now - end.time < 260, "at rest the body keeps up: ${end.time} at ${end.now}")
                if (browser) {
                    val cooled = all.filter { it.now >= cooledAt }
                    assertTrue(cooled.size >= 3, "resting frames seen at phase $phase: ${cooled.size}")
                    assertEquals(0, cooled.count { it.builtNow }, "resting frames built in the frame at phase $phase")
                }
            }
        }
    }

    @Test
    fun `a body that has just cooled is built anew and never steps back`() {
        // Cooled, it goes on with its last hot frame, which may be of a later time than the resting tick: so does the
        // instance its wider words bring (B-251). They come at every frame about the end of the heat.
        // A scene of its own for every four (B-270): sixteen in one ran past the minute a test body has, on a slow machine. Each
        // stands first for as long as those before it took, but for whole turns of the frames and both ticks together.
        fun cooling(n: Int) = MutantMotion.BOIL_OVER_OUT_MS.toInt() - 48 + 16 * (n % 8)

        fun after(n: Int) = 400 + 16 * n
        for (browser in listOf(true, false)) {
            for (from in 0 until 16 step 4) {
                val all =
                    drawn(browser) {
                        val before =
                            (0 until from).sumOf { HELD_MS / FRAME_MS + cooling(it) / FRAME_MS + after(it) / FRAME_MS }
                        run(before * FRAME_MS % TURN_MS)
                        for (n in from until from + 4) {
                            val p = PressInteraction.Press(Offset(80f, 30f))
                            emit(p)
                            run(HELD_MS)
                            emit(PressInteraction.Release(p))
                            run(cooling(n))
                            wide = !wide
                            run(after(n))
                        }
                    }
                assertOnlyForward(all, "wider words as it cools, from the press $from, browser $browser")
            }
        }
    }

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

    private companion object {
        const val FRAME_MS = 16

        /** How long a press is held. */
        const val HELD_MS = 32

        /** The shortest in which frames of 16 ms, rest ticks of 125 and hot ones of 83.3 all come round. */
        const val TURN_MS = 2_000
    }
}
