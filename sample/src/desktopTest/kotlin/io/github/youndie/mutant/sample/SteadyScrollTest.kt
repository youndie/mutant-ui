package io.github.youndie.mutant.sample

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.sample.scroll.steadyVerticalScroll
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** B-293: a page pinched in a browser stays where it was scrolled to. */
@OptIn(ExperimentalTestApi::class)
class SteadyScrollTest {
    private fun scrolledTo(dp: Float) =
        runComposeUiTest {
            var density by mutableFloatStateOf(1f)
            val scroll = ScrollState((dp * 1f).toInt())
            // Every place the content was laid out at, dp: none may be another, not for one frame.
            val places = ArrayList<Float>()
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density)) {
                    Box(Modifier.size(80.dp, 100.dp).steadyVerticalScroll(scroll)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(900.dp)
                                .onGloballyPositioned { places += -it.positionInRoot().y / density },
                        )
                    }
                }
            }
            waitForIdle()
            for (d in listOf(1.8f, 3.6f, 1.29f, 2.4f, 1f)) {
                density = d
                waitForIdle()
                assertTrue(places.all { abs(it - dp) <= 2f }, "scrolled $dp dp down, at $d: $places")
            }
        }

    @Test
    fun `in the middle of it`() = scrolledTo(200f)

    @Test
    fun `and at its end`() = scrolledTo(800f)
}
