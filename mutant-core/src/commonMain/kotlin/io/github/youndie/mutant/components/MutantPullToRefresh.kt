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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import io.github.youndie.mutant.surface.LocalMutantSizeRuns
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
    glide.follow(refreshing, clock.nowMs)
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
                        holding = true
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
                moving = { !holding && glide.moving(clock.nowMs, still) },
                // After its second the pill goes back up with the content, drawn back into the line as the gap closes.
                riding = { pull == null && !done && !holding && !doneShown && glide.riding },
                // B-105: refreshing over, the tongue becomes the pill over [MORPH_MS] as the content glides up to its gap.
                sinceDone = {
                    if (pull != null || done || still || !doneShown) Double.NaN else glide.sinceDone(clock.nowMs)
                },
                pill = pull == null && (done || doneShown),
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
                                holding = true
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
                it.place(x, hang.top(line, g, density))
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
    /** The tongue is becoming the pill. */
    val morphs: Boolean,
    /** The pill is going back up into the line. */
    val leaves: Boolean,
)

/**
 * What hangs from the line at this moment: the [gap] the content stands under, dp, how far the tongue has become the pill
 * ([morph]) and the pill has gone back up ([exit]). Read where it is drawn, on every frame while it moves (B-222).
 */
@Stable
private class PullHang(
    private val clock: io.github.youndie.mutant.clock.MutantClock,
    private val still: Boolean,
    private val gapNow: () -> Float,
    private val moving: () -> Boolean,
    private val riding: () -> Boolean,
    private val sinceDone: () -> Double,
    private val pill: Boolean,
) {
    private fun morphing(): Boolean = sinceDone() < MORPH_MS

    private fun runs(): Boolean = moving() || morphing()

    private fun follow() {
        if (runs()) clock.frame
    }

    fun gap(): Float {
        follow()
        return gapNow()
    }

    /** 1 where nothing becomes the pill. */
    fun morph(): Float {
        follow()
        val since = sinceDone()
        return if (since.isNaN()) 1f else easeOut((since / MORPH_MS).coerceIn(0.0, 1.0)).toFloat()
    }

    /** Going back up, how far the pill has been drawn into the line: 0 at the pill's gap, 1 as the gap closes. */
    fun exit(): Float {
        val g = gap()
        return if (riding() && g > 0f) (1f - g / DONE_GAP).coerceIn(0f, 1f) else 0f
    }

    fun phase(): PullPhase {
        val g = gap()
        val shown = pill || (riding() && g > 0f)
        return PullPhase(shown || g > SHOWN_FROM, shown, shown && morph() < 1f, exit() > 0f)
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

    /** Where it hangs, px from the top, under a [line] px thick with the content [g] px under it. */
    fun top(
        line: Int,
        g: Int,
        density: Float,
    ): Int {
        // The tongue hangs 2 dp up into the line.
        val hang = line - (HANG * density).roundToInt()
        if (!phase().pill) return hang
        // The pill stands in the middle of the gap; becoming it, the body comes down from where the tongue hangs.
        val middle = line + (g - (PILL_H * density).roundToInt()) / 2
        val morph = morph()
        val exit = exit()
        return when {
            morph < 1f -> lerp(hang.toFloat(), middle.toFloat(), morph).roundToInt()

            // Going back up it stays in the middle of the closing gap as it shrinks, and meets the line as both end.
            exit > 0f -> line + (g - (PILL_H * (1f - exit) * density).roundToInt()) / 2

            else -> middle
        }
    }
}

/**
 * The tongue at [hang]'s gap: from nothing at 16 dp to the page's short one at 40, its long one at 74, each number in
 * turn between. Its body is built at whole dp once per hot tick (D6; at every whole dp with no running clock) and scaled,
 * about its top, to the gap's exact size between: it grows with every frame, not by steps, and is composed only for a
 * tick that builds it anew.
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
) {
    val labelStyle =
        MutantTheme.textStyles
            .osd(LABEL_SIZE.sp)
            .copy(color = if (hidden) Color.Transparent else INK, platformStyle = LocalMutantTextRaster.current)
    // Becoming the pill (B-105), it takes the pill's shape, whole: its drips are drawn back up as it goes.
    val size = {
        if (morphs) {
            val m = hang.morph()
            TongueSize(lerp(LONG_W, pillW, m), lerp(longH, PILL_H.toFloat(), m), 1f, 1f)
        } else {
            tongueSize(hang.gap(), longH)
        }
    }
    // Under 40 dp the short tongue is scaled down whole: no body is built at a size the page never draws.
    val built =
        hang.built(morphs to longH) {
            val now = size()
            TongueBuilt(
                now.bodyWidth.roundToInt(),
                now.bodyHeight.roundToInt(),
                now.f,
                if (morphs) hang.morph() else null,
            )
        }
    val w = built.w
    val h = built.h
    val f = built.f
    val m = built.m
    Box(
        Modifier
            // Between ticks, and under 40 dp, the body built is scaled to the gap's exact size.
            .graphicsLayer {
                val now = size()
                scaleX = now.width / w
                scaleY = now.height / h
                transformOrigin = TransformOrigin(.5f, 0f)
            }
            // Becoming the pill, it fades out, its drips outside its box with it.
            .then(if (morphs) Modifier.pullTongueFade { 1f - hang.morph() } else Modifier),
    ) {
        // The box above stretches it between the ticks it is built at.
        CompositionLocalProvider(LocalMutantSizeRuns provides false) {
            MutantSurface(
                MutantBody.Btn,
                key,
                Modifier.size(w.dp, h.dp),
                interactionSource = boil,
                heat = heat,
                profile =
                    MutantBody.Btn.profile.with(
                        radius = (if (m != null) lerp(LONG_R, PILL_R, m) else lerp(SHORT_R, LONG_R, f)).toDouble(),
                        overhang =
                            (if (m != null) lerp(LONG_OVER, 0f, m) else lerp(SHORT_OVER, LONG_OVER, f))
                                .roundToInt()
                                .toDouble(),
                        dripShare = if (f >= 1f) 1.0 else 0.0,
                        outline = OUTLINE,
                        marks = false,
                        mosaic = false,
                    ),
            ) {
                if (boiling && f >= 1f && !morphs) {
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
    /** How far it had become the pill when built, or null. */
    val m: Float?,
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
    Box(contentAlignment = Alignment.TopCenter) {
        if (phase.pill) PillBody(hang, phase, pillW, longH, doneLabel, key, hidden)
        if (!phase.pill || phase.morphs) {
            Tongue(hang, phase.morphs, refreshing, refreshingLabel, key, boil, heat, hidden, pillW, longH)
        }
        if (phase.morphs || phase.leaves) {
            PillWords(hang, phase.morphs, pillW, longH, refreshingLabel, doneLabel, hidden)
        }
    }
}

