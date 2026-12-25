package io.github.youndie.mutant.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.mutant.clock.heard
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.surface.BodyState
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.surface.mutantCleanZone
import io.github.youndie.mutant.surface.mutantPlaceKey
import io.github.youndie.mutant.surface.with
import io.github.youndie.mutant.theme.LocalMutantReduceMotion
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.type.LocalMutantTextRaster
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Pull-to-refresh (v1): a tongue of slime drawn out of the header above. Pulled down from the top of its [content], a
 * `btn` tongue grows from under the top edge — the page's short one (64 × 10, drips of 14) at 40 dp, its long one
 * (124 × 34, drips of 24 that let drops go) at 74 dp — and the content moves down with it. Let go past 74 dp, it calls
 * [onRefresh]; while [refreshing], the long tongue boils with [refreshingLabel] in it. When refreshing ends, a clean
 * `pill` with [doneLabel] stands for a second, then rides back up with the content.
 *
 * The design draws three frames; the gesture and the moves between them are designed here (D15): a finger's drag past
 * the content's top, through nested scroll, and a mouse's drag from wherever the content stands at its top, half the
 * distance dragged. Outside a drag the content glides, every frame of the screen clock, from where it stands to the
 * phase's gap — back up when let go short, to 74 dp when refreshing, to the pill's 52, back up after it — in 300 ms,
 * eased out. Under reduce motion every move is at once and the boil stands. A reader's custom action refreshes. Over its content stands the header's tear line (the tracking divider, [divider]), drawn over the
 * tongue as the page draws it: the tongue hangs 2 dp up into it.
 *
 * [key] seeds its body: by default its place in the composition and its body type (B-206), so two unkeyed ones are
 * two bodies and one keeps its body whatever its words or state; in a list, give it from the item's id.
 */
@Composable
public fun MutantPullToRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    refreshingLabel: String = "ОБНОВЛЯЕМ",
    doneLabel: String = "ОБНОВЛЕНО",
    key: String = mutantPlaceKey("ptr"),
    divider: Boolean = true,
    content: @Composable () -> Unit,
) {
    PullToRefreshBody(refreshing, onRefresh, modifier, refreshingLabel, doneLabel, key, content, divider = divider)
}

