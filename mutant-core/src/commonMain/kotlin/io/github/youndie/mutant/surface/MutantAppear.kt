package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.theme.LocalMutantColors
import io.github.youndie.mutant.theme.LocalMutantReduceMotion

/**
 * Shows [content] tuning in as it appears and stepping out as it leaves (`tune-in`, the designer's answer 1): composed
 * with [visible] true, or when [visible] becomes true, every body in it shows a 16 dp mosaic over its slot, then an 8 dp
 * mosaic, then itself, over 320 ms in three steps, and the words and icons appear with the finished bodies on the third
 * step. When [visible] becomes false, the bodies show the 8 dp mosaic, then nothing, over 160 ms, and then [content]
 * leaves the composition; while it leaves it answers no pointer, no key and no reader. Turned back half-way, it goes on
 * from the picture it shows. The steps keep to the screen's clock whatever `steppedMotion` says, as they are a picture
 * sequence, not a movement; under reduce motion it shows the finished frame at once and leaves at once.
 *
 * This is how a [io.github.youndie.mutant.components.MutantCard], a
 * [io.github.youndie.mutant.components.MutantEmptyState] or a [io.github.youndie.mutant.components.MutantSearchResult]
 * appears, and how a [io.github.youndie.mutant.components.MutantCocoon] hands over to what it stood for:
 * `if (loading) MutantCocoon(…) else MutantAppear { MutantCard(…) }`. The cocoon goes in one frame, as an old screen
 * does (the designer's answer 2), and the card tunes in. A component the consumer takes straight out of the composition
 * cannot step out: only content kept here with [visible] false can. Content without a body shows nothing until the third
 * step. A lazy list's rows are better left out of it: each would tune in again whenever it scrolls into view.
 *
 * **In a [MutantMorphGroup]** it buds instead (B-237), where the content is one body and another body of the group stands beside
 * its place, within a neck's reach (1.6 of the group's spacing), or has the [MutantMorphKey] that [from] names, however far off:
 * the body starts inside that neighbour, runs to its slot over 330 ms joined to it by a neck, and the neck tears or stays as any in
 * the group does. Its slot is laid out from the first frame; its words come, and it takes presses and keys, once it is home. When
 * [visible] becomes false it goes back into the neighbour the same way, and turned back half-way it goes on from where it is.
 * The bodies joined to that neighbour, each to the next, go to where the layout moves them as the new one grows, and back as it goes.
 * Several from one neighbour set out 40 ms apart. The nearest neighbour is taken where [from] names none. A body with no neighbour
 * to come out of, over one, or without slime (disabled, a clean success) tunes in as above, and so does content composed together
 * with its neighbours, content of more than one body, or words that stand free. Taken straight out of the composition it goes in
 * one frame, as anywhere: there is no content left to draw on its way.
 *
 * The content stands in a box that passes its minimum size on, as [Box] with `propagateMinConstraints`.
 */
@Composable
public fun MutantAppear(
    visible: Boolean = true,
    modifier: Modifier = Modifier,
    from: Any? = null,
    content: @Composable () -> Unit,
) {
    val clock = readMutantClock()
    val still = tuneStands(clock)
    val group = LocalMutantMorphGroup.current
    val tune = remember { MutantTune(visible, clock.nowMs, play = true) }
    val bud = remember(group) { tune.budIn(group, clock.nowMs) }
    tune.bud = bud
    bud?.named = from
    // What stands beside it is asked for the moment; the composition is not to hear of what changes there.
    Snapshot.withoutReadObservation { tune.follow(visible, clock.nowMs, still) }
    if (!tune.composed(clock, still)) return
    MutantTuned(tune, modifier, leaving = !visible, content = content)
}

/**
 * The way by which a body of [group] may come out of its neighbour (B-237); null outside a group. One that finds itself in
 * another group stays as it is: only a tune that begins here is asked whether it buds.
 */
internal fun MutantTune.budIn(
    group: MorphGroup?,
    now: Double,
): MutantBud? = group?.let { MutantBud(group).apply { if (begins(now)) ask(now) } }

/** Whether a tune shows its end at once: under reduce motion, and on a clock that is frozen, paused or held. */
@Composable
internal fun tuneStands(clock: MutantClock): Boolean =
    LocalMutantReduceMotion.current || clock.frozen || clock.paused || clock.holds > 0

/**
 * Whether the body is still to be composed: false once it has left. Read from composition; while a run is under way it
 * subscribes to the clock's frames through a derived state, so the composition hears of the leaving's end alone.
 */
@Composable
internal fun MutantTune.composed(
    clock: MutantClock,
    still: Boolean,
): Boolean {
    val stillNow by rememberUpdatedState(still)
    val later =
        remember(this, clock) {
            derivedStateOf {
                clock.frame
                !gone(clock.nowMs, stillNow)
            }
        }
    if (running(clock.nowMs, still)) later.value
    return !gone(clock.nowMs, still)
}

