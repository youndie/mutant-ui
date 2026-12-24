package io.github.youndie.mutant.continuity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantPullToRefresh
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-249: as the browser draws, a pulled tongue and its pill are built at another size at every tick, between frames. Until a
 * size is built the body of an earlier one stands for it, at the size asked for: on time or three frames late, no edge leaps.
 * Of a dozen shapes, as how far a body goes depends on its key.
 */
class PullLateBuildsTest {
    @Test
    fun `pulled past the threshold it leaps nowhere`() = held { pulled("pulled", it, by = .8f) }

    @Test
    fun `let go short of the threshold it leaps nowhere`() = held { pulled("let go", it, by = .7f) }

    @Test
    fun `refreshed it leaps nowhere`() =
        held { key ->
            Movement("refreshed", null, emptyList(), 1_700, pace = 2 * 74 / 300.0, tall = 200, heat = true) { on ->
                MutantPullToRefresh(!on, {}, key = key) { Page() }
            }
        }

    /** A finger down the page for 240 ms, [by] px a ms: the content follows it at half of that, past the slop. */
    private fun pulled(
        name: String,
        key: String,
        by: Float,
    ) = Movement(name, null, emptyList(), 700, pace = 1.0, tall = 240, heat = true, hand = { ms, frame ->
        if (frame == 0) down(Offset(200f, 60f))
        if (ms in 1..240) move(Offset(200f, 60f + ms * by))
        if (ms > 260) up()
    }) { _ ->
        var refreshing by remember { mutableStateOf(false) }
        MutantPullToRefresh(refreshing, { refreshing = true }, key = key) { Page() }
    }

    private fun held(movement: (key: String) -> Movement) {
        val wrong = ArrayList<String>()
        for (n in 0 until KEYS) {
            val m = movement("pull/$n")
            for (hz in listOf(60, 120)) {
                for (late in listOf(0, 3)) {
                    val take = Take(hz, browser = true, late = late)
                    val seen = watch(m, take)
                    if (seen.wrong.isNotEmpty()) wrong += "pull/$n, $take:\n    " + seen.wrong.joinToString("\n    ")
                }
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n", prefix = "\n"))
    }

    private companion object {
        const val KEYS = 12
    }
}

/** A page with nothing on it that is built, longer than the window: it is pulled from its top. */
@Composable
private fun Page() =
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { Box(Modifier.size(288.dp, 600.dp)) }