/** [MutantPullToRefresh]; a fixture stands it at [pull], at [done], or at [heat], and [hidden] hides its words. */
@Composable
internal fun PullToRefreshBody(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier,
    refreshingLabel: String,
    doneLabel: String,
    key: String,
    content: @Composable () -> Unit,
    divider: Boolean = true,
    pull: Float? = null,
    done: Boolean = false,
    heat: Double? = null,
    hidden: Boolean = false,
) {
    val clock = readMutantClock()
    val reduce = LocalMutantReduceMotion.current
    val slop = LocalViewConfiguration.current.touchSlop
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val refresh by rememberUpdatedState(onRefresh)
    // The gap the content stands under, dp, while held: where the pull took it up, plus the finger's half.
    var dragged by remember { mutableFloatStateOf(0f) }
    var holding by remember { mutableStateOf(false) }
    var atTop by remember { mutableStateOf(true) }
    val still = reduce || clock.frozen
    // Outside a drag the gap glides on the screen clock; a screen composed refreshing stands open from its first frame.
    val glide = remember { PullGlide(if (refreshing) REFRESH_AT else 0f) }
    Snapshot.withoutReadObservation {
        glide.follow(refreshing, clock.nowMs, if (holding) dragged else glide.at(clock.nowMs, still), still)
    }
    // Read by the gestures, which are set up once: always this composition's.
    val refreshingNow by rememberUpdatedState(refreshing)
    val stillNow by rememberUpdatedState(still)
    // The pill's second is the screen clock's; under reduce motion that clock stands, and the second is waited out.
    var waited by remember { mutableIntStateOf(0) }
    LaunchedEffect(glide.dones, still) {
        if (still && glide.pillStands()) {
            delay(DONE_MS.toLong())
            glide.endPill()
            waited++
        }
    }
    val doneShown = waited.let { glide.pill(clock.nowMs, still) }
    // Refreshing boils the tongue: pressed by the tongue itself, once its body listens (B-168).
    val boil = remember { MutableInteractionSource() }

    /** Where the content stands now, dp: a new pull takes it up from there, never from 0. */
    fun standing(): Float = if (holding) dragged else glide.at(clock.nowMs, stillNow)

    // Counts the pulls let go: what composition hears of a finger, with what comes and goes under the line.
    var pulls by remember { mutableIntStateOf(0) }

    /** A pull has begun, or goes on: what hangs is a tongue from here, grown out of the pill if that was there (B-248). */
    fun take(from: Float) {
        if (!holding) glide.pulled(clock.nowMs, from, stillNow)
        holding = true
    }

    fun letGo() {
        holding = false
        pulls++
        if (dragged >= REFRESH_AT && !refreshingNow) refresh()
        // From where it was let go: the next composition glides it to the phase's gap.
        glide.hold(dragged)
        dragged = 0f
    }
    val connection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    // Pushed back up while pulled: the tongue shortens before the content scrolls.
                    if (holding && available.y < 0 && dragged > 0) {
                        val d = (available.y / density / RESISTANCE).coerceAtLeast(-dragged)
                        dragged += d
                        return Offset(0f, d * RESISTANCE * density)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (consumed.y < 0) atTop = false
                    if (available.y > 0) atTop = true
                    if (source == NestedScrollSource.UserInput && available.y > 0 && !refreshingNow) {
                        val from = standing()
                        take(from)
                        dragged = (from + available.y / density * RESISTANCE).coerceAtMost(MAX_PULL)
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (holding) letGo()
                    return Velocity.Zero
                }
            }
        }
    val target =
        when {
            refreshing -> REFRESH_AT
            doneShown -> DONE_GAP
            else -> 0f
        }
    pulls
    if (!Snapshot.withoutReadObservation { holding }) glide.toward(target, clock.nowMs, still)
    val runs = glide.runs
    // What stands under the line now, by the finger, the glide and the clock. The placement and the layers read it on every
    // frame while it moves; composition hears of its phases alone (B-222). A glide started here is a new reader, so what
    // looked before composition started it looks again.
    val hang =
        remember(glide, clock, runs, doneShown, still, pull, done) {
            PullHang(
                clock,
                still,
                gapNow = {
                    when {
                        pull != null -> pull
                        done -> DONE_GAP
                        holding -> dragged
                        else -> glide.at(clock.nowMs, still)
                    }
                },
                moving = { (!holding && glide.moving(clock.nowMs, still)) || glide.coming(clock.nowMs, still) },
                hangs = { gap ->
                    when {
                        pull != null -> hung(gap, refreshing)
                        done -> Hung.Pill
                        else -> glide.hung(clock.nowMs, gap, still)
                    }
                },
                turns = { pull == null && !done && glide.turning(clock.nowMs, still) },
            )
        }
    // The pill's second ends on the clock, with nothing moving.
    if (doneShown && !still) clock.heard(runs, { true }) { glide.pillOver(clock.nowMs) }
    val phase = hang.heard { hang.phase() }
    val line = if (divider) (LINE * density).roundToInt() else 0
    Layout(
        content = {
            Box(Modifier.nestedScroll(connection)) { content() }
            // The line first in the list, last in the drawing: placed after the tongue, it lies over it.
            if (divider) MutantDivider(key = "0")
            if (phase.hangs) {
                Hanging(
                    hang,
                    phase,
                    refreshing,
                    refreshingLabel,
                    doneLabel,
                    key,
                    boil,
                    heat,
                    hidden,
                )
            }
        },
        modifier =
            modifier
                .semantics {
                    customActions = listOf(CustomAccessibilityAction(refreshingLabel) { refresh().let { true } })
                }.pointerInput(Unit) {
                    // A mouse drags nothing in Compose: the pull reads the pointer itself, from the content's top.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (down.type != PointerType.Mouse || !atTop || refreshingNow) return@awaitEachGesture
                        var pulling = false
                        var from = 0f
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            val p = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!p.pressed) break
                            val dy = p.position.y - down.position.y
                            if (!pulling && dy > slop) {
                                pulling = true
                                from = standing()
                            }
                            if (pulling) {
                                take(from)
                                dragged = (from + (dy - slop) / density * RESISTANCE).coerceIn(0f, MAX_PULL)
                                // The child's click is cancelled: its press was a pull.
                                p.consume()
                            }
                        }
                        if (pulling) letGo()
                    }
                },
    ) { measurables, c ->
        // No height at all (a scrolling column): the content's own; no width at all (a scrolling row): its own too.
        val g = (hang.gap() * density).roundToInt()
        val room = if (c.hasBoundedHeight) (c.maxHeight - g - line).coerceAtLeast(0) else Constraints.Infinity
        val body = measurables[0].measure(c.copy(minHeight = 0, maxHeight = room))
        val width = if (c.hasBoundedWidth) c.maxWidth else body.width
        val rule = if (divider) measurables[1].measure(Constraints.fixed(width, line)) else null
        val top = measurables.getOrNull(if (divider) 2 else 1)?.measure(Constraints())
        val height = body.height + g + line
        layout(width, if (c.hasBoundedHeight) height.coerceAtMost(c.maxHeight) else height) {
            body.place(0, line + g)
            top?.let {
                val x = (width - it.width) / 2
                it.place(x, hang.hung().top(line, g, density))
            }
            rule?.place(0, 0)
        }
    }
}