/**
 * The words of a move over the bodies, at their size: the tongue's word fades out in the first half of the move and the
 * pill's comes in over the second; going back up, the pill's fades in the first 40 %.
 */
@Composable
private fun PillWords(
    hang: PullHang,
    morphs: Boolean,
    pillW: Float,
    longH: Float,
    refreshingLabel: String,
    doneLabel: String,
    hidden: Boolean,
) {
    val out = { if (morphs) (1f - 2 * hang.morph()).coerceIn(0f, 1f) else 0f }
    val into = {
        if (morphs) (2 * hang.morph() - 1f).coerceIn(0f, 1f) else (1f - hang.exit() / .4f).coerceIn(0f, 1f)
    }
    Box(
        Modifier.layout { m, _ ->
            val size = pillSize(hang, pillW, longH)
            val p = m.measure(Constraints.fixed(size.width.dp.roundToPx(), size.height.dp.roundToPx()))
            layout(p.width, p.height) { p.place(0, 0) }
        },
        contentAlignment = Alignment.Center,
    ) {
        if (hang.heard { out() > 0f }) PillWord(refreshingLabel, hidden, out)
        if (hang.heard { into() > 0f }) PillWord(doneLabel, hidden, into)
    }
}

/** One word of a move, drawn at [alpha]. */
@Composable
private fun PillWord(
    label: String,
    hidden: Boolean,
    alpha: () -> Float,
) = MutantText(
    label,
    style = pillWords(hidden),
    maxLines = 1,
    softWrap = false,
    color = { if (hidden) Color.Transparent else INK.copy(alpha = alpha()) },
)

/**
 * The pill's size now, dp. While the tongue becomes it, both bodies take one shape, from the long tongue's to the pill's;
 * going back up, it shrinks about its top into the line.
 */
private fun pillSize(
    hang: PullHang,
    pillW: Float,
    longH: Float,
): Size {
    val morph = hang.morph()
    if (morph < 1f) return Size(lerp(LONG_W, pillW, morph), lerp(longH, PILL_H.toFloat(), morph))
    val exit = hang.exit()
    return Size(pillW * (1f - exit), PILL_H * (1f - exit))
}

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
    val size = { pillSize(hang, pillW, longH) }
    val built =
        hang.built(Triple(phase, pillW, longH)) {
            val now = size()
            BuiltShape(
                maxOf(now.width.roundToInt(), MIN_BUILT),
                maxOf(now.height.roundToInt(), MIN_BUILT),
                if (phase.morphs) hang.morph() else null,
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
                built.m?.let { MutantBody.Pill.profile.with(radius = lerp(LONG_R, PILL_R, it).toDouble()) }
                    ?: MutantBody.Pill.profile,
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

/** What the pill's body is built at: whole dp, at least [MIN_BUILT], and how far the tongue had become it, null once it has. */
private data class BuiltShape(
    val w: Int,
    val h: Int,
    val m: Float?,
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
 * marks, as composition sees refreshing end, when the pill came.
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

    /** From composition: refreshing seen to end marks the pill, at that frame, without writing state. */
    fun follow(
        refreshing: Boolean,
        now: Double,
    ) {
        val was = seen
        seen = refreshing
        if (refreshing) {
            doneAt = Double.NaN
        } else if (was == true) {
            doneAt = now
            dones++
            runs++
        }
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

    /** Ms since the pill came, on the screen clock; NaN once it has gone or before it came. */
    fun sinceDone(now: Double): Double = now - doneAt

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

/** The smallest a body is built at, dp; under it, it is scaled. */
private const val MIN_BUILT = 4
