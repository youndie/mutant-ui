package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * B-267: a running body shows the small gaps between its drips, by paths and by the shader alike. The engine leaves out a hole
 * narrower than 5 dp: by paths it was not there at all, and by the shader it went as the body started on its way.
 */
class SmallHolesTest {
    /** How many dark spots stand in the lime, apart from the outline: a small hole is all outline. */
    private fun Shown.spots(): Int {
        val w = MorphStage.WIDE
        val seen = BooleanArray(px.size)

        fun lime(i: Int) = (px[i] shr 8 and 255) > 128
        var spots = 0
        for (from in px.indices) {
            if (seen[from] || lime(from)) continue
            val todo = ArrayDeque(listOf(from))
            seen[from] = true
            var size = 0
            while (todo.isNotEmpty()) {
                val i = todo.removeLast()
                size++
                for (n in intArrayOf(i - 1, i + 1, i - w, i + w)) {
                    if (n !in px.indices || seen[n] || lime(n) || (n % w - i % w) !in -1..1) continue
                    seen[n] = true
                    todo += n
                }
            }
            if (size < SPOT) spots++
        }
        return spots
    }

    /** The spots in each frame of a card that rests at [from] wide, goes over to [to] and rests there, from [startMs] on. */
    private fun spots(
        browser: Boolean,
        from: Dp,
        to: Dp,
        startMs: Double,
    ): List<Int> {
        var wide by mutableStateOf(from)
        val bare = setOf(BodyPart.Speckle, BodyPart.Mosaic, BodyPart.DeadPixels, BodyPart.FlowLines)
        BodyPool.clear()
        return MorphStage(MutantClock(startMs = startMs), MorphLook(browser)) {
            CompositionLocalProvider(LocalMutantSkipBodyParts provides bare) {
                MutantSurface(
                    MutantBody.Card,
                    "a",
                    Modifier.offset(24.dp, 24.dp).size(wide, 56.dp),
                    fill = MutantTheme.colors.primary,
                ) {}
            }
        }.use { stage ->
            repeat(8) { stage.settled() }
            List(REST + WAY) {
                if (it == REST) wide = to
                stage.settled().spots()
            }
        }
    }

    // The card of 180 dp has a gap under 5 dp between two of its drips from 5 000 ms on, for a third of a second.

    @Test
    fun `a body has its small holes at rest and as it starts on its way`() {
        for (browser in listOf(true, false)) {
            val film = spots(browser, 180.dp, 230.dp, startMs = 5_000.0)
            assertEquals(List(REST) { 1 }, film.take(REST), "browser $browser")
            assertEquals(1, film[REST], "browser $browser, the first frame of the way")
        }
    }

    @Test
    fun `it has as many by paths as by the shader`() {
        val there = spots(browser = true, 180.dp, 230.dp, startMs = 5_000.0)
        val back = spots(browser = true, 230.dp, 180.dp, startMs = 4_600.0)
        assertEquals(there, spots(browser = false, 180.dp, 230.dp, startMs = 5_000.0))
        // Before it a web is a pixel thick, and the shader and a line do not break it in the same frame.
        assertEquals(back.drop(REST), spots(browser = false, 230.dp, 180.dp, startMs = 4_600.0).drop(REST))
        assertEquals(1, back.last(), "home again")
    }

    private companion object {
        /** The most pixels of a spot: a hole under 5 dp and half its outline about it. */
        const val SPOT = 80

        /** Frames before the way, and those of the way with the rest after it. */
        const val REST = 6
        const val WAY = 40
    }
}
