package io.github.youndie.mutant.continuity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.surface.mutantCleanZone
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.tokens.MutantMotion
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-251: as the browser draws, a body that changes is built anew between frames, with its first picture for the tick it was
 * asked at. One that comes a tick or two late, when the body it replaces has boiled on, does not step it back.
 */
class LateInstanceTest {
    @Test
    fun `a body given focus never steps back`() =
        onlyForward { on -> MutantSurface(MutantBody.Card, "late", Modifier.size(200.dp, 60.dp), focused = on) {} }

    @Test
    fun `a body whose words widen never steps back`() =
        onlyForward(asked = 0..2) { on ->
            MutantSurface(MutantBody.Card, "late", Modifier.size(200.dp, 60.dp)) {
                // The outer one takes the whole slot, as a surface gives its content.
                Box { Box(Modifier.mutantCleanZone().size(if (on) 140.dp else 60.dp, 20.dp)) }
            }
        }

    @Test
    fun `a body losing its signal never steps back`() =
        onlyForward(tears = true) { on -> MutantButton("Стереть", {}, enabled = !on, key = "late") }

    @Test
    fun `a body of another size never steps back`() =
        onlyForward(asked = STOOD) { on ->
            MutantSurface(MutantBody.Card, "late", Modifier.size(if (on) 240.dp else 200.dp, 60.dp)) {}
        }

    @Test
    fun `a body in a group of another size never steps back`() =
        onlyForward(asked = STOOD) { on ->
            MutantMorphGroup {
                MutantSurface(MutantBody.Card, "late", Modifier.width(if (on) 240.dp else 200.dp).size(200.dp, 60.dp)) {
                }
            }
        }

