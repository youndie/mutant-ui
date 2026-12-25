package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.gen.moshPlan
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-250: the band's picture and the bodies cut out of it go by one edge in every frame. One body of one colour covers the
 * whole scene, so the ground is seen only where neither draws.
 */
class KeyframeLossEdgeTest {
    /** One frame of a loss: whether it ran, whether the body was drawn anew and cut out of the band, and the ground seen. */
    private class Frame(
        val ran: Boolean,
        val draws: Int,
        val cut: Boolean,
        val ground: Int,
    )

    private fun loss(hz: Int): List<Frame> =
        onUiThread {
            var ran = false
            var draws = 0
            var cut = false
            val scene =
                ImageComposeScene(WIDE, TALL, Density(1f)) {
                    MutantTheme {
                        ProvideMutantClock(MutantClock(startMs = 3_000.0)) {
                            KeyframeLossBody(Modifier.fillMaxSize().background(GROUND), GROUND, null, {
                                val mosh = LocalMutantMoshScene.current
                                val body = rememberMoshBody(mosh)
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .onGloballyPositioned { body.coords = it }
                                        .drawWithCache {
                                            moshBehind(mosh, body, snapshot = { drawRect(BODY) }) {
                                                draws++
                                                cut = mosh?.cutPath() != null
                                                drawRect(BODY)
                                            }
                                        },
                                )
                            }, probe = { ran = it })
                        }
                    }
                }
            val out = ArrayList<Frame>()
            try {
                for (i in 0 until 3 * hz) {
                    draws = 0
                    val image = scene.render(i * 1_000_000_000L / hz).toComposeImageBitmap().toPixelMap()
                    var ground = 0
                    for (y in 0 until TALL) {
                        for (x in 0 until WIDE) if (image[x, y].let { it.green > .5f && it.red < .1f }) ground++
                    }
                    out += Frame(ran, draws, cut, ground)
                }
            } finally {
                scene.close()
            }
            return@onUiThread out
        }

    private fun held(look: (hz: Int, seen: List<Frame>) -> Unit) {
        for (hz in listOf(60, 120)) {
            val seen = loss(hz)
            assertTrue(seen.any { it.ran } && !seen.last().ran, "no loss came and went at $hz Hz")
            look(hz, seen)
        }
    }

    @Test
    fun `the ground is never seen as the loss comes or heals`() =
        held { hz, seen ->
            assertEquals(
                emptyList(),
                seen.indices.filter { seen[it].ground > 0 },
                "frames with the ground in them, $hz Hz",
            )
        }

    @Test
    fun `the body is cut out of the band in the frame the band comes in`() =
        held { hz, seen ->
            assertEquals(seen.indexOfFirst { it.ran }, seen.indexOfFirst { it.cut }, "the first frame, $hz Hz")
            assertEquals(seen.indexOfLast { it.ran } + 1, seen.indexOfLast { it.draws > 0 }, "whole again, $hz Hz")
        }

    @Test
    fun `a body is drawn anew once a step and no more`() =
        held { hz, seen ->
            // Its first frame, the loss's steps of 125 ms, and the frame after the last.
            val steps = ceil(seen.count { it.ran } * 1000.0 / hz / 125).toInt()
            assertEquals(1 + steps + 1, seen.sumOf { it.draws }, "$hz Hz")
            assertTrue(seen.all { it.draws <= 1 }, "twice in a frame, $hz Hz")
        }

    /** A body of colours that tell every pixel's place, so that a block pulled is seen wherever it goes. */
    @Composable
    private fun Told() {
        val mosh = LocalMutantMoshScene.current
        val body = rememberMoshBody(mosh)
        Box(
            Modifier.fillMaxSize().onGloballyPositioned { body.coords = it }.drawWithCache {
                val told: DrawScope.() -> Unit = {
                    for (y in 0 until TALL step 4) {
                        for (x in 0 until WIDE step 4) {
                            val at = Offset(x.toFloat(), y.toFloat())
                            drawRect(Color(x, y, (x * 7 + y * 3) % 256), at, Size(4f, 4f))
                        }
                    }
                }
                moshBehind(mosh, body, snapshot = told, block = told)
            },
        )
    }

    /** The scene's pixels at the loss's step [n]: of one that runs, a frame after it takes the step, or of one frozen there. */
    private fun at(
        n: Int,
        running: Boolean,
    ): IntArray =
        onUiThread {
            val first = moshPlan("5", 1, WIDE, TALL)
            val clock = if (running) MutantClock(startMs = 3_000.0) else MutantClock(startMs = 3_000.0, frozen = true)
            val scene =
                ImageComposeScene(WIDE, TALL, Density(1f)) {
                    MutantTheme {
                        ProvideMutantClock(clock) {
                            val stands = if (running) null else (n * 125 + 1) / first.durationMs
                            KeyframeLossBody(Modifier.fillMaxSize().background(GROUND), GROUND, stands, { Told() })
                        }
                    }
                }
            try {
                var frame = 0L
                var image = scene.render(0)
                // The loss starts at the first tick past 3500: at 3625.
                while (if (running) clock.nowMs < 3_625 + n * 125 else frame < 20) {
                    image = scene.render(++frame * 16_000_000)
                }
                val m = image.toComposeImageBitmap().toPixelMap()
                return@onUiThread IntArray(WIDE * TALL) { m[it % WIDE, it / WIDE].toArgb() }
            } finally {
                scene.close()
            }
        }

    @Test
    fun `at each step a running loss shows what a frozen one shows there`() {
        val steps = (moshPlan("5", 1, WIDE, TALL).durationMs / 125).toInt()
        val whole = at(0, running = true)
        for (n in 1..steps) {
            val running = at(n, running = true)
            assertContentEquals(at(n, running = false), running, "step $n of $steps")
            assertFalse(running.contentEquals(whole), "nothing pulled by step $n")
        }
    }

    @Test
    fun `under the pause a loss is gone and off the screen it asks for nothing`() =
        onUiThread {
            val clock = MutantClock(startMs = 3_000.0)
            var reduce by mutableStateOf(false)
            var shown by mutableStateOf(true)
            var ran = false
            val scene =
                ImageComposeScene(WIDE, TALL, Density(1f)) {
                    MutantTheme(reduceMotion = reduce) {
                        ProvideMutantClock(clock) {
                            val over = Modifier.fillMaxSize().background(GROUND)
                            if (shown) KeyframeLossBody(over, GROUND, null, { Told() }, probe = { ran = it })
                        }
                    }
                }
            try {
                var frame = 0L
                while (!ran && frame < 100) scene.render(++frame * 16_000_000)
                assertTrue(ran, "no loss came")
                // Three steps in, so that its blocks have been pulled off their places.
                repeat(24) { scene.render(++frame * 16_000_000) }
                reduce = true
                val m = scene.render(++frame * 16_000_000).toComposeImageBitmap().toPixelMap()
                val wrong = (0 until WIDE * TALL).count { m[it % WIDE, it / WIDE] != toldAt(it % WIDE, it / WIDE) }
                assertEquals(0, wrong, "pixels off the body in the pause's first frame")
                assertEquals(1, clock.onRestTick.size)
                shown = false
                scene.render(++frame * 16_000_000)
                assertEquals(0, clock.onRestTick.size, "told of ticks after it left")
            } finally {
                scene.close()
            }
        }

    private fun toldAt(
        x: Int,
        y: Int,
    ): Color = (x / 4 * 4 to y / 4 * 4).let { (a, b) -> Color(a, b, (a * 7 + b * 3) % 256) }

    private companion object {
        const val WIDE = 250
        const val TALL = 212
        val BODY = Color(0xFFFF0000)
        val GROUND = Color(0xFF00FF00)
    }
}
