package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-288: a body that comes while a keyframe loss runs, or goes to another place, is drawn whole; it was an icon alone, its body in
 * no picture of the band's.
 */
@OptIn(ExperimentalTestApi::class)
class KeyframeLossComersTest {
    /** The pixels off a screen with no loss inside the box at ([X], [Y]), at each step of the loss after [content] changed in it. */
    private fun off(content: @Composable (on: Boolean) -> Unit): List<Int> {
        val losses = ArrayList<Boolean>()

        fun shots(host: Boolean): List<IntArray> {
            val shots = ArrayList<IntArray>()
            runComposeUiTest {
                mainClock.autoAdvance = false
                var on by mutableStateOf(false)
                var running = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f), LocalMutantTickWaits provides true) {
                        MutantTheme(reduceMotion = false) {
                            ProvideMutantClock(MutantClock()) {
                                val m = Modifier.size(250.dp, 212.dp).testTag("s")
                                val page = @Composable {
                                    Box(Modifier.fillMaxSize()) {
                                        MutantSurface(
                                            MutantBody.Btn,
                                            "stays",
                                            Modifier.offset(10.dp, 150.dp).size(60.dp, 40.dp),
                                        ) {}
                                        content(on)
                                    }
                                }
                                if (host) {
                                    KeyframeLossBody(
                                        m,
                                        MutantTheme.colors.page,
                                        null,
                                        { page() },
                                        probe = { running = it },
                                    )
                                } else {
                                    Box(m) { page() }
                                }
                            }
                        }
                    }
                }
                // The first loss starts 3.5 s in and runs past 4.4.
                mainClock.advanceTimeBy(3_700)
                on = true
                repeat(5) {
                    mainClock.advanceTimeBy(if (it == 0) 32 else 125)
                    if (host) losses += running
                    val px = onNodeWithTag("s").captureToImage().toPixelMap()
                    shots +=
                        IntArray(W * H) { i ->
                            val c = px[X + i % W, Y + i / W]
                            ((c.red * 255).toInt() shl 16) or ((c.green * 255).toInt() shl 8) or (c.blue * 255).toInt()
                        }
                }
            }
            return shots
        }

        val lost = shots(host = true)
        val whole = shots(host = false)
        assertEquals(List(5) { true }, losses, "a loss runs all the while")
        return lost.indices.map { n ->
            lost[n].indices.count { i ->
                (0..2).any { abs((lost[n][i] shr (8 * it) and 255) - (whole[n][i] shr (8 * it) and 255)) > 8 }
            }
        }
    }

    @Composable
    private fun Body(at: Modifier) =
        MutantSurface(MutantBody.Card, "comer", at.size(120.dp, 90.dp), fill = MutantTheme.colors.magenta) {}

    @Test
    fun `a body that comes in one frame is whole`() =
        whole(off { on -> if (on) Body(Modifier.offset(LEFT.dp, TOP.dp)) })

    @Test
    fun `a body that tunes in, or buds from its neighbour, is whole once it is there`() {
        for (spacing in listOf(0, 16)) {
            val off =
                off { on ->
                    MutantMorphGroup(spacing = spacing.dp) {
                        Box {
                            Body(Modifier.offset(LEFT.dp, (TOP - 98).dp))
                            Box(Modifier.offset(LEFT.dp, TOP.dp)) { MutantAppear(on) { Body(Modifier) } }
                        }
                    }
                }
            // 320 ms to tune in and 330 to bud: the last three pictures are past either.
            whole(off.drop(3))
        }
    }

    @Test
    fun `a body that a layer or the layout moves is whole where it goes`() {
        whole(
            off { on -> Body(Modifier.graphicsLayer { translationX = if (on) 0f else -70f }.offset(LEFT.dp, TOP.dp)) },
        )
        whole(off { on -> Body(Modifier.offset(if (on) LEFT.dp else 6.dp, TOP.dp)) })
    }

    @Test
    fun `a body that stays is broken as before`() {
        val off = off { Body(Modifier.offset(LEFT.dp, TOP.dp)) }
        assertTrue(off.last() > W * H / 20, "the loss breaks what stands in its band: $off of ${W * H} px")
    }

    private fun whole(off: List<Int>) =
        assertTrue(off.all { it < W * H / 50 }, "off the screen without a loss: $off of ${W * H} px")

    private companion object {
        const val LEFT = 90
        const val TOP = 40

        // Inside the body, clear of its outline.
        const val X = LEFT + 14
        const val Y = TOP + 14
        const val W = 92
        const val H = 60
    }
}
