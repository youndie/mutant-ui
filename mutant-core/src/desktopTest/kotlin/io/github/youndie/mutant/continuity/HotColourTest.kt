package io.github.youndie.mutant.continuity

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.LocalMutantClock
import io.github.youndie.mutant.components.MutantCard
import io.github.youndie.mutant.components.MutantCardTitle
import io.github.youndie.mutant.surface.LocalMutantDrawnTimeProbe
import io.github.youndie.mutant.theme.LocalMutantSteppedMotion
import io.github.youndie.mutant.tokens.MutantMotion
import io.github.youndie.mutant.tokens.MutantPalettes
import kotlin.math.abs
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-241: a pressed card's fill moves on every frame while its heat does, by no more than the heat's curve gives, while
 * its shape is built on the hot tick alone.
 */
class HotColourTest {
    private class Frame(
        val ms: Double,
        val fill: Int,
        /** The frames of the body built for it. */
        val built: Int,
        /** Whether the boil's flicker, which steps while the body is held, may have stepped in it. */
        val flickered: Boolean,
    )

    private fun press(
        take: Take,
        release: Int,
        stepped: Boolean = false,
    ): List<Frame> {
        val frames = ArrayList<Frame>()
        var built = 0
        var phase = 0L
        var now = { 0.0 }
        val card =
            Movement(
                "card pressed",
                null,
                listOf("MutantCard"),
                ms = release + 700,
                pace = 0.0,
                hand = { ms, frame ->
                    if (frame == 0) down(Offset(150f, 60f))
                    if (ms >= release) up()
                },
            ) {
                val clock = LocalMutantClock.current
                now = { clock.hotTimeMs() }
                CompositionLocalProvider(
                    LocalMutantDrawnTimeProbe provides { _, _, builtNow -> if (builtNow) built++ },
                    LocalMutantSteppedMotion provides stepped,
                    // As a mouse's press leaves it in a window. The test's scene stays with the keyboard, and the card
                    // pressed would show its focus and calm for it as well (B-243).
                    LocalInputModeManager provides ByHand,
                ) {
                    MutantCard(Modifier.size(280.dp, 90.dp), onClick = {}) { MutantCardTitle("Кассета 07") }
                }
            }
        film(card, take) { shot ->
            val was = phase
            phase = floor(now() / 333).toLong()
            frames += Frame(shot.ms, fillOf(shot.px), built, phase != was && shot.ms <= release + shot.moved)
            built = 0
        }
        return frames
    }

    private object ByHand : InputModeManager {
        override val inputMode = InputMode.Touch

        @ExperimentalComposeUiApi
        override fun requestInputMode(inputMode: InputMode) = false
    }

    /** The colour most pixels inside the card have: its fill, whatever is drawn over it. */
    private fun fillOf(px: IntArray): Int {
        val count = HashMap<Int, Int>()
        for (y in 24 until 96) for (x in 30 until 280) count.merge(px[y * WIDE + x], 1, Int::plus)
        return count.maxBy { it.value }.key
    }

    private fun channels(px: Int) = listOf(px and 255, (px shr 8) and 255, (px shr 16) and 255)

    private fun off(
        a: Int,
        b: Int,
    ) = channels(a).zip(channels(b)) { x, y -> abs(x - y) }.max()

    private val takes = listOf(60, 120).flatMap { hz -> listOf(false, true).map { Take(hz, it) } }

    /** Lets go with the flicker dark, and with it lit. */
    private val releases = listOf(500, 800)

    @Test
    fun `a pressed fill moves on every frame and never further than its heat`() {
        val wrong = ArrayList<String>()
        for (take in takes) {
            for (release in releases) {
                val f = press(take, release)
                val step = 1000.0 / take.hz
                val bare = f.first().fill
                val way = off(bare, MutantPalettes.Efir.amber.toArgb())
                for (i in 1 until f.size) {
                    val ms = f[i].ms
                    val over = if (ms <= release) MutantMotion.BOIL_OVER_IN_MS else MutantMotion.BOIL_OVER_OUT_MS
                    val moved = off(f[i - 1].fill, f[i].fill)
                    // The amber is whole from heat 1 / 1.15; the two frames beside an end may be on either side of it.
                    val rises = ms > 2 * step && ms < MutantMotion.BOIL_OVER_IN_MS / 1.15 - step
                    val falls =
                        ms > release + MutantMotion.BOIL_OVER_OUT_MS * (1 - 1 / 1.15) + 3 * step &&
                            ms < release + MutantMotion.BOIL_OVER_OUT_MS - step
                    if ((rises || falls) && moved == 0) wrong += "$take, let go at $release: ${ms.toInt()} ms stands"
                    val most = step / over * (1.15 * way + .2 / .25 * 255) + 2
                    if (!f[i].flickered && moved > most) {
                        wrong += "$take, let go at $release: ${ms.toInt()} ms steps by $moved, ${most.toInt()} at most"
                    }
                }
                assertEquals(bare, f.last().fill, "$take, let go at $release: not cooled")
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} wrong:\n" + wrong.joinToString("\n"))
    }

    @Test
    fun `the first colour is in the frame after the press`() {
        for (take in takes) {
            val f = press(take, 500)
            val first = f.indexOfFirst { it.fill != f.first().fill }
            // Frame 1 is the one the press comes in.
            assertTrue(first in 1..2, "$take: coloured first in frame $first")
        }
    }

    @Test
    fun `the shape is built on the hot tick alone`() {
        for (take in takes) {
            val smooth = press(take, 500)
            val stepped = press(take, 500, stepped = true)
            println("B-241 $take: ${smooth.sumOf { it.built }} built, ${stepped.sumOf { it.built }} stepped")
            assertEquals(stepped.map { it.built }, smooth.map { it.built }, "$take")
        }
    }

    @Test
    fun `stepped, the colour keeps the hot tick`() {
        for (take in takes) {
            val f = press(take, 500, stepped = true)
            val turns = (1 until f.size).count { f[it].fill != f[it - 1].fill }
            val ticks = (f.last().ms / (1000.0 / 12)).toInt() + 3
            assertTrue(turns in 3..ticks, "$take: $turns colours over $ticks ticks")
        }
    }
}
