package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.size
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
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-284: a body that tunes in behind mosaics is not waited for while they hide it, and is there in the frame that shows it. */
@OptIn(ExperimentalTestApi::class)
class HiddenBodyTest {
    /** When the body was first drawn, ms after it was composed; [behind] mosaics, or standing free. */
    private fun firstDrawn(behind: Boolean): Long {
        var at = -1L
        runComposeUiTest {
            mainClock.autoAdvance = false
            var shown by mutableStateOf(false)
            var from = 0L
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalMutantDrawnTimeProbe provides { key, _, _ ->
                        if (key == "hidden-body" && at < 0) at = mainClock.currentTime - from
                    },
                ) {
                    MutantTheme(reduceMotion = false) {
                        // As large as takes a thread many times longer than the rest of its frame.
                        val body = @androidx.compose.runtime.Composable {
                            MutantSurface(MutantBody.Card, "hidden-body", Modifier.size(900.dp, 700.dp)) { }
                        }
                        if (behind) {
                            MutantAppear(shown) { body() }
                        } else if (shown) {
                            body()
                        }
                    }
                }
            }
            repeat(5) { mainClock.advanceTimeByFrame() }
            shown = true
            from = mainClock.currentTime
            // On this clock the whole of it passes sooner than the body is built: what shows it has to wait for it.
            repeat(20) { mainClock.advanceTimeByFrame() }
        }
        return at
    }

    @Test
    fun a_body_behind_mosaics_is_not_waited_for() {
        val at = firstDrawn(behind = true)
        assertTrue(at > FRAME_MS * 2, "first drawn $at ms in: its first frame waited for it")
        assertTrue(at <= THIRD_STEP_MS + 2 * FRAME_MS, "first drawn $at ms in, after the step that shows it")
    }

    @Test
    fun a_body_that_shows_at_once_is_waited_for() = assertEquals(FRAME_MS, firstDrawn(behind = false))

    private companion object {
        const val FRAME_MS = 16L

        /** Two of the three steps of [TUNE_IN_MS] are mosaics. */
        const val THIRD_STEP_MS = 214L
    }
}
