package io.github.youndie.mutant.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.mutant.clock.heard
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.surface.MutantTune
import io.github.youndie.mutant.surface.drawCornerBrackets
import io.github.youndie.mutant.surface.mutantCleanZone
import io.github.youndie.mutant.surface.mutantPlaceKey
import io.github.youndie.mutant.surface.stepped
import io.github.youndie.mutant.surface.tuneStands
import io.github.youndie.mutant.surface.with
import io.github.youndie.mutant.theme.LocalMutantFonts
import io.github.youndie.mutant.theme.LocalMutantReduceMotion
import io.github.youndie.mutant.theme.LocalMutantSteppedMotion
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.type.LocalMutantTextRaster
import io.github.youndie.mutant.type.MutantFaceMetrics
import io.github.youndie.mutant.type.cssLine
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * A snackbar: the `bar` body in the no-signal blue with its deep misregistered shadow, 6 dp corners, 48 dp tall across
 * what it is given, [message] (Rubik 14) 16 dp from its start and [actionLabel] (Handjet 20, tracked 1, the on-blue
 * accent) at its end; [onAction] runs on the action's release. It reads as a polite live region.
 *
 * It enters (`osd-in`) as it is composed with [visible] true, or when [visible] becomes true: it rides up from its own
 * height and 8 dp below its place in 240 ms, stepped twelve times a second, eased out. Hidden (`osd-out`), it rides
 * back down in 200 ms, its action no longer answering from the moment it starts to leave, and once gone it is not
 * composed at all and [onHidden] is called. Turned back half-way, it rides back from where it stands. Under reduce
 * motion both are at once. Whatever holds it at the screen's bottom hides what has ridden off.
 *
 * The bar never takes focus itself; the keyboard reaches its action. If the action holds focus as the bar starts to
 * leave — its action taken, or hidden while focused — focus goes to [returnFocusTo], a requester on whatever held it
 * before (B-207). Compose cannot tell the bar where focus stood before it, so without one focus is left to the window,
 * which clears it. If the action never held focus nothing moves; if [returnFocusTo] is on nothing composed any more, no
 * node is focused, as without one.
 *
 * As it rides in, its body tunes in: a 16 dp mosaic, an 8 dp mosaic, then the bar with its words, 320 ms in three steps;
 * as it leaves, the 8 dp mosaic, then nothing, by 160 ms (B-179). A new [message] while it stands tunes it in again, the
 * new words on the third step. A snackbar the consumer takes straight out of the composition cannot step out: hide it.
 * In a [MutantSnackbarDock], where it shares the screen's foot with a FAB, it does neither, and rides whole (B-272).
 *
 * [key] seeds its body: by default its place in the composition and its body type (B-206), so two unkeyed ones are
 * two bodies and one keeps its body whatever its words or state; in a list, give it from the item's id.
 */
@Composable
public fun MutantSnackbar(
    message: String,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    onHidden: () -> Unit = {},
    key: String = mutantPlaceKey("snack"),
    returnFocusTo: FocusRequester? = null,
) {
    SnackbarBody(message, modifier, visible, actionLabel, onAction, onHidden, key, returnFocusTo = returnFocusTo)
}

/**
 * [MutantSnackbar]; [hidden] draws its words transparent for a fixture's bare twin, and [playIn] false stands it at
 * its place from the first frame (a fixture's still, whose clock does not run). [probe] is told the body's instance
 * ([MutantSurface]'s): for tests only, never for a consumer.
 */