/**
 * The tuning host: draws [content] as [tune] says at each frame — the bodies registered inside it as mosaics
 * ([drawTuneMosaics]), the content whole, or nothing ([mutantTuneDraw]). [leaving] takes its pointer, keys and
 * semantics away, unless [deafLeaving] is false: a component that answers for its own content while it leaves (the
 * dialog, whose actions go disabled as it closes) still passes [leaving], since its change is what redraws the host when
 * the tune turns. For [MutantAppear], and for a component that keeps its own visibility (the tooltip's popup, the
 * dialog's window). [old]: what stood here before, drawn while [tune] waits for it to leave (B-242).
 */
@Composable
internal fun MutantTuned(
    tune: MutantTune,
    modifier: Modifier = Modifier,
    leaving: Boolean = false,
    deafLeaving: Boolean = true,
    old: MutantOldScreen? = null,
    content: @Composable () -> Unit,
) {
    val clock = readMutantClock()
    val still = tuneStands(clock)
    val colors = LocalMutantColors.current
    // B-180: a host inside another registers its bodies with the outer one too, which draws them while it tunes.
    val outer = LocalMutantTuneBodies.current
    val bodies = remember(outer) { MutantTuneBodies(outer) }
    bodies.bud = tune.bud
    bodies.group = LocalMutantMorphGroup.current
    bodies.tuning = { tune.hides(clock, still) }
    bodies.gone = { tune.look(clock.nowMs, still) == MutantTuneLook.Nothing }
    old?.shows(bodies, tune)
    val deaf =
        if (leaving && deafLeaving) {
            Modifier
                .clearAndSetSemantics {}
                .onPreviewKeyEvent { true }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
        } else {
            Modifier
        }
    Box(
        modifier
            .then(deaf)
            .then(tune.bud?.let { Modifier.untilHome(it, clock) } ?: Modifier)
            .onGloballyPositioned {
                bodies.host = it
                bodies.placed(clock.nowMs)
            }.mutantTuneDraw(tune, clock, still, { old?.run { draw(bodies.host, colors) } }) { side ->
                drawTuneMosaics(bodies, side, colors)
            },
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalMutantTuneBodies provides bodies) { content() }
    }
}

/** A body on its way out of its neighbour takes no press and no key before it is home. */
private fun Modifier.untilHome(
    bud: MutantBud,
    clock: MutantClock,
): Modifier =
    onPreviewKeyEvent { bud.travels(clock.nowMs) }
        .pointerInput(bud, clock) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (bud.travels(clock.nowMs)) event.changes.forEach { it.consume() }
                }
            }
        }

/** Whether [this] shows something else than the finished body now; while it runs, its reader hears of every frame. */
internal fun MutantTune.hides(
    clock: MutantClock,
    still: Boolean,
): Boolean {
    val now = clock.nowMs
    if (running(now, still)) clock.frame
    return look(now, still) != MutantTuneLook.Whole
}

/** [MutantTuneBodies.hidden] for a composition, which hears of the bodies' coming alone and of no frame before it (B-237). */
@Composable
internal fun MutantTuneBodies.hidesNow(clock: MutantClock): Boolean {
    val later =
        remember(this, clock) {
            derivedStateOf {
                clock.frame
                hidden
            }
        }
    return Snapshot.withoutReadObservation { hidden }.also { if (it) later.value }
}

/**
 * Draws what it modifies as [tune] says at each frame: whole, nothing, or [mosaics] with the blocks' side in dp. Under
 * the mosaics the content is still drawn, into an empty clip, so its bodies are built and ready for the third step. While
 * a run is under way it is drawn on every frame, so each step lands on its frame; done, it reads nothing of the clock.
 * While [tune] waits, [before] is drawn over content built the same way.
 */
internal fun Modifier.mutantTuneDraw(
    tune: MutantTune,
    clock: MutantClock,
    still: Boolean,
    before: DrawScope.() -> Unit = {},
    mosaics: DrawScope.(side: Int) -> Unit,
): Modifier =
    drawWithContent {
        val now = clock.nowMs
        if (tune.running(now, still)) clock.frame
        when (val look = tune.look(now, still)) {
            MutantTuneLook.Whole -> {
                drawContent()
            }

            MutantTuneLook.Nothing -> {}

            MutantTuneLook.Waiting -> {
                clipRect(0f, 0f, 0f, 0f) { this@drawWithContent.drawContent() }
                before()
            }

            MutantTuneLook.Coarse, MutantTuneLook.Fine -> {
                clipRect(0f, 0f, 0f, 0f) { this@drawWithContent.drawContent() }
                mosaics(if (look == MutantTuneLook.Coarse) TUNE_COARSE_DP else TUNE_FINE_DP)
            }
        }
    }