/** What hangs from the line, as composition builds it: what is there, and which of its two bodies. */
private data class PullPhase(
    /** Anything hangs at all: the gap is past [SHOWN_FROM], or the pill is there. */
    val hangs: Boolean,
    /** The pill is there, standing, coming or going back up. */
    val pill: Boolean,
    /** The tongue is becoming the pill, or the pill the tongue. */
    val morphs: Boolean,
    /** The pill is going back up into the line. */
    val leaves: Boolean,
)

/**
 * What hangs from the line at one moment, between the tongue and the pill: how far it is the pill ([pill]: 0 the tongue, 1
 * the pill), which tongue it is ([long], 0 the short one and 1 the long, drawn at [grown] of it), at how much of its size the
 * pill is ([whole]), and how much of the tongue's word shows ([word]). A turn starts from the one on the screen (B-248).
 */
internal data class Hung(
    val pill: Float,
    val long: Float,
    val grown: Float,
    val whole: Float,
    val word: Float,
) {
    /** The part of its body's size that it is drawn at. */
    val scale: Float get() = lerp(grown, whole, pill)

    /** Its body's own size, of which it is drawn at [scale]. */
    fun whole(
        pillW: Float,
        longH: Float,
    ): Size =
        Size(lerp(lerp(SHORT_W, LONG_W, long), pillW, pill), lerp(lerp(SHORT_H, longH, long), PILL_H.toFloat(), pill))

    fun size(
        pillW: Float,
        longH: Float,
    ): Size = whole(pillW, longH) * scale

    /** How much of the tongue's word shows over a move: it goes in the first half of the way to the pill. */
    val tongueWord: Float get() = word * (1f - 2 * pill).coerceIn(0f, 1f)

    /** How much of the pill's word shows: it comes in the second half, and goes in the first 40 % of the way back up. */
    val pillWord: Float get() = (2 * pill - 1f).coerceIn(0f, 1f) * (1f - (1f - whole) / .4f).coerceIn(0f, 1f)

    /** Where it hangs, px from the top, under a [line] px thick with the content [g] px under it. */
    fun top(
        line: Int,
        g: Int,
        density: Float,
    ): Int {
        // The tongue hangs 2 dp up into the line.
        val hang = line - (HANG * density).roundToInt()
        // The pill stands in the middle of the gap, and going back up it stays there as it shrinks, to meet the line as both
        // end; between the two the body goes from where the tongue hangs.
        val middle = line + (g - (PILL_H * whole * density).roundToInt()) / 2
        return lerp(hang.toFloat(), middle.toFloat(), pill).roundToInt()
    }

    /** On the way to [to], whose share of it is [f]. */
    fun toward(
        to: Hung,
        f: Float,
    ) = Hung(
        lerp(pill, to.pill, f),
        lerp(long, to.long, f),
        lerp(grown, to.grown, f),
        lerp(whole, to.whole, f),
        lerp(word, to.word, f),
    )

    companion object {
        /** The pill as it stands. */
        val Pill = Hung(1f, 1f, 1f, 1f, 0f)

        /** The long tongue as it stands while refreshing. */
        val Tongue = Hung(0f, 1f, 1f, 1f, 1f)
    }
}

/**
 * The tongue at [gap] dp, with its word while it is [refreshing]: as much of it as has [come], and as the tongue is the long one,
 * so that nothing of it shows where there is no room for it (B-265).
 */
internal fun hung(
    gap: Float,
    refreshing: Boolean,
    come: Float = 1f,
): Hung = tongueSize(gap, LONG_H).let { Hung(0f, it.f, it.grow, 1f, if (refreshing) it.f * come else 0f) }

/**
 * What hangs from the line at this moment: the [gap] the content stands under, dp, and what is in it ([hung]). Read where
 * it is drawn, on every frame while it moves (B-222).
 */
