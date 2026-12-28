package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.surface.LocalMutantDrawnTimeProbe
import io.github.youndie.mutant.surface.LocalMutantTickWaits
import io.github.youndie.mutant.theme.MutantTheme
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-278: the venom runs over a body, and the body stays the one it was. The window the venom lands as springs, and while it
 * was in the body's clean zone as it sprang, the body was another on every frame of it, built whole in the frame.
 */
@OptIn(ExperimentalTestApi::class)
class VenomBodyStaysTest {
    /** How often [key]'s body was drawn, and built in the frame, through a run from the first to the last and one back. */
    private fun run(
        key: String,
        content: @Composable (chosen: Int) -> Unit,
    ): Pair<Int, Int> {
        var drawn = 0
        var built = 0
        runComposeUiTest {
            mainClock.autoAdvance = false
            var chosen by mutableStateOf(0)
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalMutantTickWaits provides true,
                    LocalMutantDrawnTimeProbe provides { of, _, now ->
                        if (of == key) {
                            drawn++
                            if (now) built++
                        }
                    },
                ) {
                    MutantTheme(reduceMotion = false) { Box(Modifier.size(420.dp, 600.dp)) { content(chosen) } }
                }
            }
            mainClock.advanceTimeBy(2_000)
            drawn = 0
            built = 0
            for (to in listOf(2, 1)) {
                chosen = to
                mainClock.advanceTimeBy(1_200)
            }
        }
        return drawn to built
    }

    private fun stays(
        key: String,
        most: Int,
        content: @Composable (chosen: Int) -> Unit,
    ) {
        val (drawn, built) = run(key, content)
        assertTrue(drawn > 10, "$key was drawn $drawn times")
        assertTrue(built <= most, "$key was built in the frame $built times of $drawn, at most $most allowed")
    }

    /** Its zone is its rows, whichever is chosen: the same body all through. A pick may draw its tick's frame once more. */
    @Test
    fun a_drawer_is_not_built_again() {
        val rows =
            listOf(
                MutantDrawerItem("CH 01", "Эфир"),
                MutantDrawerItem("CH 02", "Шум"),
                MutantDrawerItem("CH 03", "Снег"),
            )
        stays("stays-drawer", most = PICKS) {
            MutantNavigationDrawer(true, { }, rows, it, { }, key = "stays-drawer")
        }
    }

    /** The chosen row is in their zone, so a pick is another body: built once, and its four boil phases as they first come. */
    @Test
    fun a_menu_is_built_once_a_pick() =
        stays("stays-menu", most = PICKS * 5) {
            MutantMenu(true, { }, listOf("SP", "LP", "EP"), it, { }, key = "stays-menu")
        }

    @Test
    fun a_segmented_button_is_built_once_a_pick() =
        stays("stays-segmented", most = PICKS * 5) {
            MutantSegmentedButton(listOf("SP", "LP", "EP"), it, { }, key = "stays-segmented")
        }

    private companion object {
        const val PICKS = 2
    }
}
