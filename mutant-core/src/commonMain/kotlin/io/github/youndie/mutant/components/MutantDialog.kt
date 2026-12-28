package io.github.youndie.mutant.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.clock.heard
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.surface.BodyState
import io.github.youndie.mutant.surface.LocalMutantMorphGroup
import io.github.youndie.mutant.surface.LocalMutantMoshScene
import io.github.youndie.mutant.surface.MorphFrom
import io.github.youndie.mutant.surface.MorphGroup
import io.github.youndie.mutant.surface.MorphTurn
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantMorphKey
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.surface.MutantTune
import io.github.youndie.mutant.surface.MutantTuned
import io.github.youndie.mutant.surface.composed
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
import io.github.youndie.mutant.tokens.MutantMotion
import io.github.youndie.mutant.type.LocalMutantTextRaster
import io.github.youndie.mutant.type.MutantFaceMetrics
import io.github.youndie.mutant.type.cssLine
import kotlin.math.roundToInt

/**
 * A dialog: a clean window over a paused screen. Place it last in a screen-filling box, inside the screen's
 * [io.github.youndie.mutant.surface.mutantTape], which is drawn over it. While it shows, the screen's clock is held —
 * everything behind it stands still (the brief's `pause`), but the Tape, which runs on over all of it (B-197) — under a
 * 62 % black scrim and a pause band across the screen 56 dp above its foot; the window, the `bar` body as a clean frame with 12 dp corners, 280 dp wide
 * at most and 24 from the screen's sides, centred, holds the [title] (Handjet 22), the [text] (Rubik 14) and the
 * [actions] at its end, usually [MutantDialogAction]s. A window taller than the screen stands 24 dp from its top and foot
 * as well, its title and actions in view and its text scrolling between them.
 *
 * With [visible] true, from the start or set later, it opens: the window is opaque from its first frame and tunes in
 * (`tune-in`, as [io.github.youndie.mutant.surface.MutantAppear]: a 16 dp mosaic, an 8 dp mosaic, then the window with its
 * words, 320 ms in three steps), while the scrim and the band darken over 200 ms. Set false, the window steps out (the
 * 8 dp mosaic, then nothing, by 160 ms) while the scrim and the band lighten over 200 ms, the screen's clock running
 * again, and it is gone from the composition after. The scrim runs on every frame and steps twelve times a second under
 * the theme's `steppedMotion` (B-100); the window's steps are a picture sequence and keep to the clock either way; under
 * reduce motion both are at once. A close during the open, or an open during the close, goes on from where the dialog
 * stands. A click on the scrim, Escape or the system back gesture calls [onDismissRequest]. Focus moves into the
 * dialog as it opens and stays there, a Tab on its actions only, coming round from the last to the first and with
 * Shift+Tab the other way. Once the dialog has gone it goes to [returnFocusTo], a requester on whatever opened it, or
 * with none is left to the window; through the close the keys, like the pointer, reach nothing behind it.
 *
 * [from] is the [MutantMorphKey] of the body on the screen the dialog comes out of (B-274), usually the button that opens it: in a
 * [MutantMorphGroup][io.github.youndie.mutant.surface.MutantMorphGroup] and on the same screen, at any depth. Instead of tuning in,
 * the window runs out of that body's place and shape into its own over 330 ms, its words with it whole; set false, it runs back,
 * over the scrim as that lightens, and the screen goes on as it begins to. The body stays where it is laid out, unseen while the
 * dialog stands for it. Where there is none with that key, or it shows no slime, the dialog tunes in and out as without one.
 *
 * ```
 * MutantMorphGroup { MutantMorphKey("erase") { MutantButton("Erase", { open = true }, Modifier.focusRequester(opener)) } }
 * …
 * MutantDialog(open, "Erase it?", { open = false }, returnFocusTo = opener, from = "erase") { … }
 * ```
 *
 * [key] seeds the window's body: by default its place in the composition (B-206), so two dialogs of one screen are two
 * windows, and a dialog keeps its window whatever its title says. A dialog opened for an item of a list takes the item's
 * id.
 */
@Composable
public fun MutantDialog(
    visible: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    returnFocusTo: FocusRequester? = null,
    key: String = mutantPlaceKey("dialog"),
    from: Any? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    DialogFrame(visible, title, onDismissRequest, modifier, text, returnFocusTo, actions, key = key, from = from)
}