@Stable
private class PullHang(
    private val clock: io.github.youndie.mutant.clock.MutantClock,
    private val still: Boolean,
    private val gapNow: () -> Float,
    private val moving: () -> Boolean,
    private val hangs: (gap: Float) -> Hung,
    private val turns: () -> Boolean,
) {
    private fun runs(): Boolean = moving() || turns()

    private fun follow() {
        if (runs()) clock.frame
    }

    fun gap(): Float {
        follow()
        return gapNow()
    }

    fun hung(): Hung = hangs(gap())

    fun phase(): PullPhase {
        val g = gap()
        val now = hangs(g)
        val turning = turns()
        val shown = turning || (now.pill >= 1f && now.whole > 0f)
        return PullPhase(shown || g > SHOWN_FROM, shown, turning, !turning && shown && now.whole < 1f)
    }

    /** What [look] says of it, composed again only when it says something else. */
    @Composable
    fun <T> heard(look: () -> T): T = clock.heard(this, ::runs, look)

    /**
     * What [look] says of it at each hot tick, and with no running clock whenever it changes: what a body is built at (D6).
     * It stands through a glide's start, which falls between two ticks, and is looked at anew for another [run].
     */
    @Composable
    fun <T> built(
        run: Any?,
        look: () -> T,
    ): T {
        val lookNow = rememberUpdatedState(look)
        val built =
            remember(clock, still, run) {
                derivedStateOf {
                    if (still) {
                        lookNow.value()
                    } else {
                        clock.hotTick
                        Snapshot.withoutReadObservation { lookNow.value() }
                    }
                }
            }
        return built.value
    }
}

/**
 * The tongue at [hang]'s gap: from nothing at 16 dp to the page's short one at 40, its long one at 74, each number in
 * turn between. Its body is built at whole dp once per hot tick (D6; at every whole dp with no running clock) and stretched,
 * about its top, to the gap's exact size between, its outline and its drips their own (B-261): it grows with every frame, not
 * by steps, and is composed only for a tick that builds it anew. Short of the page's short one it is that one, scaled whole.
 */
