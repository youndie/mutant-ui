package io.github.youndie.mutant.continuity

import androidx.compose.runtime.key
import io.github.youndie.mutant.theme.DEFAULT_CASSETTE
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-228: nothing drawn jumps, flicks or comes from nowhere. Every movement of the kit is filmed frame by frame, in both
 * ways bodies are drawn, at 60 and 120 Hz, through a long frame, and turned back at frames along its way; [watch] holds
 * each frame to the rules. What may change in one frame is a [Cut], with the answer, decision or item it comes from.
 *
 * The movements are dealt out to classes, which Gradle runs side by side. Every body's shape is its key's and the cassette's;
 * `-Pcontinuity.cassettes=1,2,3` films with other cassettes, other shapes, instead of the default one: about 30 minutes for 24
 * (B-253).
 */
abstract class Continuity(
    private val part: Int,
) {
    @Test
    fun nothingJumps() {
        val wrong = ArrayList<String>()
        for ((i, m) in movements.withIndex()) {
            if (i % 4 != part) continue
            for (take in cassettes.flatMap { c -> takesOf(m).map { it.copy(cassette = c) } }) {
                val seen = watch(m, take)
                if (seen.wrong.isNotEmpty()) wrong += "${m.name}, $take:\n    " + seen.wrong.joinToString("\n    ")
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n", prefix = "\n"))
    }
}

private val cassettes = System.getProperty("continuity.cassettes")?.split(",") ?: listOf(DEFAULT_CASSETTE)

/**
 * At both rates, through a long frame, and turned at every fourth frame. The browser's way is a shader, which costs a
 * hundred times more here: at 60 Hz it is turned on its way or, where a finger moves it, seen through.
 */
private fun takesOf(m: Movement): List<Take> =
    if (m.hand != null) {
        listOf(Take(60, false), Take(120, false), Take(60, false, longAt = 3), Take(60, true), Take(120, true))
    } else {
        listOf(Take(60, false), Take(120, false), Take(60, false, longAt = 3)) +
            (1..17 step 4).map { Take(60, false, turnAt = it) } +
            listOf(Take(60, true, turnAt = 6), Take(120, true))
    }

class Continuity1Test : Continuity(0)

class Continuity2Test : Continuity(1)

class Continuity3Test : Continuity(2)

class Continuity4Test : Continuity(3)

/**
 * No body of a movement takes its shape from its place in the composition: put somewhere else, each gives the same frames. One
 * that did would pass or fail by a change that moves nothing (B-253).
 */
class ContinuityPlaceTest {
    @Test
    fun everyBodyHasAKeyOfItsOwn() {
        val moved = ArrayList<String>()
        for (m in movements) {
            val here = ArrayList<IntArray>()
            film(m, PLACED) { here += it.px }
            var i = 0
            val there = m.at { on -> key("elsewhere") { m.content(on) } }
            film(there, PLACED) { if (!it.px.contentEquals(here[i++])) moved += "${m.name} at ${it.ms.toInt()} ms" }
        }
        assertTrue(moved.isEmpty(), moved.joinToString("\n", prefix = "\n"))
    }

    private companion object {
        /** By paths, long enough for the tooltip to come and for the last of the hands to press. */
        val PLACED = Take(30, false, turnAt = 17)
    }
}

/** The list of movements is whole: every component and every gesture is in it. */
class ContinuityCoverageTest {
    @Test
    fun everyComponentIsWatched() {
        val api = File("api/desktop/mutant-core.api").readText()
        val components =
            Regex("""final fun (Mutant\w+)(?:-\w+)? \(.*Landroidx/compose/runtime/Composer;""")
                .findAll(api)
                .map { it.groupValues[1] }
                .toSortedSet()
        assertTrue(components.size > 30, "read only $components")
        val watched = movements.flatMap { it.shows }.toSet()
        assertEquals(emptySet(), components - watched - unmoved.keys, "in no movement, and not said to be unmoved")
        assertEquals(emptySet(), (watched + unmoved.keys) - components, "not a component")
        assertEquals(emptySet(), watched intersect unmoved.keys, "moved and unmoved")
    }

    @Test
    fun everyGestureIsWatched() {
        assertEquals(emptySet(), Gesture.entries.toSet() - movements.mapNotNull { it.gesture }.toSet())
    }
}
