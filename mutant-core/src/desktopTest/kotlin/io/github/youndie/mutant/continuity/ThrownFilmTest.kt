package io.github.youndie.mutant.continuity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import java.io.File
import java.util.Collections
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** B-264: a film is taken where an application draws, and one that throws says which it was. */
class ThrownFilmTest {
    private val take = Take(60, false, turnAt = 3)
    private val thrown = IllegalStateException("not in the list")

    private fun of(content: @Composable (Boolean) -> Unit) =
        Movement("the one that throws", null, emptyList(), 100, pace = 0.0, content = content)

    @Test
    fun whatAFilmThrowsNamesTheMovementAndTheTake() {
        val atFirst = of { throw thrown }
        val composedAgain = of { on -> if (on) throw thrown }
        val inAnEffect = of { on -> LaunchedEffect(on) { if (on) throw thrown } }
        for (m in listOf(atFirst, composedAgain, inAnEffect)) {
            val e = assertFailsWith<AssertionError> { film(m, take) {} }
            assertContains(checkNotNull(e.message), "the one that throws, $take: $thrown")
        }
        assertSame(thrown, assertFailsWith<AssertionError> { film(of {}, take) { throw thrown } }.cause)
    }

    @Test
    fun aFilmIsTakenOnTheUiThreadAlone() {
        val onUi = Collections.synchronizedSet(HashSet<Boolean>())

        fun note() {
            onUi += SwingUtilities.isEventDispatchThread()
        }
        film(of { SideEffect(::note) }, take) { note() }
        assertEquals(setOf(true), onUi.toSet())
    }

    @Test
    fun noTestMakesASceneElsewhere() {
        val here = File("src/desktopTest/kotlin").walk().filter { it.extension == "kt" }
        val made = here.filter { Regex("""\bImageComposeScene\(""").containsMatchIn(it.readText()) }.toList()
        assertTrue(made.size > 5, "read only $made")
        // A bench by hand, a process of its own.
        val elsewhere = made.filter { "onUiThread {" !in it.readText() }.map { it.nameWithoutExtension }
        assertEquals(listOf("KeyframeLossBench"), elsewhere - "ThrownFilmTest")
    }
}
