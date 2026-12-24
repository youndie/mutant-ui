package io.github.youndie.mutant.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.mutant.clock.heard
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.surface.BodyState
import io.github.youndie.mutant.surface.HeatMachine
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.surface.mutantCleanZone
import io.github.youndie.mutant.surface.mutantPlaceKey
import io.github.youndie.mutant.surface.stepped
import io.github.youndie.mutant.surface.with
import io.github.youndie.mutant.theme.LocalMutantReduceMotion
import io.github.youndie.mutant.theme.LocalMutantSteppedMotion
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.tokens.MutantMotion
import io.github.youndie.mutant.type.MutantFaceMetrics
import io.github.youndie.mutant.type.cssLine
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A slider (v1): liquid in a dark channel, and a drop of amber as the handle with the value inside. Over a 14 dp channel
 * an 8 dp fill runs to the handle, a `fab` body of 34 dp (r 17, drips of 12) that boils while it is held; above the
 * channel stand five ticks, and above them the [label] on the left and the range on the right, in OSD type.
 *
 * The value is a whole number in [valueRange], shown signed in the handle (`+3`, `−4`, `0`) and stepped one at a time.
 * The handle follows the pointer while it is held and settles on the value's place when let go. A press anywhere on
 * the 60 dp row takes the handle there; the row is the touch target. A finger away from the handle takes it once it
 * moves across or lifts, so a scroll of the page that starts on the row scrolls the page. Arrows step the value, Home
 * and End go to the ends. Disabled, the handle loses its signal and the fill and the words grey. Right to left the
 * slider mirrors: its start, the range's first value, at the right.
 *
 * What the handle does by itself glides (B-182, the designer's answer 4): a press away from it, the settle at release,
 * a key (B-244) and a [value] the app sets take it 330 ms on the slide curve, boiling as when it is dragged, on every
 * frame or in the kit's four steps under `steppedMotion`; a drag moves with the pointer 1:1 while the way to it closes.
 * A key held down leaves the handle a little behind its value, and it closes up once the key is let go. A key at the end
 * of the range moves nothing and kicks the handle's heat to 0.8; under `steppedMotion` every key does, and lands in one
 * frame. Under reduce motion every move lands at once.
 *
 * Its width is the one given; with none (a scrolling row), the page's 300 dp. A range of one value or a reversed one
 * draws the handle at the start and takes no input.
 *
 * [key] seeds its body: by default its place in the composition and its body type (B-206), so two unkeyed ones are
 * two bodies and one keeps its body whatever its words or state; in a list, give it from the item's id.
 */
@Composable
public fun MutantSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    valueRange: IntRange = -10..10,
    enabled: Boolean = true,
    key: String = mutantPlaceKey("slider"),
    interactionSource: MutableInteractionSource? = null,
) {
    val span = valueRange.last - valueRange.first
    val v = value.coerceIn(valueRange.first, maxOf(valueRange.first, valueRange.last))
    SliderBody(
        fraction = if (span > 0) (v - valueRange.first).toFloat() / span else 0f,
        valueText = signed(v),
        onFraction = { f -> if (span > 0) onValueChange(valueRange.first + (f * span).roundToInt()) },
        step = { by -> if (span > 0) onValueChange((v + by).coerceIn(valueRange.first, valueRange.last)) },
        modifier = modifier,
        label = label,
        rangeText = "${signed(valueRange.first)} … ${signed(valueRange.last)}",
        rangeTextRtl = "${signed(valueRange.last)} … ${signed(valueRange.first)}",
        enabled = enabled && span > 0,
        key = key,
        interactionSource = interactionSource,
        widest = listOf(signed(valueRange.first), signed(valueRange.last)),
        range = {
            if (span >
                0
            ) {
                Triple(v.toFloat(), valueRange.first.toFloat()..valueRange.last.toFloat(), span - 1)
            } else {
                null
            }
        },
    )
}

/** A whole number as the design signs it: `+3`, `−4` (a minus sign, U+2212), `0`. */
internal fun signed(v: Int): String =
    when {
        v > 0 -> "+$v"
        v < 0 -> "−${-v}"
        else -> "0"
    }