@Composable
internal fun SnackbarBody(
    message: String,
    modifier: Modifier,
    visible: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
    onHidden: () -> Unit,
    key: String,
    hidden: Boolean = false,
    playIn: Boolean = true,
    probe: ((Instance) -> Unit)? = null,
    returnFocusTo: FocusRequester? = null,
) {
    val colors = MutantTheme.colors
    val clock = readMutantClock()
    val reduce = LocalMutantReduceMotion.current
    val steps = LocalMutantSteppedMotion.current
    val ride = remember { SnackbarRide(visible, if (playIn) clock.nowMs else Double.NEGATIVE_INFINITY) }
    ride.follow(visible, clock.nowMs, reduce, steps)
    val since = ride.since
    // While it rides its layer reads every frame, and composition hears of its end alone (B-222), the moment it is gone.
    // Stepped, it lands a step after its duration (250 ms for 200): asked by the time alone, it would stand at 83 % for
    // ever.
    val progress = { ride.progress(clock.nowMs, reduce, steps) }
    val riding = { progress() < 1 }
    // B-179: its body tunes in as it rides in, its words on the third step, and steps out as it leaves; a new message
    // tunes in again (the designer's answer 1).
    // B-272: in a dock it comes whole from under the screen's foot, so that it and the FAB grow together as they meet.
    val dock = LocalSnackbarDock.current
    val tuneStill = tuneStands(clock)
    val tune = remember { MutantTune(visible, clock.nowMs, play = playIn) }
    tune.follow(visible, clock.nowMs, tuneStill)
    tune.restartFor(message, clock.nowMs, tuneStill)
    val gone = !visible && !clock.heard(since, riding, riding)
    val done by rememberUpdatedState(onHidden)
    LaunchedEffect(gone) { if (gone && ride.left) done() }
    // Read in composition, before the action's going disabled drops its focus (B-207).
    val focusBack = remember { SnackbarFocusBack() }
    focusBack.follow(visible)
    LaunchedEffect(visible) { if (focusBack.take()) returnFocusTo?.requestFocus() }
    if (gone) return
    // How far below its place it stands: all the way before it enters and after it leaves.
    val out =
        remember(clock, since, reduce, steps) {
            {
                if (riding()) clock.frame
                ride.out(progress())
            }
        }
    dock?.out = out
    MutantSurface(
        MutantBody.Bar,
        key,
        modifier
            .fillMaxWidth()
            .heightIn(min = HEIGHT)
            .graphicsLayer {
                translationY = (out() * (size.height + (dock?.below?.toFloat() ?: RIDE_BELOW.toPx()))).toFloat()
            }.semantics { liveRegion = LiveRegionMode.Polite },
        fill = colors.noSignal,
        shadow = colors.shadowDeep,
        // The page's `data-r="6"` and `data-marks="0"`.
        profile = MutantBody.Bar.profile.with(radius = RADIUS, marks = false),
        probe = probe,
        tune = if (dock == null) tune else null,
    ) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = HEIGHT).padding(
                start = SIDE,
                end =
                    if (actionLabel ==
                        null
                    ) {
                        SIDE
                    } else {
                        0.dp
                    },
            ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MutantText(
                message,
                Modifier.weight(1f, fill = false).mutantCleanZone(),
                style =
                    TextStyle(
                        fontFamily = LocalMutantFonts.current?.text,
                        fontSize = MESSAGE_SIZE.sp,
                        color = if (hidden) Color.Transparent else colors.onNoSignal,
                        platformStyle = LocalMutantTextRaster.current,
                    ).cssLine(MutantFaceMetrics.Rubik),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (actionLabel != null) SnackbarAction(actionLabel, onAction, visible, hidden, focusBack)
        }
    }
}

/**
 * The action: its word 16 dp from the bar's end, its target the bar's height and at least 48 wide, and never more than
 * half the bar: a longer word ends in an ellipsis and the message keeps the rest (B-70). Pressed, its word drops 1 dp
 * and a solid 2 dp line in the word's colour, as wide as the word, stands 5 dp under its line box; released, it is at
 * rest in the next frame, under reduce motion too (B-192).
 */
