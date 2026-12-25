package io.github.youndie.mutant.continuity

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantSlider
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-222: what a move changes is a place, an alpha or a clip, read where it is used, so composition hears of its ends alone.
 * Counted by the compiler's own trace markers, which name each composable as it runs and are silent for one that is
 * skipped: through a whole move, a finger's included, no composable of the component's file runs in more than [MOST] frames.
 */
@OptIn(InternalComposeTracingApi::class)
class MoveCompositionsTest {
    /** Notes which composables of [file] ran since it was last asked. */
    private class Ran(
        private val file: String,
    ) : CompositionTracer {
        private val names = HashSet<String>()
        var on = true

        override fun isTraceInProgress() = on

        override fun traceEventStart(
            key: Int,
            dirty1: Int,
            dirty2: Int,
            info: String,
        ) {
            if ("($file:" in info) names += info.substringAfter("mutant.components.")
        }

        override fun traceEventEnd() = Unit

        fun take(): Set<String> = names.toSet().also { names.clear() }
    }

    /** In how many frames each composable of [file] ran while [movement] was filmed, but those that [rebuild] a body. */
    private fun composed(
        file: String,
        movement: Movement,
        take: Take,
        rebuild: Set<String>,
    ): Map<String, Int> {
        val ran = Ran(file)
        val frames = HashMap<String, Int>()
        Composer.setTracer(ran)
        try {
            var before = true
            film(movement, take) {
                val names = ran.take()
                if (!before) for (n in names) frames.merge(n, 1, Int::plus)
                before = false
            }
        } finally {
            ran.on = false
        }
        return frames.filterKeys { it.substringBefore(' ').substringBefore('.') !in rebuild }
    }

    private fun check(
        file: String,
        movement: Movement,
        most: Int = MOST,
        rebuild: Set<String> = emptySet(),
    ) {
        for (hz in listOf(60, 120)) {
            val frames = composed(file, movement, Take(hz, browser = false), rebuild)
            assertTrue(frames.isNotEmpty(), "${movement.name}: nothing of $file was seen to compose")
            val over = frames.filterValues { it > most }
            assertTrue(
                over.isEmpty(),
                "${movement.name} at $hz Hz, at most $most frames may compose: " +
                    over.entries.sortedByDescending { it.value }.joinToString { "${it.key} in ${it.value}" },
            )
        }
    }

    private fun named(name: String) = movements.single { it.name == name }

    @Test
    fun `a sheet rises without composing`() = check("MutantBottomSheet.kt", named("sheet"))

    @Test
    fun `a sheet is dragged without composing`() = check("MutantBottomSheet.kt", named("sheet dragged"))

    @Test
    fun `a drawer slides without composing`() = check("MutantNavigationDrawer.kt", named("drawer"))

    @Test
    fun `a drawer is dragged without composing`() = check("MutantNavigationDrawer.kt", named("drawer dragged"))

    @Test
    fun `a dialog fades without composing`() = check("MutantDialog.kt", named("dialog"))

    @Test
    fun `a button becomes a dialog without composing`() =
        check("MutantDialog.kt", named("a button becomes a dialog"), rebuild = setOf("MutantDialogAction"))

    @Test
    fun `a snackbar rides without composing`() = check("MutantSnackbar.kt", named("snackbar"))

    @Test
    fun `a snackbar lifts a fab without composing`() = check("MutantSnackbar.kt", named("a snackbar comes under a fab"))

    /** B-237: four of them, each of its own neighbour's side. */
    @Test
    fun `bodies bud and return without composing`() {
        check("MutantAppear.kt", named("a fab splits into four"))
        check("MutantSurface.kt", named("a fab splits into four"))
    }

    @Test
    fun `a slider glides without composing`() = check("MutantSlider.kt", named("slider"))

    /** Its number is composed: the finger passes 12 values and is let go, and the frames between them compose nothing. */
    @Test
    fun `a dragged slider composes for its values alone`() {
        val values = HashSet<Int>()
        val dragged =
            Movement("slider dragged", null, emptyList(), 500, pace = .8, hand = named("slider dragged").hand) { _ ->
                var v by remember { mutableIntStateOf(-10) }
                MutantSlider(
                    v,
                    {
                        v = it
                        values += it
                    },
                    Modifier.width(288.dp),
                )
            }
        film(dragged, Take(60, browser = false)) {}
        check("MutantSlider.kt", dragged, most = values.size + MOST)
    }

    @Test
    fun `a pull composes for its phases alone`() =
        check("MutantPullToRefresh.kt", named("pulled"), rebuild = pullBodies)

    @Test
    fun `a refresh ends without composing`() =
        // Two moves: the tongue becomes the pill, and the pill goes back up.
        check("MutantPullToRefresh.kt", named("refreshed"), most = 2 * MOST, rebuild = pullBodies)

    private companion object {
        const val MOST = 3

        /**
         * The tongue's body and the pill's are built anew once a hot tick as they grow (D6): a shape, not a place. What
         * they and the rest ask of the pull runs inside its askers, which are counted.
         */
        val pullBodies = setOf("Tongue", "PillBody", "PullHang")
    }
}