/**
 * [MutantDialog]; [playIn] false stands it open from the first frame and [windowTop] places its window there instead of
 * centring it (a fixture's still, at the page's place); [hidden] draws its words transparent for a bare twin. [probe] is
 * told the window's body instance ([MutantSurface]'s): for tests only, never for a consumer.
 */
@Composable
internal fun DialogFrame(
    visible: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    text: String?,
    returnFocusTo: FocusRequester?,
    actions: @Composable RowScope.() -> Unit,
    playIn: Boolean = true,
    windowTop: Dp? = null,
    hidden: Boolean = false,
    probe: ((Instance) -> Unit)? = null,
    key: String = WINDOW_KEY,
    from: Any? = null,
) {
    val reduce = LocalMutantReduceMotion.current
    val screen = readMutantClock()
    // The dialog's own clock: the screen's stands while it shows, and the window and its button must still move.
    // A frozen screen (a still, a fixture) freezes it too.
    val own = remember { MutantClock(startMs = screen.nowMs, frozen = screen.frozen) }
    SideEffect { own.paused = reduce }
    val follow =
        remember { DialogFollow(visible, if (playIn) own.nowMs else Double.NEGATIVE_INFINITY, SCRIM_MS, SCRIM_MS) }
    val steps = LocalMutantSteppedMotion.current
    ProvideMutantClock(own) {
        val clock = readMutantClock()
        follow.follow(visible, clock.nowMs)
        // The scrim and the band fade over 200 ms each way (the designer's answer 7: the one fade the kit keeps).
        // How much of them shows is read by their layer: composed at the fade's ends alone (B-222).
        val since = follow.since
        // B-274: out of a body of the screen and back into it.
        val hand = if (from == null) null else remember(from, screen, own) { DialogHand(from, screen, own) }
        hand?.follow(visible, reduce)
        if (hand != null) {
            val lift = rememberGraphicsLayer()
            SideEffect { hand.settle(lift, reduce) }
            DisposableEffect(hand) { onDispose { hand.letGo() } }
        }
        val handed = hand?.opener != null
        val progress = { if (reduce) 1.0 else stepped(clock.nowMs - since, SCRIM_MS, steps) }
        val fading = { progress() < 1 }
        val shown = {
            if (fading()) clock.frame
            (if (visible) progress() else 1 - progress()).toFloat()
        }
        // The window tunes in opaque and steps out (B-179, the designer's answer 7), on the dialog's own clock.
        val still = tuneStands(clock)
        // Lost on its way home, the window steps out from where it stands: by a tune of its own, which the scene hears of.
        val lost = hand?.lost ?: 0
        val tune =
            remember(lost) { MutantTune(visible || lost > 0, clock.nowMs, play = playIn && !handed && lost == 0) }
        tune.follow(visible || handed, clock.nowMs, still || handed)
        val returning = { hand != null && handed && !reduce && hand.returns() }
        val gone =
            !visible && !clock.heard(since, fading, fading) &&
                !(if (handed) clock.heard(hand.closedAt, returning, returning) else tune.composed(clock, still))
        if (gone && handed) tune.follow(false, clock.nowMs, still = true)
        // Held while anything of it shows: the screen behind stands still.
        // What it goes back into is of that screen, which goes on with it (B-274).
        val holds = !gone && (visible || !handed)
        DisposableEffect(screen, holds) {
            if (holds) screen.holds++
            onDispose { if (holds) screen.holds-- }
        }
        if (gone && hand != null) SideEffect { hand.letGo() }
        // Focus goes back once the dialog is gone, not as it starts to close: through the exit the scrim still covers
        // the screen, and an Enter pressed then would reach the opener under it and open the dialog again (B-168).
        ReturnFocus(!gone, returnFocusTo)
        if (gone) return@ProvideMutantClock
        // The window floats over the screen, so the screen's keyframe loss does not take its bodies: a loss held
        // mid-run by the dialog would cut its band out of the window for as long as it shows (B-98's rule, B-168).
        androidx.compose.runtime.CompositionLocalProvider(LocalMutantMoshScene provides null) {
            DialogScene(
                visible,
                title,
                onDismissRequest,
                modifier,
                text,
                actions,
                shown,
                tune,
                windowTop,
                hidden,
                probe,
                key,
                hand,
            )
        }
    }
}