/**
 * [MutantSlider] by its handle's place: [fraction] of the travel, 0…1. The handle is wide enough for its value and for
 * each of [widest], the values the range can show at its widest. [hidden] draws the words transparent, a bare twin's.
 */
@Composable
internal fun SliderBody(
    fraction: Float,
    valueText: String,
    onFraction: (Float) -> Unit,
    step: (Int) -> Unit,
    modifier: Modifier,
    label: String?,
    rangeText: String,
    enabled: Boolean,
    key: String,
    interactionSource: MutableInteractionSource?,
    widest: List<String> = emptyList(),
    rangeTextRtl: String = rangeText,
    range: () -> Triple<Float, ClosedFloatingPointRange<Float>, Int>? = { null },
    hidden: Boolean = false,
    heat: HeatMachine = remember { HeatMachine() },
) {
    val colors = MutantTheme.colors
    val styles = MutantTheme.textStyles
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val clock = readMutantClock()
    val reduce = LocalMutantReduceMotion.current
    val steps = LocalMutantSteppedMotion.current
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    // Right to left the slider mirrors (B-65's rule): the start, and the range's first value, at the right. Positions
    // are kept from the start and turned at the edges: the pointer as it comes in, the handle and the fill as drawn.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val rtlNow by rememberUpdatedState(rtl)
    // While held, the handle follows the pointer; let go, it stands where the value puts it.
    // Where the pointer has it is read by the placement and the fill: composition hears of a hold's ends alone, and of the
    // values it passes, which the handle's number shows (B-222).
    var held by remember { mutableStateOf<Float?>(null) }
    val holding by remember { derivedStateOf { held != null } }
    val fractionNow by rememberUpdatedState(fraction)
    // B-182: it glides to where it is going, unless a key sent it there under `steppedMotion` (one frame) or the clock
    // stands.
    var keyed by remember { mutableStateOf(false) }
    val glide = remember { SliderGlide() }
    val still = reduce || clock.frozen || clock.paused || clock.holds > 0
    glide.follow(
        Snapshot.withoutReadObservation { sliderPlace(held, fraction) },
        holding,
        keyed,
        clock.nowMs,
        still,
        steps,
    )
    val glides = glide.glides
    val runs = { glide.running(clock.nowMs, steps) }
    val gliding = clock.heard(glides, runs, runs)
    // Where the handle is drawn, a share of its travel: on every frame while it glides, and at rest on none. A new glide
    // is a new reader, so what looked before composition started it looks again.
    val at =
        remember(glide, clock, glides, steps) {
            {
                if (glide.running(clock.nowMs, steps)) clock.frame
                glide.at(sliderPlace(held, fractionNow), held != null, clock.nowMs, steps)
            }
        }
    if (keyed) SideEffect { keyed = false }
    // The handle boils while it is pressed and while it glides (the designer's answer 4). The surface is given the heat
    // rather than the interactions, as a tap's release comes before the glide it starts has ended.
    val pressed by source.collectIsPressedAsState()
    val boiling = pressed || gliding
    SideEffect { if (boiling) heat.press(clock.nowMs) else heat.release(clock.nowMs) }
    LaunchedEffect(source, clock) {
        source.interactions.collect {
            when (it) {
                is HoverInteraction.Enter -> heat.hover(clock.nowMs)
                is HoverInteraction.Exit -> heat.leave(clock.nowMs)
            }
        }
    }
    val onMove by rememberUpdatedState(onFraction)
    val atNow by rememberUpdatedState(at)
    val words =
        if (hidden) {
            Color.Transparent
        } else if (enabled) {
            colors.textOsd
        } else {
            colors.textDisabled
        }
    // The platform's raster even in a parity fixture: ChromePlacedText already places the line at Chrome's fraction,
    // and the fixture's subpixel positioning would shift it a second time (B-85).
    val header = styles.osd(HEADER_SIZE.sp).copy(color = words)
    // Numbers read left to right in either direction: laid out right to left, «−4» read «4−» and the range «10+ … 10−».
    // Right to left the range is written from the channel's left end, its last value, to its right.
    val numbers = header.copy(textDirection = TextDirection.Ltr)
    val valueStyle =
        styles
            .display(VALUE_SIZE.sp)
            .cssLine(MutantFaceMetrics.Handjet, 1f)
            .copy(color = if (hidden) Color.Transparent else colors.onPrimary, textDirection = TextDirection.Ltr)
    // The handle is the page's 34 dp drop while its value fits with room around it; a value that does not (font scale
    // 2) widens it, and a number is never cut (designed here, D15). It fits the range's widest value, not the one
    // shown, so it keeps its width while the value changes under a finger (B-168).
    val measurer = rememberTextMeasurer()
    val px = LocalDensity.current
    val fit =
        (widest + valueText)
            .map { measurer.measure(it, valueStyle, maxLines = 1).size }
            .reduce { a, b -> IntSize(maxOf(a.width, b.width), maxOf(a.height, b.height)) }
    val handleW = with(px) { maxOf(HANDLE.dp.roundToPx(), fit.width + 2 * VALUE_ROOM.dp.roundToPx()) }
    val handleH = with(px) { maxOf(HANDLE.dp.roundToPx(), fit.height + 2 * VALUE_ROOM.dp.roundToPx()) }
    val handleNow by rememberUpdatedState(handleW)
    Column(
        modifier
            .layout { m, c ->
                // No width at all (a scrolling row): the page's.
                val w = if (c.hasBoundedWidth) c.maxWidth else PAGE_WIDTH.dp.roundToPx().coerceAtLeast(c.minWidth)
                val p = m.measure(c.copy(minWidth = w, maxWidth = w))
                layout(p.width, p.height) { p.place(0, 0) }
            }.semantics(mergeDescendants = true) {
                label?.let { contentDescription = it }
                stateDescription = valueText
                if (!enabled) disabled()
                range()?.let { (v, r, steps) ->
                    progressBarRangeInfo = ProgressBarRangeInfo(v, r, steps)
                    if (enabled) {
                        setProgress { target ->
                            onMove(((target - r.start) / (r.endInclusive - r.start)).coerceIn(0f, 1f))
                            true
                        }
                    }
                }
            }.onKeyEvent {
                if (!enabled || it.type != KeyEventType.KeyDown) return@onKeyEvent false
                val by =
                    when (it.key) {
                        Key.DirectionUp -> 1
                        Key.DirectionDown -> -1
                        Key.DirectionRight -> if (rtl) -1 else 1
                        Key.DirectionLeft -> if (rtl) 1 else -1
                        Key.MoveHome, Key.MoveEnd -> 0
                        else -> return@onKeyEvent false
                    }
                val end =
                    when (it.key) {
                        Key.MoveHome -> 0f
                        Key.MoveEnd -> 1f
                        else -> if (by > 0) 1f else 0f
                    }
                // A key glides the handle as its other moves do (B-244). At rest at the end it was sent to there is nothing
                // to glide, and the handle takes a heat impulse for an answer; under `steppedMotion` every key gives one
                // and lands in its frame (answer 4).
                if (steps) keyed = true
                if (steps || (fraction == end && !runs())) heat.impulse(clock.nowMs, SLIDER_KEY_IMPULSE)
                when (it.key) {
                    Key.MoveHome -> onMove(0f)
                    Key.MoveEnd -> onMove(1f)
                    else -> step(by)
                }
                true
            }.focusable(enabled, source),
        verticalArrangement = Arrangement.spacedBy(HEADER_GAP.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // The range is numbers and keeps its width; a label that does not fit beside it ends in an ellipsis, 8 dp
            // short of the range (designed here, B-168).
            MutantText(
                label.orEmpty(),
                Modifier.weight(1f, fill = false).padding(end = HEADER_ROOM.dp),
                style = header,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
            ChromePlacedText(if (rtl) rangeTextRtl else rangeText, numbers, Modifier, InkPlace.End)
        }
        val fill = if (enabled) colors.primary else colors.textDisabled
        Layout(
            content = {
                MutantSurface(
                    MutantBody.Fab,
                    key,
                    Modifier,
                    fill = colors.amber,
                    state = if (enabled) BodyState.Rest else BodyState.Disabled,
                    focused = focused && keyboard,
                    heatMachine = heat,
                    // The page's disabled handle sets only its radius; the one to drag also its drips, no marks, no
                    // mosaic.
                    profile =
                        if (enabled) {
                            MutantBody.Fab.profile.with(
                                radius = HANDLE_RADIUS,
                                overhang = HANDLE_OVERHANG,
                                marks = false,
                                mosaic = false,
                            )
                        } else {
                            MutantBody.Fab.profile.with(radius = HANDLE_RADIUS)
                        },
                ) {
                    Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                        ChromePlacedText(valueText, valueStyle, Modifier.mutantCleanZone(), InkPlace.Centre, handleW)
                    }
                }
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(ROW_HEIGHT.dp)
                    .mutantHand(enabled)
                    .drawBehind {
                        val d = density
                        val handle = handleW.toFloat()
                        val left = at() * (size.width - handle).coerceAtLeast(0f)
                        // The channel, its inset ring of the second surface, and the fill up to the handle's middle.
                        val top = CHANNEL_TOP * d
                        val h = CHANNEL_HEIGHT * d
                        drawRoundRect(colors.onPrimary, Offset(0f, top), Size(size.width, h), CornerRadius(h / 2))
                        val ring = RING * d
                        drawRoundRect(
                            colors.surfaceVariant,
                            Offset(ring / 2, top + ring / 2),
                            Size(size.width - ring, h - ring),
                            CornerRadius((h - ring) / 2),
                            style = Stroke(ring),
                        )
                        val fh = FILL_HEIGHT * d
                        val fw = left + handle / 2 - FILL_SHORT * d
                        drawRoundRect(
                            fill,
                            Offset(if (rtl) size.width - FILL_INSET * d - fw else FILL_INSET * d, top + FILL_INSET * d),
                            Size(fw, fh),
                            CornerRadius(fh / 2),
                        )
                    }.drawWithContent {
                        drawContent()
                        // Five ticks over the channel, 16 dp in from each end, long and short in turn.
                        val d = density
                        val w = TICK_WIDTH * d
                        val from = TICK_INSET * d
                        val gap = (size.width - 2 * from - w) / (TICKS - 1)
                        for (i in 0 until TICKS) {
                            val th = (if (i % 2 == 0) TICK_LONG else TICK_SHORT) * d
                            // Chrome lays the row out at fractions of a pixel and paints each box snapped to whole ones.
                            val x = floor(from + i * gap + .5f)
                            drawRect(colors.textSecondary, Offset(x, TICK_BOTTOM * d - th), Size(w, th))
                        }
                    }.then(
                        if (enabled) {
                            Modifier.pointerInput(source) {
                                // The pointer's distance from the start edge.
                                fun fromStart(x: Float) = if (rtlNow) size.width - x else x
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    val handle = handleNow.toFloat()
                                    val travel = (size.width - handle).coerceAtLeast(1f)
                                    val left = atNow() * travel
                                    // Held by the handle where it was taken; a press elsewhere takes it by its middle.
                                    val x0 = fromStart(down.position.x)
                                    val onHandle = x0 in left..(left + handle)
                                    val grip = if (onHandle) x0 - left else handle / 2
                                    // Taken by itself, it stops where it was drawn under the pointer (B-182).
                                    if (onHandle) glide.grab()

                                    fun follow(x: Float) {
                                        val f = ((fromStart(x) - grip) / travel).coerceIn(0f, 1f)
                                        held = f
                                        onMove(f)
                                    }
                                    // A finger away from the handle may be starting a scroll of the page: it takes the
                                    // handle once it has moved across by the touch slop, or where it lifts without
                                    // moving (a tap); a scroll that takes it first leaves the value as it was. A mouse,
                                    // and a finger on the handle itself, take it at once (B-168).
                                    var from = down
                                    if (down.type != PointerType.Mouse && !onHandle) {
                                        val across =
                                            awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                                change.consume()
                                            }
                                        if (across == null) {
                                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                                            if (up == null || !up.changedToUp()) return@awaitEachGesture
                                            val tap = PressInteraction.Press(down.position)
                                            source.tryEmit(tap)
                                            follow(down.position.x)
                                            up.consume()
                                            held = null
                                            source.tryEmit(PressInteraction.Release(tap))
                                            return@awaitEachGesture
                                        }
                                        from = across
                                    }
                                    val press = PressInteraction.Press(from.position)
                                    source.tryEmit(press)
                                    var ended = false
                                    try {
                                        follow(from.position.x)
                                        from.consume()
                                        ended =
                                            drag(from.id) {
                                                follow(it.position.x)
                                                it.consume()
                                            }
                                    } finally {
                                        held = null
                                        source.tryEmit(
                                            if (ended) {
                                                PressInteraction.Release(
                                                    press,
                                                )
                                            } else {
                                                PressInteraction.Cancel(press)
                                            },
                                        )
                                    }
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
        ) { measurables, c ->
            val p = measurables.first().measure(Constraints.fixed(handleW, handleH))
            val travel = (c.maxWidth - handleW).coerceAtLeast(0)
            // Centred on the channel, as the page's 34 dp handle at 10 dp down is.
            val top = (CHANNEL_TOP + CHANNEL_HEIGHT / 2).dp.roundToPx() - handleH / 2
            layout(c.maxWidth, c.maxHeight) { p.placeRelative((at() * travel).roundToInt(), top) }
        }
    }
}

/** Where the handle is going, a share of its travel: to the pointer that has it [held], or to its value's [fraction]. */
private fun sliderPlace(
    held: Float?,
    fraction: Float,
): Float = (held ?: fraction).let { if (it.isNaN()) 0f else it.coerceIn(0f, 1f) }

/**
 * The handle's glide (B-182, the designer's answer 4): where it is drawn, as a fraction of the travel. A move it makes
 * by itself (a press away from it, the settle at release, a value the app sets) starts a glide from where it is drawn:
 * a way back to it that closes in 330 ms on the slide curve, `(1 − p)²` of it left, as the switch's thumb slides home
 * (`slid`), on every frame or in the hot tick's steps under `steppedMotion` (D22). The pointer's moves while held do not
 * start one: the handle moves with the pointer 1:1, the way left closing over it. A handle taken by itself ([grab])
 * stops where the pointer took it, and a press away from it glides to the pointer. A key held down starts one at each of its
 * repeats, from where the last has brought the handle (B-244). A key's move under `steppedMotion` lands at once, and so
 * does any move while the clock stands (reduce motion, a fixture, a dialog's hold; D24).
 */
@Stable
private class SliderGlide {
    private var target = Float.NaN
    private var held = false
    private var grabbed = false
    private var way = 0f
    private var since = Double.NEGATIVE_INFINITY

    /** Counts the glides started and landed, for the handle's place to be read anew. */
    var glides = 0
        private set

    /**
     * From the gesture: the pointer took the handle itself, by where it was drawn at the press. The composition that sees
     * it comes a frame later, and the glide would have gone on under the pointer for that frame.
     */
    fun grab() {
        grabbed = true
    }

    /** The glide's progress at [now], 1 when there is none. */
    private fun progress(
        now: Double,
        steps: Boolean,
    ): Double = if (since == Double.NEGATIVE_INFINITY) 1.0 else stepped(now - since, MutantMotion.SLIDE_MS, steps)

    /** What is left of the way back at [now]. */
    private fun left(
        now: Double,
        steps: Boolean,
    ): Float = progress(now, steps).let { p -> if (p >= 1) 0f else (way * (1 - p) * (1 - p)).toFloat() }

    fun running(
        now: Double,
        steps: Boolean,
    ): Boolean = progress(now, steps) < 1

    /**
     * From composition, which the pointer's moves do not reach: the handle goes to [to] from [now], [held] by the pointer or
     * not.
     */
    fun follow(
        to: Float,
        held: Boolean,
        keyed: Boolean,
        now: Double,
        still: Boolean,
        steps: Boolean,
    ) {
        val was = since
        val took = held && !this.held && grabbed
        if (held) grabbed = false
        if (target.isNaN() || still || took || (keyed && to != target)) {
            way = 0f
            since = Double.NEGATIVE_INFINITY
        } else if (held != this.held || (!held && to != target)) {
            way = target + left(now, steps) - to
            since = if (abs(way) > SLIDER_GLIDE_LEAST) now else Double.NEGATIVE_INFINITY
        }
        target = to
        this.held = held
        if (since != was) glides++
    }

    /** Where the handle is drawn at [now], going to [to]: the pointer's place while [held], which a release starts from. */
    fun at(
        to: Float,
        held: Boolean,
        now: Double,
        steps: Boolean,
    ): Float {
        if (held && this.held) target = to
        return to + left(now, steps)
    }
}

/** A way shorter than this, of the travel, is no glide: a handle taken where it stands (B-182). */
private const val SLIDER_GLIDE_LEAST = 1e-4f

/** The heat a key gives the handle where it does not glide (the designer's answer 4, B-182, B-244). */
private const val SLIDER_KEY_IMPULSE = .8

/** Where a line stands in the box a layout gave it: centred in it, or against its end. */
private enum class InkPlace { Centre, End }

/**
 * One line drawn where Chrome draws it. Compose places a text's box at a whole pixel and rounds its width up, so a line
 * centred in the handle, or pushed to the end of the header, stands up to a pixel off Chrome's, whose glyphs start at a
 * fraction: a stem of «4» lay whole in one column here and across two on the page. The line is drawn shifted by what
 * the rounding took.
 */
@Composable
private fun ChromePlacedText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier,
    place: InkPlace,
    room: Int = 0,
) {
    var line by remember { mutableFloatStateOf(Float.NaN) }
    MutantText(
        text,
        modifier.drawWithContent {
            val w = line
            if (w.isNaN()) return@drawWithContent drawContent()
            val dx =
                when (place) {
                    // Centred in the handle by Alignment.Center, which rounds half the room left.
                    InkPlace.Centre -> {
                        (room - w) / 2 - ((room - size.width) / 2f).roundToInt()
                    }

                    // Pushed to the end: the box is the line's width rounded up.
                    InkPlace.End -> {
                        size.width - w
                    }
                }
            translate(left = dx) { this@drawWithContent.drawContent() }
        },
        style = style,
        maxLines = 1,
        onTextLayout = { line = it.getLineRight(0) - it.getLineLeft(0) },
    )
}

/** The page's slider: 300 wide, its header Handjet 20 over a 60 dp row, 2 dp apart. */
private const val PAGE_WIDTH = 300
private const val HEADER_SIZE = 20
private const val HEADER_GAP = 2
private const val ROW_HEIGHT = 60

/** The room a label keeps before the range when the two do not both fit (designed here, B-168). */
private const val HEADER_ROOM = 8

/** The channel: from 20 dp down, 14 tall, a 2 dp inset ring. The fill: 3 dp in, 8 tall, to 3 dp short of the handle's middle. */
private const val CHANNEL_TOP = 20f
private const val CHANNEL_HEIGHT = 14f
private const val RING = 2f
private const val FILL_INSET = 3f
private const val FILL_HEIGHT = 8f
private const val FILL_SHORT = 3f

/** The handle: 34 dp, centred on the channel (10 dp down), r 17, drips of 12 (`data-r="17" data-over="12"`); its value Handjet 18. */
private const val HANDLE = 34
private const val HANDLE_RADIUS = 17.0
private const val HANDLE_OVERHANG = 12.0
private const val VALUE_SIZE = 18

/** The room a value keeps on each side inside the handle before the handle widens for it (designed here). */
private const val VALUE_ROOM = 4

/** Ticks: five, 2 dp wide, 10 and 6 tall in turn, standing on 12 dp, 16 dp in from each end. */
private const val TICKS = 5
private const val TICK_WIDTH = 2f
private const val TICK_LONG = 10f
private const val TICK_SHORT = 6f
private const val TICK_BOTTOM = 12f
private const val TICK_INSET = 16f
