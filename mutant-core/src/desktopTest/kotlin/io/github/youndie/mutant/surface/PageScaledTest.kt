package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.tokens.MutantBody
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * B-293: a page pinched in a phone's browser is laid out again at another density on every frame of it. Each body took that for a size of its
 * own on the move, ran from the one to the other by paths and was built anew.
 */
class PageScaledTest {
    private val scales = listOf(1.13f, 1.37f, 1.8f, 1.72f, 1.29f, 1f)

    private fun scaled(browser: Boolean) {
        val seen = ArrayList<Instance>()
        MorphStage(MutantClock(startMs = 5_000.0), MorphLook(browser = browser)) {
            MutantMorphGroup {
                Box {
                    MutantSurface(
                        MutantBody.Btn,
                        "scaled/a",
                        Modifier.absoluteOffset(8.dp, 20.dp).size(77.dp, 33.dp),
                        probe = { seen += it },
                    ) {
                        BasicText("Тон", Modifier.padding(9.dp).mutantCleanZone())
                    }
                    MutantSurface(
                        MutantBody.Btn,
                        "scaled/b",
                        Modifier.absoluteOffset(88.dp, 20.dp).size(51.dp, 33.dp),
                        probe = { seen += it },
                    ) {}
                }
            }
            MutantSurface(
                MutantBody.Card,
                "scaled/c",
                Modifier.absoluteOffset(8.dp, 72.dp).size(143.dp, 37.dp),
                probe = { seen += it },
            ) {}
        }.use { stage ->
            stage.frames(40)
            val had = seen.toSet()
            assertEquals(3, had.size, "the bodies there are")
            seen.clear()
            for (d in scales) {
                stage.rescale(d)
                val draws = stage.draws
                stage.frame()
                assertTrue(
                    stage.draws - draws >= 3,
                    "at $d: ${stage.draws - draws} of three drawn as they stand, the others on their way",
                )
                stage.frames(3)
            }
            stage.frames(40)
            assertEquals(had, seen.toSet(), "browser $browser: bodies built for a page that was scaled")
        }
    }

    @Test
    fun `in the browser no body is another for the page being scaled`() = scaled(browser = true)

    @Test
    fun `nor where the frame may wait`() = scaled(browser = false)

    @Test
    fun `a length is what it was but for its rounding, and a true change is one`() {
        val w = SteadyDp()
        val was = w.of(1f, 143f, 37f)
        assertContentEquals(was, w.of(1.37f, 196f, 51f), "196 of 195.9 px")
        assertContentEquals(was, w.of(1.8f, 257f, 67f))
        assertContentEquals(was, w.of(1f, 143f, 37f))
        assertNotEquals(143.0, w.of(1.37f, 205f, 51f)[0], "six dp more at the same time")
        assertNotEquals(143.0, w.of(1f, 144f, 37f)[0], "a dp more at the same density")
        assertEquals(IntSize(196, 51), rescaled(IntSize(143, 37), 1f, IntSize(196, 51), 1.37f))
        assertEquals(IntSize(195, 50), rescaled(IntSize(143, 37), 1f, IntSize(240, 51), 1.37f))
        assertEquals(Offset(11f, 0f), rescaled(Offset(8f, 0f), 1f, Offset(11f, 0f), 1.37f))
    }
}
