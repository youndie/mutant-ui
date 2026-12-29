package io.github.youndie.mutant.sample.scroll

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

/**
 * [verticalScroll] that keeps its place while the page is scaled (B-293). A scroll is kept in pixels, and a page pinched in a browser has
 * other pixels: scrolled by 600 of them at 3 a dp it is 200 dp down, at 5.4 it is 111, and all of it jumps under the fingers.
 */
@Composable
internal fun Modifier.steadyVerticalScroll(state: ScrollState = rememberScrollState()): Modifier {
    val measured = remember(state) { floatArrayOf(Float.NaN) }
    return layout { measurable, constraints ->
        // Measuring at fewer pixels a dp already cuts the scroll to its new end, so what it was is asked before.
        val had = Snapshot.withoutReadObservation { state.value }
        val placeable = measurable.measure(constraints)
        val was = measured[0]
        measured[0] = density
        if (!was.isNaN() && was != density) {
            Snapshot.withoutReadObservation { state.dispatchRawDelta(had * (density / was) - state.value) }
        }
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }.verticalScroll(state)
}
