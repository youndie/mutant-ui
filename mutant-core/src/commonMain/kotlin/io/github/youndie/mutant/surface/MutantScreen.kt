package io.github.youndie.mutant.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.IntSize
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.tokens.MutantColors
import kotlin.math.max

/**
 * A screen's content slot, keyed by the [screen] it shows (B-180, B-242): when [screen] changes, the old content leaves
 * the composition at once, its words and icons with it, and an 8 dp mosaic stands over each of its bodies' places for
 * 80 ms, as over any body that leaves. Then [content], composed anew in the change's own frame, tunes in as [MutantAppear]
 * does — a 16 dp mosaic over each body, an 8 dp mosaic, then the finished screen with its words and icons, 320 ms in three
 * steps, 400 ms in all. Nothing slides and no frame shows the two screens together. The time counts from the composition
 * that sees the new [screen], which is the one where a [io.github.youndie.mutant.components.MutantNavigationBar]'s
 * pill, a [io.github.youndie.mutant.components.MutantTabs]' bar or a [io.github.youndie.mutant.components.MutantChip]'s pour
 * starts for the same pick: the old screen begins to leave on the frame what chose the new one starts to move. Changed again
 * while the old one leaves, it leaves once, for the last chosen; changed while the new one is still a mosaic, the next takes
 * its place with none before it. A screen of words alone has no body to leave a mosaic, and goes in one frame. Under reduce
 * motion, and on a clock that stands, the new screen shows finished at once.
 *
 * It knows the screens it has itself shown: put one [MutantScreen] around the place where they change, not one inside each.
 *
 * Composed for the first time, it tunes in too, as any body appearing does: a tab composed only while it is shown tunes
 * in on every visit, with no key of its own to change.
 *
 * [screen] is any value with an `equals`: a destination, a tab's index, a filter. The bodies inside it that take no key
 * of their own are seeded by their place, which counts [screen]'s `hashCode` (B-206): a string or a number gives them
 * the same shapes on every visit and every run, a value hashed by identity new ones on every run. Keep the control that picks the screen
 * outside: everything inside tunes in, a navigation bar included. The content's state is the screen's own and goes with
 * it; keep what must survive the visit above, or in a `SaveableStateHolder`. [MutantAppear]s inside it tune in with it,
 * their bodies drawn by the screen's mosaic.
 *
 * The content stands in a box that passes its minimum size on, as [androidx.compose.foundation.layout.Box] with
 * `propagateMinConstraints`.
 */
@Composable
public fun MutantScreen(
    screen: Any?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val clock = readMutantClock()
    val still = tuneStands(clock)
    val group = LocalMutantMorphGroup.current
    val old = remember { MutantOldScreen() }
    val now = clock.nowMs
    Snapshot.withoutReadObservation { old.follow(screen, now, still) }
    key(screen) {
        val tune = remember { MutantTune(visible = true, now = max(now, old.until), play = true) }
        tune.bud = remember(group) { tune.budIn(group, now) }
        Snapshot.withoutReadObservation { tune.follow(visible = true, now, still) }
        MutantTuned(tune, modifier, old = old, content = content)
    }
}

/** How long the old screen's mosaic stands: leaving's first step. */
internal const val OLD_SCREEN_MS: Double = TUNE_OUT_MS / TUNE_OUT_STEPS

/**
 * What a [MutantScreen] showed before its screen changed (B-242): the places of its bodies, as they were drawn last, for
 * their mosaic. The bodies themselves are out of the composition. Followed from composition, without writing state.
 */
internal class MutantOldScreen {
    private class Slot(
        val body: MutantTunedBody,
        /** From the corner of what the screen stands in, px. */
        val at: Offset,
        val size: IntSize,
        /** What of it was to be seen, in the same coordinates. */
        val seen: Rect,
    )

    private var screen: Any? = Unset
    private var bodies: MutantTuneBodies? = null
    private var tune: MutantTune? = null
    private var slots = emptyList<Slot>()

    /** Till when the old screen leaves, on the clock's time. */
    var until = Double.NEGATIVE_INFINITY
        private set

    /** The screen shown now draws through [tune], and its bodies are in [bodies]. */
    fun shows(
        bodies: MutantTuneBodies,
        tune: MutantTune,
    ) {
        this.bodies = bodies
        this.tune = tune
    }

    fun follow(
        screen: Any?,
        now: Double,
        still: Boolean,
    ) {
        if (screen == this.screen) return
        val first = this.screen === Unset
        this.screen = screen
        // One that has shown nothing yet has nothing to leave: the one before it goes on leaving for the next.
        if (first || (!still && now < until)) return
        slots = if (still || tune?.look(now, still) != MutantTuneLook.Whole) emptyList() else drawn()
        until = if (slots.isEmpty()) Double.NEGATIVE_INFINITY else now + OLD_SCREEN_MS
    }

    /** The slots the screen's bodies are drawn in, the larger first, as [drawTuneMosaics] has them. */
    private fun drawn(): List<Slot> {
        val host = bodies?.host?.takeIf { it.isAttached } ?: return emptyList()
        val place = host.parentLayoutCoordinates ?: host
        val root = host.findRootCoordinates()
        return bodies
            ?.bodies
            .orEmpty()
            .mapNotNull { body ->
                val c = body.coords?.takeIf { it.isAttached && it.findRootCoordinates() == root }
                if (c == null || body.within?.empty == true) return@mapNotNull null
                val seen = place.localBoundingBoxOf(c)
                if (seen.isEmpty) null else Slot(body.left(), place.localPositionOf(c, Offset.Zero), c.size, seen)
            }.sortedByDescending { it.size.width.toLong() * it.size.height }
    }

    /** The old screen's mosaic, drawn by the new one's [host], which may stand elsewhere in the same place. */
    fun DrawScope.draw(
        host: LayoutCoordinates?,
        colors: MutantColors,
    ) {
        if (host?.isAttached != true) return
        val from = host.parentLayoutCoordinates?.let { host.localPositionOf(it, Offset.Zero) } ?: Offset.Zero
        translate(from.x, from.y) {
            for (s in slots) {
                clipRect(s.seen.left, s.seen.top, s.seen.right, s.seen.bottom) {
                    translate(s.at.x, s.at.y) {
                        drawTuneMosaic(s.body, s.size.width / density, s.size.height / density, TUNE_FINE_DP, colors)
                    }
                }
            }
        }
    }

    private object Unset
}
