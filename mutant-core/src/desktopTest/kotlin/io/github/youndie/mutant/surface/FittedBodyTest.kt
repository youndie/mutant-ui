package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-249: a body whose owner gives it another size at every tick, as the pulled tongue has. */
class FittedBodyTest {
    /** The width asked for at each frame, and that of the instance drawn. */
    private val drawn = ArrayList<Pair<Int, Int>>()

    /** How many of the frames were drawn as the body's own, not stretched. */
    private var own = 0

    /** Eight sizes, one every [EVERY] frames; [inFrame] as the desktop and the phones draw, else each build [LATE] frames long. */
    private fun grown(inFrame: Boolean) =
        onUiThread {
            BodyPool.clear()
            val queue = ArrayDeque<Pair<Int, Runnable>>()
            var frame = 0
            var building = false
            val byHand =
                object : CoroutineDispatcher() {
                    override fun dispatch(
                        context: CoroutineContext,
                        block: Runnable,
                    ) {
                        // One that lets the thread go goes on in the same frame.
                        if (building) queue.addFirst(frame to block) else queue.addLast(frame + LATE to block)
                    }
                }
            var width by mutableIntStateOf(FIRST)
            val scene =
                ImageComposeScene(200, 80, Density(1f)) {
                    CompositionLocalProvider(
                        LocalMutantFirstFrameWaits provides inFrame,
                        LocalMutantBodyOnGpu provides false,
                        LocalMutantAheadOn provides (if (inFrame) aheadDispatcher else byHand),
                        LocalMutantFrameProbe provides { _, _, _ -> own++ },
                    ) {
                        MutantTheme(reduceMotion = false) {
                            MutantSurface(
                                MutantBody.Btn,
                                "fitted",
                                Modifier.size(width.dp, 30.dp),
                                probe = { drawn += width to it.slot.w.toInt() },
                                fitted = true,
                            ) { Box(Modifier) }
                        }
                    }
                }
            try {
                fun frames(count: Int) =
                    repeat(count) {
                        frame++
                        building = true
                        while (queue.isNotEmpty() && queue.first().first <= frame) queue.removeFirst().second.run()
                        building = false
                        scene.render(frame * 16_000_000L)
                    }
                frames(6 * LATE)
                drawn.clear()
                own = 0
                repeat(8) {
                    width += 8
                    frames(EVERY)
                }
            } finally {
                scene.close()
                BodyPool.clear()
            }
        }

    @Test
    fun `where its frame waits it is drawn at each size as itself`() {
        grown(inFrame = true)
        assertTrue(drawn.map { it.first }.distinct().size == 8, "not drawn at every size: $drawn")
        assertEquals(emptyList(), drawn.filter { it.first != it.second }, "asked for, and drawn")
        assertEquals(drawn.size, own, "frames drawn as its own")
    }

    @Test
    fun `built slower than it changes it still comes to later sizes on its way`() {
        grown(inFrame = false)
        val sizes = drawn.map { it.second }.distinct()
        assertTrue(
            sizes.size >= 3,
            "drawn from the instances of $sizes, asked for ${drawn.map { it.first }.distinct()}",
        )
    }

    private companion object {
        const val FIRST = 60
        const val EVERY = 5
        const val LATE = 8
    }
}