    /**
     * Cooled, a body goes on with its last hot frame, up to 42 ms ahead of the resting tick, and its new words come in that
     * time: at each phase of the two ticks, at each frame about the end of the heat.
     */
    @Test
    fun `a body that has just cooled is built anew and never steps back`() {
        val wrong = ArrayList<String>()
        for (phase in 0 until 250 step 25) {
            val m =
                Movement("cooled", null, emptyList(), 0, pace = .0, clockAt = phase.toDouble(), hand = { ms, frame ->
                    if (frame == 0) down(Offset(100f, 40f))
                    if (ms > PRESSED_MS) up()
                }) { on -> MutantButton(if (on) "Да" else "Стереть", {}, Modifier.width(200.dp), key = "late") }
            for (turn in COOLED..COOLED + 4) {
                film(m, Take(60, browser = true, turnAt = turn)) { shot ->
                    val at = "from $phase ms, new words at frame $turn, at ${shot.ms.toInt()}"
                    wrong += shot.back.map { "$at: $it" }
                    if (shot.ms > (COOLED + 1) * FRAME_MS) wrong += shot.built.map { "$at: $it is built in the frame" }
                }
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size}: " + wrong.joinToString("; "))
    }

    /**
     * B-266: [content] changed, changed back, and changed again, each time long enough to be built: the first body it was and the one
     * it was given are all there is, and each comes back as itself, with nothing built in a frame and no step back.
     */
    private fun builtOnce(content: @Composable (on: Boolean, saw: (Instance) -> Unit) -> Unit) {
        for (late in listOf(0, 8)) {
            val seen = ArrayList<Instance>()
            var again by mutableStateOf(false)
            val m =
                Movement("put by", null, emptyList(), 4 * EACH_MS, pace = .0) { on ->
                    content(on != again) { if (seen.lastOrNull() !== it) seen += it }
                }
            val wrong = ArrayList<String>()
            film(m, Take(60, browser = true, late = late)) { shot ->
                again = shot.ms.toInt() / EACH_MS % 2 == 1
                wrong += shot.back + shot.built.map { "$it is built in the frame at ${shot.ms.toInt()}" }
            }
            assertEquals(emptyList(), wrong, "$late late")
            assertEquals(5, seen.size, "$late late: how many times another body came")
            assertEquals(2, seen.map { System.identityHashCode(it) }.distinct().size, "$late late: built")
        }
    }

    @Test
    fun `focus given and taken builds two bodies however often`() =
        builtOnce { on, saw ->
            MutantSurface(MutantBody.Card, "late", Modifier.size(200.dp, 60.dp), focused = on, probe = saw) {}
        }

    @Test
    fun `a zone that goes and comes back builds two bodies`() =
        builtOnce { on, saw ->
            MutantSurface(MutantBody.Card, "late", Modifier.size(200.dp, 60.dp), probe = saw) {
                Box { Box(Modifier.mutantCleanZone().size(if (on) 140.dp else 60.dp, 20.dp)) }
            }
        }

    @Test
    fun `a size that goes and comes back builds two bodies`() =
        builtOnce { on, saw ->
            MutantSurface(MutantBody.Card, "late", Modifier.size(if (on) 240.dp else 200.dp, 60.dp), probe = saw) {}
        }

    @Test
    fun `a body keeps three besides the one it has`() {
        val seen = ArrayList<Int>()
        var look by mutableStateOf(GONE_ROUND.first())
        val m =
            Movement("put by", null, emptyList(), GONE_ROUND.size * EACH_MS, pace = .0) {
                MutantSurface(MutantBody.Card, "late", Modifier.size(200.dp, 60.dp), probe = {
                    System.identityHashCode(it).let { id -> if (seen.lastOrNull() != id) seen += id }
                }) {
                    Box { Box(Modifier.mutantCleanZone().size(look.dp, 20.dp)) }
                }
            }
        film(m, Take(60, browser = true)) { look = GONE_ROUND[minOf(it.ms.toInt() / EACH_MS, GONE_ROUND.lastIndex)] }
        assertEquals(GONE_ROUND.size, seen.size, "how many times another body came")
        assertEquals(GONE_ROUND.distinct().size, seen.distinct().size, "built")
    }

    @Test
    fun `words that widen and narrow before the body is built leave it the one there is`() {
        val seen = HashSet<Int>()
        val m =
            Movement("late", null, emptyList(), 900, pace = .0) { on ->
                MutantSurface(MutantBody.Card, "late", Modifier.size(200.dp, 60.dp), probe = {
                    seen += System.identityHashCode(it)
                }) {
                    Box { Box(Modifier.mutantCleanZone().size(if (on) 140.dp else 60.dp, 20.dp)) }
                }
            }
        film(m, Take(60, browser = true, turnAt = 6, late = 8)) {}
        assertEquals(1, seen.size, "bodies drawn")
    }

    @Test
    fun `a size that comes back is stretched to until its body is there`() {
        var wide by mutableStateOf(false)
        val m =
            Movement("size", null, emptyList(), 4 * EACH_MS, pace = .0) {
                MutantSurface(MutantBody.Card, "late", Modifier.size(if (wide) 240.dp else 200.dp, 60.dp)) {}
            }
        val edges = ArrayList<Int>()
        film(m, Take(60, browser = true, late = 8)) { shot ->
            wide = shot.ms.toInt() / EACH_MS % 2 == 1
            val ground = shot.px[0]
            edges += (WIDE - 1 downTo 0).first { x -> shot.px[40 * WIDE + x] != ground }
        }
        assertEquals(
            emptyList(),
            edges.zipWithNext().filter { (a, b) -> abs(b - a) > EDGE_STEP },
            "its edge leaps: $edges",
        )
        assertTrue(edges.max() - edges.min() > 30, "it went to and fro: $edges")
    }

    /**
     * [content] changed and changed back, at phases of the tick, its new body half a tick, one and two ticks late, with the
     * builds after it on time and late too. That one is [asked] for at one of these frames after the change. Nothing is built in a frame for it, but for a lost signal, whose tear is drawn by paths ([tears]).
     */
    private fun onlyForward(
        asked: IntRange = 0..0,
        tears: Boolean = false,
        content: @Composable (on: Boolean) -> Unit,
    ) {
        val wrong = ArrayList<String>()
        for (phase in 0 until 125 step if (asked.first < asked.last) 64 else 32) {
            val at = phase.toDouble()
            val m = Movement("late", null, emptyList(), 900, pace = .0, clockAt = at, content = content)
            for ((slow, late) in listOf(4 to 0, 8 to 0, 16 to 0, 8 to 5, 4 to 6)) {
                for (after in asked) {
                    val take = Take(60, browser = true, turnAt = 30, late = late, slow = slow, slowAfter = after)
                    val shots = ArrayList<Shot>()
                    film(m, take) { shots += it }
                    val said = ArrayList<String>()
                    for (shot in shots) {
                        said += shot.back
                        if (!tears) said += shot.built.map { "$it is built in the frame at ${shot.ms.toInt()}" }
                    }
                    // A resting tick, the frame being built, and what all are late by.
                    val most = 2 * MutantMotion.TICK_MS + late * FRAME_MS
                    if (shots.last().behind > most) said += "it stands, ${shots.last().behind} ms behind"
                    wrong += said.map { "$take, $after after, at $phase ms: $it" }
                }
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size}: " + wrong.joinToString("; "))
    }

    private companion object {
        const val FRAME_MS = 17

        /** How long each of a body's two looks stands, ms: a size builds its body after a tick of it. */
        const val EACH_MS = 600

        /** The most its edge goes in a frame of 60 Hz on its way from one size to the other, and a tick of its boil, px. */
        const val EDGE_STEP = 6

        /** The widths of the words of four looks, dp, in the order they are shown. */
        val GONE_ROUND = listOf(40, 70, 100, 130, 100, 40, 70, 130)
        const val PRESSED_MS = 40

        /** The frame, at 60 Hz, a body let go after [PRESSED_MS] is cold at: up at 50 ms, 480 to cool. */
        const val COOLED = 32

        /** A size builds its body once it has stood for a tick. */
        val STOOD = 6..9
    }
}