@Composable
private fun SnackbarAction(
    label: String,
    onAction: () -> Unit,
    enabled: Boolean,
    hidden: Boolean,
    focusBack: SnackbarFocusBack,
) {
    val colors = MutantTheme.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    // Read where it is drawn and placed, not here: a press changes no composition (B-192).
    val pressed = source.collectIsPressedAsState()
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val ink = if (hidden) Color.Transparent else colors.onNoSignalAccent
    Box(
        Modifier
            .mutantHand(enabled)
            .onFocusChanged { focusBack.action = it.isFocused }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onAction)
            .layout { m, c ->
                // Measured before the weighted message, with the whole bar to take: half of it at most.
                val cap =
                    if (c.hasBoundedWidth) {
                        maxOf(
                            c.minWidth,
                            (c.maxWidth * ACTION_SHARE).roundToInt(),
                        )
                    } else {
                        c.maxWidth
                    }
                val p = m.measure(c.copy(maxWidth = cap))
                layout(p.width, p.height) { p.place(0, 0) }
            }.fillMaxHeight()
            .widthIn(min = TOUCH)
            .drawWithContent {
                drawContent()
                if (focused && keyboard) {
                    scale(density, Offset.Zero) {
                        drawCornerBrackets(1f, 1f, size.width / density - 1, size.height / density - 1, colors.focus)
                    }
                }
            }.padding(start = ACTION_GAP, end = SIDE),
        contentAlignment = Alignment.CenterEnd,
    ) {
        MutantText(
            label,
            // The line under the word's place at rest, and the word dropped inside its clean zone, which stays put (B-192).
            Modifier.snackbarPressLine(pressed, ink).mutantCleanZone().labelPressDrop(pressed),
            style =
                TextStyle(
                    fontFamily = LocalMutantFonts.current?.display,
                    fontSize = ACTION_SIZE.sp,
                    letterSpacing = ACTION_TRACKING.sp,
                    color = ink,
                    platformStyle = LocalMutantTextRaster.current,
                ).cssLine(MutantFaceMetrics.Handjet),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * B-192, the designer's answer 15: pressed, a solid line [SNACKBAR_PRESS_LINE] tall in the word's [ink], as wide as the
 * word's box, [SNACKBAR_PRESS_GAP] under its line box (the text button's gap between its label and its divider). Whole
 * pixels, so its edges are sharp at any density.
 */
private fun Modifier.snackbarPressLine(
    pressed: State<Boolean>,
    ink: Color,
): Modifier =
    drawBehind {
        if (pressed.value) {
            val top = size.height + SNACKBAR_PRESS_GAP.roundToPx()
            drawRect(ink, Offset(0f, top), Size(size.width, SNACKBAR_PRESS_LINE.roundToPx().toFloat()))
        }
    }

/**
 * Whether the action held focus as the bar started to leave (B-207): [follow] is read in composition, where the change
 * of `visible` is seen before the disabled action loses its focus, and [take] once, from the effect that hands it on.
 */
internal class SnackbarFocusBack {
    /** The action holds focus now. */
    var action: Boolean = false

    private var shown: Boolean? = null
    private var armed = false

    fun follow(visible: Boolean) {
        if (shown == true && !visible) armed = action
        if (visible) armed = false
        shown = visible
    }

    fun take(): Boolean = armed.also { armed = false }
}

/** The share of the bar an action may take (B-70). */
private const val ACTION_SHARE = .5f

/**
 * Follows [visible] from composition without writing state: a change starts the ride then. It starts settled where it
 * is first composed visible — at the start of its entrance — and hidden, as gone. A ride turned back half-way starts
 * from where the bar stands (B-168): the new one keeps its duration and its curve over what is left of the way.
 */
internal class SnackbarRide(
    private var shown: Boolean,
    now: Double,
) {
    var since: Double = if (shown) now else Double.NEGATIVE_INFINITY
        private set

    /** Whether it has been shown and has left since, so its leaving is reported once. */
    var left: Boolean = false
        private set

    /** How far below its place, as a share of the whole way, the bar stood when this ride began. */
    private var from: Double = 1.0

    /** How far the ride has come at [now], 0 to 1: at its end at once under reduce motion. */
    fun progress(
        now: Double,
        reduce: Boolean,
        steps: Boolean,
    ): Double =
        if (reduce) {
            1.0
        } else {
            stepped(now - since, if (shown) IN_MS else OUT_MS, steps)
        }

    /** How far below its place the bar stands at [p], as a share of the whole way: eased out by the cube. */
    fun out(p: Double): Double {
        val eased = 1 - (1 - p).pow(3)
        return if (shown) from * (1 - eased) else from + (1 - from) * eased
    }

    fun follow(
        visible: Boolean,
        now: Double,
        reduce: Boolean,
        steps: Boolean,
    ) {
        if (visible == shown) return
        val at = out(progress(now, reduce, steps))
        shown = visible
        since = now
        left = !visible
        from = at
    }
}

/** The bar (`height: 48px`), its corner (`data-r="6"`) and its sides (`padding: 0 16px`). */
private val HEIGHT = 48.dp
private const val RADIUS = 6.0
private val SIDE = 16.dp

/** The message (`font-size: 14px`) and the action (Handjet `20px`, `letter-spacing: 1px`), sp. */
private const val MESSAGE_SIZE = 14
private const val ACTION_SIZE = 20
private const val ACTION_TRACKING = 1

/** The action's target and the room it keeps before its word (designed here, D15). */
private val TOUCH = 48.dp
private val ACTION_GAP = 12.dp

/** The pressed action's line (the designer's answer 15) and its distance under the word's line box (the text button's). */
private val SNACKBAR_PRESS_LINE = 2.dp
private val SNACKBAR_PRESS_GAP = 5.dp

/** The brief's `osd-in` and `osd-out`, and how far below its place it rides from (designed here, D15). */
private const val IN_MS = 240.0
private const val OUT_MS = 200.0
private val RIDE_BELOW = 8.dp