/**
 * A dialog's window and the body of the screen it comes out of (B-274). Both are laid out all the while, and one of them shows:
 * it goes on from what the other showed, over the two clocks and from place to place.
 */
internal class DialogHand(
    val key: Any,
    private val screen: MutantClock,
    private val own: MutantClock,
) {
    private var shown = false
    private var changed = false
    private var comes = false

    /** The body it came out of; null where it tunes in and out by itself. */
    var opener: MorphTurn? = null
        private set

    /** When it began to close, on its own clock. */
    var closedAt = Double.NEGATIVE_INFINITY
        private set

    /** Counts the bodies that went from under it: with none to go back into it steps out by itself. */
    var lost by mutableIntStateOf(0)
        private set

    /** The group the window alone is in. */
    var window: MorphGroup? = null

    /** Where the dialog is. */
    var scene: LayoutCoordinates? = null

    /** The body on its way home, drawn over the scrim. */
    private var home by mutableStateOf<MorphTurn?>(null)

    /** The body with the key, where it has slime to run by. */
    private fun find(): MorphTurn? = screen.keyed[key]?.turnOf(key)?.takeIf { it.at != null && it.slimy }

    /** Follows [visible] from composition, without writing state. */
    fun follow(
        visible: Boolean,
        reduce: Boolean,
    ) {
        if (visible == shown) return
        shown = visible
        changed = true
        if (!visible) {
            closedAt = own.nowMs
        } else if (opener == null) {
            opener =
                find()?.takeIf { reduce || (!screen.frozen && it.shows(screen.nowMs) != null) }
            comes = opener != null && !reduce
        }
    }

    /** Whether the body is still on its way home. */
    fun returns(): Boolean = own.nowMs - closedAt < MutantMotion.SLIDE_MS

    /** What the window, laid out for the first time, goes on from. */
    fun lend(): MorphFrom? {
        if (!comes) return null
        comes = false
        return opener?.let { given(it, screen.keyed[key], screen, window, own) }
    }

    /** What [turn] of the group [of] shows, for a body of [to]. */
    private fun given(
        turn: MorphTurn,
        of: MorphGroup?,
        its: MutantClock,
        to: MorphGroup?,
        clock: MutantClock,
    ): MorphFrom? {
        val a = of?.coords?.takeIf { it.isAttached } ?: return null
        val b = to?.coords?.takeIf { it.isAttached } ?: return null
        val f = turn.shows(its.nowMs) ?: return null
        return f.handed(b.localPositionOf(a, f.place), its.nowMs - clock.nowMs)
    }

    /** After the composition that heard of a change: what showed the one shows the other. */
    fun settle(
        lift: GraphicsLayer,
        reduce: Boolean,
    ) {
        if (!changed) return
        changed = false
        if (opener == null) return
        val group = screen.keyed[key]
        val body = find()
        val pane = window?.turnOf(key)
        if (shown) {
            // Open again before it was closed: laid out, the window is not asked what it goes on from.
            if (pane != null && pane.lent) {
                if (!reduce && body != null) {
                    given(body, group, screen, window, own)?.let { pane.comeFrom(it, own.nowMs) }
                }
                pane.lent = false
            }
            body?.lifted = null
            body?.lent = true
            home = null
        } else if (body == null || pane == null) {
            // The body has gone, or the window went at once, as under reduce motion.
            letGo()
            if (pane != null) lost++
        } else {
            opener = body
            if (!reduce) {
                given(pane, window, own, group, screen)?.let {
                    body.comeFrom(it, screen.nowMs)
                    body.lifted = lift
                    home = body
                }
            }
            pane.lent = true
            body.lent = false
        }
        group?.keyChanged(key)
    }

    /** The dialog has gone: the body is the screen's own again. */
    fun letGo() {
        opener?.lifted = null
        opener?.lent = false
        opener = null
        home = null
    }

    /** Draws the body on its way home. */
    fun DrawScope.drawHome() {
        val body = home ?: return
        val layer = body.lifted ?: return
        screen.frame
        val from = body.at ?: return
        val here = scene?.takeIf { it.isAttached } ?: return
        val at = here.localPositionOf(from, Offset.Zero)
        translate(at.x, at.y) { drawLayer(layer) }
    }
}

