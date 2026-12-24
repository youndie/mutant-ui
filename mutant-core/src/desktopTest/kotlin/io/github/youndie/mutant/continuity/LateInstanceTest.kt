package io.github.youndie.mutant.continuity

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.tokens.MutantBody
import kotlin.test.Test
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
    fun `a body losing its signal never steps back`() =
        onlyForward(tears = true) { on -> MutantButton("Стереть", {}, enabled = !on, key = "late") }

    @Test
    fun `a body of another size never steps back`() =
        onlyForward(stands = true) { on ->
            MutantSurface(MutantBody.Card, "late", Modifier.size(if (on) 240.dp else 200.dp, 60.dp)) {}
        }

    @Test
    fun `a body in a group of another size never steps back`() =
        onlyForward(stands = true) { on ->
            MutantMorphGroup {
                MutantSurface(MutantBody.Card, "late", Modifier.width(if (on) 240.dp else 200.dp).size(200.dp, 60.dp)) {
                }
            }
        }

    /**
     * [content] changed and changed back, at phases of the tick, its new body half a tick, one and two ticks late; where the
     * body is built once its size has stood ([stands]), at any frame that may be. Nothing is built in a frame for it, but for
     * a lost signal, whose tear is drawn by paths ([tears]).
     */
    private fun onlyForward(
        stands: Boolean = false,
        tears: Boolean = false,
        content: @Composable (on: Boolean) -> Unit,
    ) {
        val wrong = ArrayList<String>()
        for (phase in 0 until 125 step if (stands) 64 else 32) {
            for (slow in listOf(4, 8, 16)) {
                for (after in if (stands) 6..9 else 0..0) {
                    val m =
                        Movement(
                            "late",
                            null,
                            emptyList(),
                            900,
                            pace = .0,
                            clockAt = phase.toDouble(),
                            content = content,
                        )
                    film(m, Take(60, browser = true, turnAt = 30, slow = slow, slowAfter = after)) { shot ->
                        val at = "$slow frames late from the ${after}th, asked at $phase ms, at ${shot.ms.toInt()}"
                        wrong += shot.back.map { "$at: $it" }
                        if (!tears) wrong += shot.built.map { "$at: $it is built in the frame" }
                    }
                }
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size}: " + wrong.joinToString("; "))
    }
}
