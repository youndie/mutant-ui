package io.github.youndie.mutant.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private fun loss(hz: Int): List<Frame> {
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
        return out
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

    private companion object {
        const val WIDE = 250
        const val TALL = 212
        val BODY = Color(0xFFFF0000)
        val GROUND = Color(0xFF00FF00)
    }
}
