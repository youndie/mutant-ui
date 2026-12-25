package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.surface.MutantMorphGroup
import kotlin.math.roundToInt

/**
 * The foot of a screen that a [MutantSnackbar] and a FAB share (B-272): [fab] stands at its end, and as the snackbar comes up from under
 * the foot it lifts the FAB over itself; the two grow together as they meet, stand as one body, and part as the snackbar sinks and lets
 * the FAB down. Turned back half-way, both go on from where they are. Under reduce motion both are in their places at once.
 *
 * It goes along the bottom of the box the screen is in, across what it is given, over whatever scrolls there, and keeps to
 * 16 dp from the sides and 18 from the foot, over [windowInsets]. It is as tall as its FAB: neither the snackbar nor the lifted FAB
 * takes room, so what is beside it never moves. What sinks under its foot is not seen there, so it may stand on a navigation bar.
 *
 * In it a snackbar does not tune in: it rides up whole, from right under the foot, in the 240 ms it takes elsewhere and down in 200; and
 * a new message takes the place of the old one in one frame. All else is [MutantSnackbar]'s, `visible` first of all. One snackbar is
 * shown at a time. A [MutantSpeedDial] is lifted as a FAB is, but joins nothing: its bodies are a group of their own.
 */
@Composable
public fun MutantSnackbarDock(
    fab: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
    snackbar: @Composable () -> Unit,
) {
    val dock = remember { SnackbarDock() }
    MutantMorphGroup(
        modifier.fillMaxWidth().drawWithContent {
            // The foot alone hides: the lifted FAB, its drips and a dial's actions stand over the dock and are to be seen.
            clipRect(-FAR, -FAR, FAR, size.height) { this@drawWithContent.drawContent() }
        },
    ) {
        Layout({
            Box(Modifier.padding(horizontal = SIDE)) {
                CompositionLocalProvider(LocalSnackbarDock provides dock) { snackbar() }
            }
            Box { fab() }
        }) { measurables, c ->
            val foot = FOOT.roundToPx() + windowInsets.getBottom(this)
            val bar = measurables[0].measure(c.copy(minHeight = 0))
            val main = measurables[1].measure(c.copy(minWidth = 0, minHeight = 0))
            // With no width to go across, as wide as the wider of the two.
            val side = SIDE.roundToPx()
            val w = if (c.hasBoundedWidth) c.maxWidth else maxOf(bar.width, main.width + 2 * side, c.minWidth)
            dock.below = foot + DRIPS.roundToPx()
            layout(w, main.height + foot) {
                val base = main.height
                bar.placeRelative(0, base - bar.height)
                main.placeRelativeWithLayer(w - main.width - side, base - main.height) {
                    if (bar.height > 0) {
                        translationY = -((1 - dock.out()) * (bar.height + GAP.roundToPx())).toFloat()
                    }
                }
            }
        }
    }
}

/** What a snackbar and the dock it stands in tell each other. */
internal class SnackbarDock {
    /** How far under the snackbar's foot the screen's is, and its drips' room, px: what it rides from besides its height. */
    var below = 0

    /** How far the snackbar is out, 1…0, read in a layer. */
    var out: () -> Double by mutableStateOf({ 1.0 })
}

/** The dock a snackbar stands in; null: none. */
internal val LocalSnackbarDock = staticCompositionLocalOf<SnackbarDock?> { null }

/** From the sides and the foot of the screen (the page's snackbar), and between the snackbar and the FAB over it (D15). */
private val SIDE = 16.dp
private val FOOT = 18.dp
private val GAP = 8.dp

/** The longest of the FAB's and the snackbar's drips: gone, nothing of them shows over the foot. */
private val DRIPS = 24.dp

/** Further than any body on the screen, px. */
private const val FAR = 100_000f