@Composable
private fun Tongue(
    hang: PullHang,
    morphs: Boolean,
    boiling: Boolean,
    label: String,
    key: String,
    boil: MutableInteractionSource,
    heat: Double?,
    hidden: Boolean,
    pillW: Float,
    longH: Float,
    reads: Boolean,
) {
    val labelStyle =
        MutantTheme.textStyles
            .osd(LABEL_SIZE.sp)
            .copy(color = if (hidden) Color.Transparent else INK, platformStyle = LocalMutantTextRaster.current)
    // Under 40 dp the short tongue is scaled down whole: no body is built at a size the page never draws. Becoming the pill
    // (B-105) and out of it again, it has the shape of both: its drips are drawn back up as it goes.
    val built =
        hang.built(morphs to longH) {
            val now = hang.hung()
            val size = now.whole(pillW, longH)
            TongueBuilt(
                size.width.roundToInt().coerceAtLeast(MIN_BUILT),
                size.height.roundToInt().coerceAtLeast(MIN_BUILT),
                now.long,
                now.pill,
            )
        }
    val w = built.w
    val h = built.h
    val f = built.f
    val m = built.m
    Box(
        Modifier
            // Under 40 dp it is scaled whole.
            .graphicsLayer {
                val now = hang.hung().scale
                scaleX = now
                scaleY = now
                transformOrigin = TransformOrigin(.5f, 0f)
            }
            // Becoming the pill, it fades out, its drips outside its box with it.
            .then(if (morphs) Modifier.pullTongueFade { 1f - hang.hung().pill } else Modifier),
    ) {
        MutantSurface(
            MutantBody.Btn,
            key,
            Modifier.size(w.dp, h.dp),
            interactionSource = boil,
            heat = heat,
            profile =
                MutantBody.Btn.profile.with(
                    radius = lerp(lerp(SHORT_R, LONG_R, f), PILL_R, m).toDouble(),
                    overhang =
                        lerp(lerp(SHORT_OVER, LONG_OVER, f), 0f, m)
                            .roundToInt()
                            .toDouble(),
                    dripShare = if (f >= 1f) 1.0 else 0.0,
                    outline = OUTLINE,
                    marks = false,
                    mosaic = false,
                ),
            fitted = true,
            stretch = { hang.hung().whole(pillW, longH).let { Size(it.width / w, it.height / h) } },
        ) {
            if (reads) {
                Box(Modifier.size(w.dp, h.dp), contentAlignment = Alignment.Center) {
                    MutantText(
                        label,
                        Modifier.mutantCleanZone(),
                        style = labelStyle,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
    // After the body, whose effect then already collects [boil]: a press emitted before it is dropped (B-168). The
    // component's own effect pressed it, so refreshing started with no tongue hanging yet (by code, by a reader's
    // action) or a screen composed refreshing never boiled; only a tongue already pulled out did.
    LaunchedEffect(boil, boiling) {
        boil.emit(
            if (boiling) {
                PressInteraction.Press(Offset.Zero)
            } else {
                PressInteraction.Release(PressInteraction.Press(Offset.Zero))
            },
        )
    }
}

/**
 * Draws what it holds at [alpha], its child layers included, as far as a body inks past its box (B-168). A layer's
 * `ModulateAlpha` reaches only its own draws, and the body draws in a layer of its own since B-135: the tongue stood
 * opaque through its whole move into the pill, which then cut in on one frame.
 */
private fun Modifier.pullTongueFade(alpha: () -> Float): Modifier =
    drawWithContent {
        val reach = PULL_TONGUE_FADE_REACH.dp.toPx()
        drawIntoCanvas { canvas ->
            canvas.saveLayer(
                Rect(-reach, -reach, size.width + reach, size.height + reach),
                Paint().apply { this.alpha = alpha() },
            )
            drawContent()
            canvas.restore()
        }
    }

/**
 * The tongue's size at a gap: its body's [bodyWidth] × [bodyHeight], dp, drawn at [grow] of it, and [f], its share
 * of the way from the short tongue to the long one.
 */
internal class TongueSize(
    val bodyWidth: Float,
    val bodyHeight: Float,
    /** 0 for the short tongue (40 dp and under), 1 for the long one (74 and over). */
    val f: Float,
    /** How much of its body it has grown to: 0 at 16 dp, 1 from 40. */
    val grow: Float,
) {
    val width: Float get() = bodyWidth * grow
    val height: Float get() = bodyHeight * grow
}

/** The tongue's size at [gap] dp, with [longH] the long tongue's height. */

internal fun tongueSize(
    gap: Float,
    longH: Float,
): TongueSize {
    val f = ((gap - SHORT_AT) / (REFRESH_AT - SHORT_AT)).coerceIn(0f, 1f)
    val grow = ((gap - SHOWN_FROM) / (SHORT_AT - SHOWN_FROM)).coerceIn(0f, 1f)
    return TongueSize(lerp(SHORT_W, LONG_W, f), lerp(SHORT_H, longH, f), f, grow)
}

/** What the tongue's body is built at: whole dp, the short tongue's at the least. */
private data class TongueBuilt(
    val w: Int,
    val h: Int,
    val f: Float,
    /** How far it was the pill when built. */
    val m: Float,
)

/**
 * What hangs from the line: the tongue, the pill, or both while one becomes the other (B-105). One structure in every
 * phase, so neither body is built anew as the phases hand over: the pill's body under, the tongue over, and the words of
 * a move over both, at their size.
 */
@Composable
private fun Hanging(
    hang: PullHang,
    phase: PullPhase,
    refreshing: Boolean,
    refreshingLabel: String,
    doneLabel: String,
    key: String,
    boil: MutableInteractionSource,
    heat: Double?,
    hidden: Boolean,
) {
    val pillW = pillWidth(doneLabel).toFloat()
    val longH = longHeight(refreshingLabel)
    // The tongue's word stands in its body once it is all there and the body is built at the long tongue's size, which is at a
    // tick; until then it is over it, as in a move (B-265).
    val whole = hang.built(phase.morphs to longH) { hang.hung().tongueWord >= 1f }
    val reads = refreshing && whole && !phase.morphs
    Box(contentAlignment = Alignment.TopCenter) {
        if (phase.pill) PillBody(hang, phase, pillW, longH, doneLabel, key, hidden)
        if (!phase.pill || phase.morphs) {
            Tongue(hang, phase.morphs, refreshing, refreshingLabel, key, boil, heat, hidden, pillW, longH, reads)
        }
        if (phase.morphs || phase.leaves || (refreshing && !reads)) {
            PillWords(hang, pillW, longH, refreshingLabel, doneLabel, hidden, comes = refreshing && !phase.morphs)
        }
    }
}

/**
 * The words of a move over the bodies, at their size. Refreshing begun, the tongue's word [comes] in as the tongue becomes the
 * long one. It fades out in the first half of the move to the pill and the pill's comes in over the second, and the other way
 * back; going back up, the pill's fades in the first 40 %.
 */
@Composable
private fun PillWords(
    hang: PullHang,
    pillW: Float,
    longH: Float,
    refreshingLabel: String,
    doneLabel: String,
    hidden: Boolean,
    comes: Boolean,
) {
    val out = { hang.hung().tongueWord }
    val into = { hang.hung().pillWord }
    Box(
        Modifier.layout { m, _ ->
            val size = hang.hung().size(pillW, longH)
            val p = m.measure(Constraints.fixed(size.width.dp.roundToPx(), size.height.dp.roundToPx()))
            layout(p.width, p.height) { p.place(0, 0) }
        },
        contentAlignment = Alignment.Center,
    ) {
        // Coming in, it is composed with the frame it starts at, not a frame later.
        if (comes || hang.heard { out() > 0f }) {
            PillWord(
                refreshingLabel,
                hidden,
                out,
                Modifier.wrapContentSize(unbounded = true),
            )
        }
        if (hang.heard { into() > 0f }) PillWord(doneLabel, hidden, into)
    }
}

/** One word of a move, drawn at [alpha]. */
@Composable
private fun PillWord(
    label: String,
    hidden: Boolean,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) = MutantText(
    label,
    modifier,
    style = pillWords(hidden),
    maxLines = 1,
    softWrap = false,
    color = { if (hidden) Color.Transparent else INK.copy(alpha = alpha()) },
)

/**
 * The pill: standing, the page's clean pill, 28 dp, its label 14 dp in. While the tongue becomes it, it has the shape the
 * tongue over it has, its corners rounding from the tongue's 7 dp to its own; going back up, it shrinks about its top into
 * the line and is gone as the gap closes. Its words stand in it only while it stands. Moving, its body is built at whole dp
 * once per hot tick and scaled between.
 */
@Composable
private fun PillBody(
    hang: PullHang,
    phase: PullPhase,
    pillW: Float,
    longH: Float,
    label: String,
    key: String,
    hidden: Boolean,
) {
    val standing = !phase.morphs && !phase.leaves
    val size = { hang.hung().size(pillW, longH) }
    val built =
        hang.built(Triple(phase, pillW, longH)) {
            val scale = hang.hung().scale.coerceAtLeast(LEAST_SCALE)
            val now = size() * (if (phase.morphs) maxOf(LEAST_GROWING / scale, 1f) else 1f)
            BuiltShape(
                maxOf(now.width.roundToInt(), MIN_BUILT),
                maxOf(now.height.roundToInt(), MIN_BUILT),
                if (phase.morphs) hang.hung().let { lerp(lerp(SHORT_R, LONG_R, it.long), PILL_R, it.pill) } else null,
            )
        }
    Box(
        if (standing) {
            Modifier
        } else {
            Modifier.graphicsLayer {
                val now = size()
                scaleX = now.width / built.w
                scaleY = now.height / built.h
                transformOrigin = TransformOrigin(.5f, 0f)
            }
        },
    ) {
        MutantSurface(
            MutantBody.Pill,
            "$key-done",
            Modifier.size(built.w.dp, built.h.dp),
            state = BodyState.Success,
            profile =
                built.r?.let { MutantBody.Pill.profile.with(radius = it.toDouble()) }
                    ?: MutantBody.Pill.profile,
            fitted = true,
        ) {
            if (standing) {
                Box(Modifier.padding(start = PILL_PAD.dp).height(PILL_H.dp), contentAlignment = Alignment.CenterStart) {
                    MutantText(
                        label,
                        Modifier.mutantCleanZone(),
                        style = pillWords(hidden),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** What the pill's body is built at: whole dp, at least [MIN_BUILT], and its corners' radius, null for its own. */
private data class BuiltShape(
    val w: Int,
    val h: Int,
    val r: Float?,
)

/** The pill's label style: the OSD face, black in both themes. */
@Composable
private fun pillWords(hidden: Boolean) =
    MutantTheme.textStyles
        .osd(LABEL_SIZE.sp)
        .copy(
            color = if (hidden) Color.Transparent else INK,
            platformStyle = LocalMutantTextRaster.current,
        )

/**
 * The pill's width, dp, as Chrome makes it: the label's own width, unrounded, and the padding, rounded once. A box around
 * the label's rounded-up width was a pixel wider.
 */
@Composable
private fun pillWidth(label: String): Int {
    val measured = rememberTextMeasurer().measure(label, pillWords(false), maxLines = 1, softWrap = false)
    val width =
        with(androidx.compose.ui.platform.LocalDensity.current) { measured.multiParagraph.maxIntrinsicWidth.toDp() }
    return (width.value + 2 * PILL_PAD).roundToInt()
}

/** The long tongue's height, dp: 34, or its word's line and 7 dp of room either side if that is taller (font scale 2). */
@Composable
private fun longHeight(label: String): Float {
    val word =
        with(androidx.compose.ui.platform.LocalDensity.current) {
            rememberTextMeasurer()
                .measure(label, pillWords(false), maxLines = 1)
                .size.height
                .toDp()
                .value
        }
    return maxOf(LONG_H, word + 2 * LABEL_ROOM).roundToInt().toFloat()
}

/**
 * The gap outside a drag, dp, on the screen clock: from where it stood to the phase's gap (0, the long tongue's 74,
 * the pill's 52) along an eased-out cubic over [GLIDE_MS], taken up from wherever it is when the phase changes again,
 * so no hand-over jumps. With [still] (reduce motion, a frozen clock) it stands at the phase's gap at once. It also
 * marks, as composition sees refreshing end, when the pill came, and turns what hangs from the tongue into the pill and back
 * ([hung]), from what is on the screen, over [MORPH_MS].
 */
internal class PullGlide(
    start: Float,
) {
    private var from = start
    var to = start
        private set
    private var since = Double.NaN
    private var seen: Boolean? = null
    private var doneAt = Double.NaN

    /** Counts what composition has set going: the glides, and the pill's coming and going. */
    var runs = 0
        private set

    /** How many times refreshing has ended: the pill's count, which a still clock's wait is keyed on. */
    var dones = 0
        private set

    /** Going back up from the pill: it rides up with the content. */
    var riding = false
        private set

    // When refreshing was last seen to begin; NaN: it was so from the first, or begun under the pause.
    private var askedAt = Double.NaN

    // What hung when it last turned, and when that was; NaN: it has not, or has been let go of.
    private var turnedFrom = Hung.Pill
    private var turnedAt = Double.NaN

    /**
     * From composition, with the content at [gap]: refreshing seen to end marks the pill, at that frame, without writing
     * state; begun, it brings the tongue's word in, and while any of the pill shows, it turns that back into the tongue.
     */
    fun follow(
        refreshing: Boolean,
        now: Double,
        gap: Float,
        still: Boolean,
    ) {
        val was = seen
        if (was == refreshing) return
        val shown = hung(now, gap, still)
        seen = refreshing
        if (refreshing) {
            doneAt = Double.NaN
            riding = false
            askedAt = if (still) Double.NaN else now
            runs++
            if (shown.pill * shown.whole > LEAST_SCALE) turn(shown, now)
        } else if (was == true) {
            doneAt = now
            dones++
            turn(shown, now)
        }
    }

    /** A finger has taken the content at [gap]: the pill, if any of it shows, turns into the tongue it pulls. */
    fun pulled(
        now: Double,
        gap: Float,
        still: Boolean,
    ) {
        if (doneAt.isNaN() && !riding) return
        val shown = hung(now, gap, still)
        doneAt = Double.NaN
        riding = false
        // Long gone up into the line, it leaves nothing to grow the tongue from.
        if (shown.whole > LEAST_SCALE) turn(shown, now)
    }

    private fun turn(
        shown: Hung,
        now: Double,
    ) {
        turnedFrom = shown
        turnedAt = now
        runs++
    }

    /** Whether the tongue's word is on its way in, over [GLIDE_MS] from when refreshing began (B-265). */
    fun coming(
        now: Double,
        still: Boolean,
    ): Boolean = !still && now - askedAt < GLIDE_MS

    private fun come(
        now: Double,
        still: Boolean,
    ): Float = if (coming(now, still)) easeOut((now - askedAt) / GLIDE_MS).toFloat() else 1f

    /** Whether what hangs is on its way from the tongue to the pill or back. */
    fun turning(
        now: Double,
        still: Boolean,
    ): Boolean = !still && now - turnedAt < MORPH_MS

    /** What hangs from the line at [now], over the content at [gap]. */
    fun hung(
        now: Double,
        gap: Float,
        still: Boolean,
    ): Hung {
        val pill = !doneAt.isNaN()
        if (!turning(now, still)) {
            return when {
                pill -> Hung.Pill

                // Its second over, the pill goes back up with the content, drawn into the line as the gap closes.
                riding -> Hung.Pill.copy(whole = (gap / DONE_GAP).coerceIn(0f, 1f))

                else -> hung(gap, seen == true, come(now, still))
            }
        }
        val to =
            when {
                // The tongue it was stays under the pill it becomes.
                pill -> turnedFrom.copy(pill = 1f, whole = 1f)

                // Refreshing again, it is the long tongue from the start, its word and drips with it, as the gap opens to it.
                seen == true -> Hung.Tongue.copy(whole = turnedFrom.whole)

                // Under a finger, the tongue of the gap at every moment.
                else -> hung(gap, false).copy(whole = turnedFrom.whole)
            }
        return turnedFrom.toward(to, easeOut((now - turnedAt) / MORPH_MS).toFloat())
    }

    /** The pill stands: its second on the running clock, or, [still], until [endPill] once it has been waited out. */
    fun pill(
        now: Double,
        still: Boolean,
    ): Boolean {
        if (doneAt.isNaN()) return false
        if (still) return true
        if (now - doneAt < DONE_MS) return true
        doneAt = Double.NaN
        return false
    }

    /** Whether the pill's second on the running clock is over at [now]. */
    fun pillOver(now: Double): Boolean = doneAt.isNaN() || now - doneAt >= DONE_MS

    /** The pill came and has not yet gone. */
    fun pillStands(): Boolean = !doneAt.isNaN()

    /** A still clock's second, waited out: the pill goes. */
    fun endPill() {
        doneAt = Double.NaN
    }

    /** Held at [gap] by a finger, or let go there. */
    fun hold(gap: Float) {
        from = gap
        to = gap
        since = Double.NaN
        riding = false
    }

    /** Glides to [target] from where it stands at [now]; a target it already has changes nothing. */
    fun toward(
        target: Float,
        now: Double,
        still: Boolean,
    ) {
        if (target == to) return
        val at = at(now, still)
        riding = to == DONE_GAP && target == 0f
        from = at
        to = target
        since = now
        runs++
    }

    fun at(
        now: Double,
        still: Boolean,
    ): Float {
        if (still || since.isNaN()) return to
        val p = ((now - since) / GLIDE_MS).coerceIn(0.0, 1.0)
        return from + (to - from) * easeOut(p).toFloat()
    }

    fun moving(
        now: Double,
        still: Boolean,
    ): Boolean = !still && !since.isNaN() && now - since < GLIDE_MS
}

/** The eased-out cubic, `1 − (1 − p)³`: fastest as it leaves, at rest as it lands. */
internal fun easeOut(p: Double): Double = 1 - (1 - p) * (1 - p) * (1 - p)

private fun lerp(
    a: Float,
    b: Float,
    f: Float,
) = a + (b - a) * f

/** The page's frames: the short tongue under a 40 dp gap, the long one under 74, the pill in the middle of 52. */
private const val SHORT_AT = 40f
internal const val REFRESH_AT = 74f
internal const val DONE_GAP = 52f
private const val SHORT_W = 64f
private const val SHORT_H = 10f
private const val SHORT_R = 5f
private const val SHORT_OVER = 14f
private const val LONG_W = 124f
private const val LONG_H = 34f
private const val LONG_R = 7f
private const val LONG_OVER = 24f
private const val OUTLINE = 2.5
private const val HANG = 2
private const val LINE = 2
private const val PILL_H = 28
private const val PILL_PAD = 14
private const val LABEL_SIZE = 18

/** The room the long tongue keeps above and below its word: (34 − 20) / 2 at font scale 1. */
private const val LABEL_ROOM = 7f

/** The labels' black: the page's literal `#05060c` in both themes. */
private val INK = Color(0xFF05060C)

/** Designed here: half the distance dragged; the tongue grows out of nothing from 16 dp; up to 120 dp. */
private const val RESISTANCE = .5f
internal const val SHOWN_FROM = 16f
internal const val MAX_PULL = 120f

/** Designed here: the pill stands a second, and every move between the phases' gaps takes 300 ms, eased out. */
internal const val DONE_MS = 1000.0
internal const val GLIDE_MS = 300.0

/** Designed here (B-105): the tongue becomes the pill over the glide to the pill's gap, eased out with it. */
internal const val MORPH_MS = GLIDE_MS

/** The pill's corner: half its height (the `pill` body's radius, 99, comes to that). */
private const val PILL_R = PILL_H / 2f

/** How far past its box a body can ink, dp: the surface's own reach (drips, shadow, slip, outline). */
private const val PULL_TONGUE_FADE_REACH = 64

/** Growing out of the line into the tongue again, the pill is built at no less of its size: a body of 4 dp drawn at 60 is all outline. */
private const val LEAST_GROWING = .5f

/** The least part of its size a body is seen at: under it nothing shows, and nothing grows out of it. */
private const val LEAST_SCALE = .01f

/** The smallest a body is built at, dp; under it, it is scaled. */
private const val MIN_BUILT = 4