@Composable
private fun DialogScene(
    visible: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    text: String?,
    actions: @Composable RowScope.() -> Unit,
    shown: () -> Float,
    tune: MutantTune,
    windowTop: Dp?,
    hidden: Boolean,
    probe: ((Instance) -> Unit)?,
    windowKey: String,
    hand: DialogHand?,
) {
    val colors = MutantTheme.colors
    val fonts = LocalMutantFonts.current
    val raster = LocalMutantTextRaster.current
    val dismiss by rememberUpdatedState(onDismissRequest)
    val focus = remember { FocusRequester() }
    val actionFocus = remember { DialogActionFocus() }
    LaunchedEffect(visible) { if (visible) focus.requestFocus() }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = visible) { dismiss() }
    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            // Focus stays in here while it is open, and what is under the scrim cannot be reached by the keys.
            .focusProperties {
                onExit = {
                    if (visible) {
                        // Tab past the last action comes round to the first, Shift+Tab past the first to the last.
                        when (requestedFocusDirection) {
                            FocusDirection.Next -> actionFocus.requesters.firstOrNull()?.requestFocus()
                            FocusDirection.Previous -> actionFocus.requesters.lastOrNull()?.requestFocus()
                            else -> null
                        } ?: cancelFocusChange()
                    }
                }
            }.focusGroup()
            .focusRequester(focus)
            .onPreviewKeyEvent {
                val down = visible && it.type == KeyEventType.KeyDown
                when {
                    down && it.key == Key.Escape -> {
                        dismiss()
                        true
                    }

                    // Shift+Tab on the first action would stop on the dialog itself, which shows nothing: round to
                    // the last action instead (B-57).
                    down && it.key == Key.Tab && it.isShiftPressed && actionFocus.atFirst() -> {
                        actionFocus.requesters.last().requestFocus()
                        true
                    }

                    else -> {
                        false
                    }
                }
            }.focusable(),
    ) {
        // The scrim and the band fade as one, the window over them opaque: the screen's words never read through it.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown() }) {
            // The scrim: it takes every click under the window, and a click on it dismisses.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(SCRIM)
                    // Not a Tab stop: nothing of it shows focus, and Enter on it would dismiss unseen (B-57).
                    .focusProperties { canFocus = false }
                    .clickable(remember { MutableInteractionSource() }, indication = null, enabled = visible) {
                        dismiss()
                    },
            )
            PauseBand(Modifier.align(Alignment.BottomStart).offset(BAND_SHIFT, -BAND_FROM_FOOT))
        }
        if (hand != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { hand.scene = it }
                    .drawBehind { with(hand) { drawHome() } },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                // A window taller than the screen keeps 24 dp from its top and foot as from its sides (answer 29). A
                // fixture's window placed at [windowTop] stands where it is put.
                .padding(horizontal = SIDE, vertical = if (windowTop == null) SIDE else 0.dp),
            contentAlignment = if (windowTop == null) Alignment.Center else Alignment.TopCenter,
        ) {
            // The window and its action's body show the tune's mosaics while it tunes in or steps out, its words with the
            // finished window on the third step.
            HandedWindow(hand) {
                MutantTuned(
                    tune,
                    (if (windowTop == null) Modifier else Modifier.offset(y = windowTop))
                        .widthIn(max = WINDOW)
                        .fillMaxWidth(),
                    // Its actions go disabled and its keys stay with it as it closes, as before (B-168): the host only draws.
                    leaving = !visible,
                    deafLeaving = false,
                ) {
                    MutantSurface(
                        MutantBody.Bar,
                        windowKey,
                        Modifier
                            .fillMaxWidth()
                            // Its own clicks: none reaches the scrim under it. A pointer target only, not a `clickable`: a
                            // press on a clickable asks for focus, which a target that cannot take it hands to its first
                            // action, unseen, for the next Enter to fire (B-168). Not a Tab stop either (B-57), but a group:
                            // Tab from the dialog itself goes into it, to the first action.
                            .focusGroup()
                            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
                            .semantics {
                                dialog()
                                paneTitle = title
                                dismiss {
                                    dismiss()
                                    true
                                }
                            },
                        // The engine's `data-state="clean"`: the clean frame, drawn with no print slip.
                        state = BodyState.Success,
                        profile = MutantBody.Bar.profile.with(radius = WINDOW_RADIUS),
                        probe = probe,
                    ) {
                        Column(
                            Modifier.padding(start = PAD, top = PAD, end = PAD, bottom = PAD_FOOT),
                            verticalArrangement = Arrangement.spacedBy(GAP),
                        ) {
                            MutantText(
                                title,
                                Modifier.semantics { heading() }.mutantCleanZone(),
                                style =
                                    TextStyle(
                                        fontFamily = fonts?.display,
                                        fontSize = TITLE_SIZE.sp,
                                        color = if (hidden) Color.Transparent else colors.text,
                                        platformStyle = raster,
                                    ).cssLine(MutantFaceMetrics.Handjet),
                            )
                            if (text != null) {
                                // Measured after the title and the actions, which keep their size: a text taller than the room
                                // left scrolls inside the window (B-59). A text that fits draws exactly as without the scroll.
                                CssParagraph(
                                    text,
                                    TextStyle(
                                        fontFamily = fonts?.text,
                                        fontSize = TEXT_SIZE.sp,
                                        color = if (hidden) Color.Transparent else colors.textSecondary,
                                        platformStyle = raster,
                                    ).cssLine(MutantFaceMetrics.Rubik, TEXT_LINE),
                                    TEXT_SIZE * TEXT_LINE,
                                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                                )
                            }
                            androidx.compose.runtime.CompositionLocalProvider(
                                LocalDialogHidden provides hidden,
                                LocalDialogOpen provides visible,
                                LocalDialogActionFocus provides actionFocus,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = ACTIONS_TOP),
                                    horizontalArrangement = Arrangement.spacedBy(ACTIONS_GAP, Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Each action takes at most an even share of the row and its own width under it, so a
                                    // long label ellipsizes in its share and never squeezes the next one out (B-59).
                                    androidx.compose.runtime
                                        .CompositionLocalProvider(LocalDialogActionRow provides this) {
                                            actions()
                                        }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The dialog's window; one that comes out of a body of the screen is in a group of its own, by that body's key (B-274). */
@Composable
private fun HandedWindow(
    hand: DialogHand?,
    window: @Composable () -> Unit,
) {
    if (hand == null) return window()
    MutantMorphGroup {
        val group = LocalMutantMorphGroup.current
        hand.window = group
        group?.lends = hand::lend
        MutantMorphKey(hand.key, window)
    }
}

/**
 * A paragraph whose box is as tall as Chrome's: its lines × [lineDp] (a fractional `line-height`, 20.3 for 14 × 1.45),
 * rounded as Chrome paints what follows it. Compose lays each line whole, so two lines stood 40 where Chrome's stand
 * 40.6, and the dialog's button a pixel high.
 */
@Composable
private fun CssParagraph(
    text: String,
    style: TextStyle,
    lineDp: Float,
    modifier: Modifier = Modifier,
) {
    val lines = remember { IntArray(1) }
    Layout(
        modifier = modifier,
        content = {
            MutantText(text, Modifier.mutantCleanZone(), style = style, onTextLayout = { lines[0] = it.lineCount })
        },
    ) { measurables, constraints ->
        // The text tells its line count as it measures, before this box takes its height.
        val p = measurables.single().measure(constraints)
        val h = maxOf(p.height, (lines[0] * lineDp * density).roundToInt())
        layout(p.width, h) { p.place(0, 0) }
    }
}

/** The pause band: a faint light strip with a light edge above and a dark one below, the page's literals. */
@Composable
private fun PauseBand(modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(BAND + 2.dp)
            .drawBehind {
                scale(density, Offset.Zero) {
                    val w = size.width / density
                    drawRect(BAND_EDGE_LIGHT, Offset(0f, 0f), Size(w, 1f))
                    drawRect(BAND_FILL, Offset(0f, 1f), Size(w, BAND.value))
                    drawRect(BAND_EDGE_DARK, Offset(0f, 1f + BAND.value), Size(w, 1f))
                }
            },
    )
}

/**
 * An action of [MutantDialog]: [primary], the engine's `btn` body in the acid, at least 104 × 40 dp in a 48 dp target,
 * its label in black (the page's `Стереть`); otherwise the label alone in the accent, 8 dp in, a target 48 tall and at
 * least 48 wide (`Отмена`). Both fire on release; a press boils the body; keyboard focus draws the corner brackets.
 *
 * [key] seeds its body: by default its place in the composition and its body type (B-206), so two unkeyed ones are
 * two bodies and one keeps its body whatever its words or state; in a list, give it from the item's id.
 */
@Composable
public fun MutantDialogAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    key: String = mutantPlaceKey("dialog-ok"),
) {
    val colors = MutantTheme.colors
    val hidden = LocalDialogHidden.current
    // From the moment its dialog starts to close, an action no longer answers.
    val open = LocalDialogOpen.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    // Registered with its dialog in composition order, so Tab can come round from the last action to the first.
    val requester = remember { FocusRequester() }
    val actions = LocalDialogActionFocus.current
    DisposableEffect(actions) {
        actions?.requesters?.add(requester)
        onDispose { actions?.requesters?.remove(requester) }
    }
    val style =
        TextStyle(
            fontFamily = LocalMutantFonts.current?.text,
            fontWeight = FontWeight.Medium,
            fontSize = ACTION_SIZE.sp,
            platformStyle = LocalMutantTextRaster.current,
        ).cssLine(MutantFaceMetrics.Rubik)
    val row = LocalDialogActionRow.current
    Box(
        (if (row == null) modifier else with(row) { modifier.weight(1f, fill = false) })
            .focusRequester(requester)
            .onFocusChanged { state ->
                if (state.isFocused) {
                    actions?.focused = requester
                } else if (actions?.focused === requester) {
                    actions.focused = null
                }
            }.mutantHand(open)
            .clickable(source, indication = null, enabled = open, role = Role.Button, onClick = onClick)
            .height(TOUCH)
            .widthIn(min = TOUCH)
            .drawWithContent {
                drawContent()
                if (focused && keyboard) {
                    scale(density, Offset.Zero) {
                        drawCornerBrackets(1f, 1f, size.width / density - 1, size.height / density - 1, colors.focus)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (primary) {
            MutantSurface(
                MutantBody.Btn,
                key,
                Modifier
                    .wrapContentSize()
                    .defaultMinSize(
                        minWidth = BUTTON_W,
                        minHeight = BUTTON_H,
                    ).height(BUTTON_H)
                    .mutantCleanZone(),
                interactionSource = source,
                // The page's `data-over="8"`: the dialog keeps its button's drips short.
                profile = MutantBody.Btn.profile.with(overhang = BUTTON_OVERHANG),
            ) {
                Box(
                    Modifier.defaultMinSize(minWidth = BUTTON_W).height(BUTTON_H).padding(horizontal = BUTTON_PAD),
                    contentAlignment = Alignment.Center,
                ) {
                    MutantText(
                        label,
                        Modifier.mutantCleanZone(),
                        style = style.copy(color = if (hidden) Color.Transparent else colors.onPrimary),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            MutantText(
                label,
                Modifier.padding(horizontal = PLAIN_PAD).mutantCleanZone(),
                style = style.copy(color = if (hidden) Color.Transparent else colors.textAccent),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Gives focus to [target] when an overlay that held it closes. Compose offers no way to read where focus stood before the
 * overlay took it, so the opener has to be named, or focus goes nowhere (plakat-ui's B-60).
 */
@Composable
internal fun ReturnFocus(
    visible: Boolean,
    target: FocusRequester?,
) {
    var opened by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            opened = true
        } else if (opened) {
            opened = false
            target?.requestFocus()
        }
    }
}

/**
 * Follows [visible] from composition without writing state: a change starts the open or the close then. Given the
 * open's and the close's durations ([openMs], [closeMs]), the new one starts from where the other one stands: a close
 * half-way into the open fades from half, and a reopen half-way into the close rises from half, where without them each
 * starts from its beginning, a jump (B-168).
 */
internal class DialogFollow(
    private var shown: Boolean,
    start: Double,
    private val openMs: Double? = null,
    private val closeMs: Double? = null,
) {
    var since: Double = if (shown) start else Double.NEGATIVE_INFINITY
        private set

    fun follow(
        visible: Boolean,
        now: Double,
    ) {
        if (visible == shown) return
        shown = visible
        if (openMs == null || closeMs == null) {
            since = now
            return
        }
        // How much of the dialog shows now, and the new direction started as far in as that.
        val done = ((now - since) / (if (visible) closeMs else openMs)).coerceIn(0.0, 1.0)
        val standing = if (visible) 1 - done else done
        since = now - (if (visible) standing * openMs else (1 - standing) * closeMs)
    }

    /** What is under way starts at [now], whatever of it has passed (B-277). */
    fun startAt(now: Double) {
        since = now
    }
}

/** Whether the dialog around an action is open, not closing: its actions answer only then. */
internal val LocalDialogOpen = androidx.compose.runtime.staticCompositionLocalOf { true }

/** The focus requesters of a dialog's actions, in composition order: where Tab comes round to. */
internal class DialogActionFocus {
    val requesters = ArrayList<FocusRequester>()

    /** The action holding focus, null when none does. */
    var focused: FocusRequester? = null

    fun atFirst(): Boolean = focused != null && focused === requesters.firstOrNull()
}

internal val LocalDialogActionFocus = androidx.compose.runtime.staticCompositionLocalOf<DialogActionFocus?> { null }

/** The row a dialog's actions stand in, so an action can take its share of it (B-59). */
internal val LocalDialogActionRow = androidx.compose.runtime.staticCompositionLocalOf<RowScope?> { null }

/** A fixture's bare twin, for the actions it composes: their words transparent. False in the kit. */
internal val LocalDialogHidden = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * The window: 280 dp at most, 24 from the screen's sides (and from its top and foot when it is taller, the designer's
 * answer 29), 12 dp corners (`data-r="12"`), the engine's key.
 */
private val WINDOW = 280.dp
private val SIDE = 24.dp
private const val WINDOW_RADIUS = 12.0
private const val WINDOW_KEY = "dialog"

/**
 * The window's padding (`20px 20px 18px`) and its parts' gap (`gap: 10px`). The actions' row is the 48 dp target
 * around the 40 dp button the page's row is, so it stands 4 dp higher than the page's `margin-top: 8px` and the foot
 * gives back the other 4.
 */
private val PAD = 20.dp
private val PAD_FOOT = 14.dp
private val GAP = 10.dp
private val ACTIONS_TOP = 4.dp
private val ACTIONS_GAP = 12.dp

/** The title (Handjet `22px`), the text (`14px`, `line-height: 1.45`) and the actions' words (`14px`, 500), sp. */
private const val TITLE_SIZE = 22
private const val TEXT_SIZE = 14
private const val TEXT_LINE = 1.45f
private const val ACTION_SIZE = 14

/** The primary action's body (`104 × 40`, `data-over="8"`), its words 16 dp in when longer; the plain one's 8. */
private val BUTTON_W = 104.dp
private val BUTTON_H = 40.dp
private const val BUTTON_OVERHANG = 8.0
private val BUTTON_PAD = 16.dp
private val PLAIN_PAD = 8.dp
private val TOUCH = 48.dp

/** The scrim: the page's `rgba(5,6,12,.62)`, in both themes. */
private val SCRIM = Color(0x9E05060C)

/**
 * The pause band (the page's `height: 20px` with a 1 dp edge above and below, `translateX(5px)`), 56 dp above the
 * screen's foot as the page's stands in its 262 dp frame: `rgba(233,242,228,.1)`, its edges `.35` and `rgba(5,6,12,.6)`.
 */
private val BAND = 20.dp
private val BAND_SHIFT = 5.dp
private val BAND_FROM_FOOT = 34.dp
private val BAND_FILL = Color(0x1AE9F2E4)
private val BAND_EDGE_LIGHT = Color(0x59E9F2E4)
private val BAND_EDGE_DARK = Color(0x9905060C)

/**
 * The scrim's and the band's fade, ms, each way: the brief's `play`. The designer's answer 7 keeps it for the scrim, which
 * until B-185 came up with the window over the 320 ms of `pause`; the window now tunes in over the token's 320 ms.
 */
private const val SCRIM_MS = 200.0
