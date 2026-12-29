package io.github.youndie.mutant.surface

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.gen.BodyFrame
import io.github.youndie.mutant.gen.Drip
import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.MorphShape
import io.github.youndie.mutant.gen.MutantGenerator
import io.github.youndie.mutant.gen.Priming
import io.github.youndie.mutant.gen.Primitive
import io.github.youndie.mutant.gen.REST_ROUGH
import io.github.youndie.mutant.gen.Slot
import io.github.youndie.mutant.gen.frame
import io.github.youndie.mutant.gen.frameSteps
import io.github.youndie.mutant.gen.pourFront
import io.github.youndie.mutant.theme.LocalMutantCassette
import io.github.youndie.mutant.theme.LocalMutantColors
import io.github.youndie.mutant.theme.LocalMutantStage
import io.github.youndie.mutant.tokens.MutantBody
import io.github.youndie.mutant.tokens.MutantColors
import io.github.youndie.mutant.tokens.MutantFill
import io.github.youndie.mutant.tokens.MutantGrid
import io.github.youndie.mutant.tokens.MutantMotion
import io.github.youndie.mutant.tokens.MutantProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * This profile with some numbers replaced, as the engine reads a slot's `data-r`, `data-over`, `data-cf`,
 * `data-ow`, `data-wob`, `data-marks` and `data-edge` over its type's (`makeItem`).
 */
internal fun MutantProfile.with(
    radius: Double = this.radius,
    overhang: Double = this.overhang,
    dripShare: Double = this.dripShare,
    outline: Double = this.outline,
    wobble: Double = this.wobble,
    marks: Boolean = this.marks,
    mosaic: Boolean = this.mosaic,
): MutantProfile = MutantProfile(radius, overhang, dripShare, fill, outline, marks, mosaic, wobble, deadPixels, round)

/** The fill a profile asks for, in a theme. */
internal fun MutantColors.fillOf(fill: MutantFill): Color =
    when (fill) {
        MutantFill.Primary -> primary
        MutantFill.Surface -> surface
        MutantFill.SurfaceVariant -> surfaceVariant
        MutantFill.Phosphor -> phosphor
        MutantFill.Magenta -> magenta
    }

/**
 * A generated slime body behind [content] (research D5): the shape of [body]'s profile for this [key] and
 * size, drawn once per tick of the screen's clock, behind the content and outside the bounds — drips hang up
 * to the profile's overhang below the slot and take no space. The content marks its text and icons with
 * [mutantCleanZone]; nothing decorative enters that zone. The body's origin is its own, so its shape travels
 * with it when it moves; a size change regenerates it.
 *
 * [stroke] is the outline's ink, the theme's unless given (the outlined button's accent, `data-stroke`).
 *
 * [profile] is [body]'s unless a composition overrides some of its numbers per slot, as the design's
 * illustrations do with `data-r`, `data-over` and the like ([with]).
 *
 * [calm] is the instance's wear (0.2…1.7); [slip] shifts the fill from the outline (default 1.5 dp in a
 * print theme for bodies that are not round); [shadow] draws the misregistered shadow.
 *
 * [state] is the handoff's: [BodyState.Loading] runs the seek bands, [BodyState.Success] is the clean frame,
 * [BodyState.Disabled] is «нет сигнала» with no slime, [BodyState.Error] adds the red offset outline and the
 * corruption blocks. A body turned [BodyState.Disabled] loses its signal over 300 ms in three steps, a tear band rolling up
 * over it while its fill desaturates, «нет сигнала» from the third; turned back, it tunes in as an appearing body does
 * (B-181, [MutantSignal]). [focused] draws the amber brackets at once and calms the damage to 0.3 over 330 ms (B-243). A press on
 * [interactionSource] boils the body: heat rises to 1 in 320 ms and cools in 480 ms on the screen's clock,
 * and while hot the body is redrawn on the hot tick; [heat] fixes it instead (a fixture, the engine's
 * `data-heat-k`). A finger's press on a body inside a scrolling container heats it only after
 * [HEAT_HOLD_IN_SCROLL_MS], and never when the gesture becomes a scroll or lifts before then (B-189, [MutantPressHold]).
 *
 * A change of [fill] pours the new colour down from the top (`clamp(260 + 5 · h, 300, 620)` ms); a new [slide]
 * request slides the body home from `dx` with its stretch (330 ms). Both step at 12 frames a second and land at
 * once under reduce motion. [pourAt] and [slideAt] fix a progress instead (fixtures, the engine's `data-pour`,
 * `data-slide`); no fixture passes either today, and they stay because dropping them renames the content lambdas of
 * four components in the ABI dump (B-147). [probe] is told the instance each time the body's drawing is built: for
 * tests only, never for a consumer. [heatMachine] is the boil's heat when the caller drives it too, as the menu gives its
 * window a heat impulse (B-201); by default the surface keeps its own. [tune] is the body's own tune-in and leaving
 * (B-179), which its owner follows ([MutantTune]): the body and its content are drawn as the tune's mosaics over the slot,
 * then whole. Inside a [MutantAppear] (or another tuning host) the body instead tells the host its slot. A [fitted] body
 * is one whose owner gives it another size at every tick and scales it between (the pulled tongue): where the browser still
 * builds the size asked for, the instance it has is drawn at that size, not at its own (B-249). [stretch] is how many times its
 * slot's width and height it is drawn at now, about the middle of its top: read on every frame, and drawn as a size on the move
 * is (B-225), its outline and its drips their own (B-261).
 */
@Composable
internal fun MutantSurface(
    body: MutantBody,
    key: String,
    modifier: Modifier = Modifier,
    fill: Color? = null,
    calm: Double = 1.0,
    slip: Double? = null,
    shadow: Color? = null,
    state: BodyState = BodyState.Rest,
    focused: Boolean = false,
    interactionSource: InteractionSource? = null,
    heat: Double? = null,
    slide: SlideRequest? = null,
    pourAt: Pair<Double, Color>? = null,
    slideAt: Pair<Double, Double>? = null,
    profile: MutantProfile = body.profile,
    stroke: Color? = null,
    probe: ((io.github.youndie.mutant.gen.Instance) -> Unit)? = null,
    heatMachine: HeatMachine? = null,
    tune: MutantTune? = null,
    fitted: Boolean = false,
    stretch: (() -> Size)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalMutantColors.current
    val cassette = LocalMutantCassette.current
    val stage = LocalMutantStage.current
    val clock = readMutantClock()
    val registry = remember { CleanZoneRegistry() }
    // B-156: kept across ticks, and given to the pool when the surface leaves, to be taken back by its next composition.
    val keep = remember { BodyKeep() }
    // B-160: a frame built in the frame, kept for the frames after it at the same tick (a slide, a pour, a boil).
    val builtHere = LocalMutantBuiltHereProbe.current
    val frameHere = builtHere?.let { probe -> { probe(key, false) } }
    val inFrame = remember { FrameMemo(frameHere) }
    val inTurn = remember { FrameMemo(frameHere) }
    // B-233: in a [MutantMorphGroup] the body joins those near it. The bodies inside it are its content and join nothing.
    val group = LocalMutantMorphGroup.current
    val member = remember(group != null, clock) { group?.let { MorphMember(it, clock) } }
    if (member != null && group != null) {
        androidx.compose.runtime.DisposableEffect(member, group) {
            member.group = group
            group.add(member)
            onDispose { group.remove(member) }
        }
    }
    member?.key = LocalMutantMorphKey.current
    // B-236: with a [MutantMorphKey] it goes on from the body that had the key before.
    val morphKey = LocalMutantMorphKey.current
    // B-225: and every body, from its own size of a moment ago.
    val turn = remember(morphKey, member) { MorphTurn(morphKey, member) }
    if (morphKey != null && member != null) {
        androidx.compose.runtime.DisposableEffect(turn) { onDispose { turn.leave(clock.nowMs) } }
        androidx.compose.runtime.DisposableEffect(turn, group) {
            val of = member.group
            clock.keyed[morphKey] = of
            onDispose { if (clock.keyed[morphKey] === of) clock.keyed -= morphKey }
        }
    }
    keep.pooled = LocalMutantPoolBodies.current ?: !firstFrameWaits
    val stillOnce = LocalMutantStillLayersOnce.current
    val frameProbe = LocalMutantFrameProbe.current
    val drawnTimeProbe = LocalMutantDrawnTimeProbe.current
    val skipParts = LocalMutantSkipBodyParts.current
    // B-110, a spike: the body's silhouette drawn by a shader from its field, where the platform has one.
    // B-137: the mosaic past the contour is drawn by paths over the outline; such a body keeps its paths.
    val onGpu =
        LocalMutantBodyOnGpu.current && bodyShaderSupported &&
            !io.github.youndie.mutant.theme.LocalMutantMosaicPastContour.current
    val bodyAsImage = LocalMutantBodyAsImage.current
    val rasterProbe = LocalMutantRasterProbe.current
    val scope = rememberCoroutineScope()
    // A body's first instance is built off the frame (B-50), unless the clock is frozen (fixtures, references) or an
    // IDE preview draws it: those draw in their first frame, as before.
    val offFrame = LocalMutantBuildOffFrame.current && !clock.frozen && !LocalInspectionMode.current
    // B-84: a running body's webs follow its drips, not the boil; a still keeps the engine's field.
    val steadyWebs = !clock.frozen
    val ownBoil = remember { HeatMachine() }
    val boil = heatMachine ?: ownBoil
    // B-189: a finger's press inside a scrolling container heats the body only after the tap timeout, and not at all
    // once the gesture became a scroll (its press cancelled) or was lifted before it, as Compose shows it on Android.
    val pressHold = remember { MutantPressHold() }
    pressHold.inLazyItem = androidx.compose.ui.layout.LocalPinnableContainer.current != null
    if (interactionSource != null) {
        androidx.compose.runtime.LaunchedEffect(interactionSource, clock) {
            val relay = this
            var held: kotlinx.coroutines.Job? = null
            interactionSource.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> {
                        if (pressHold.holds()) {
                            held?.cancel()
                            held =
                                relay.launch {
                                    kotlinx.coroutines.delay(HEAT_HOLD_IN_SCROLL_MS)
                                    held = null
                                    boil.press(clock.nowMs)
                                }
                        } else {
                            boil.press(clock.nowMs)
                        }
                    }

                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val waiting = held
                        if (waiting != null) {
                            waiting.cancel()
                            held = null
                        } else {
                            boil.release(clock.nowMs)
                        }
                    }

                    // A mouse only: Compose's clickable reports no hover for a finger (B-63).
                    is androidx.compose.foundation.interaction.HoverInteraction.Enter -> {
                        boil.hover(clock.nowMs)
                    }

                    is androidx.compose.foundation.interaction.HoverInteraction.Exit -> {
                        boil.leave(clock.nowMs)
                    }
                }
            }
        }
    }
    val wear = if (focused) FOCUS_CALM else calm
    val instant = io.github.youndie.mutant.theme.LocalMutantReduceMotion.current
    val moves = remember { BodyMoves() }
    // The instance of the body's last draw: the pour's front is read from it (B-94).
    val drawn = remember { mutableStateOf<Instance?>(null) }
    val drawnPlain = remember { arrayOfNulls<Instance>(1) }
    val p = profile
    val outlineOverride = LocalMutantOutlineOverride.current
    val origin = LocalMutantSlotOrigin.current?.invoke(key)
    val engineSize = LocalMutantSlotSize.current?.invoke(key)
    val engineZone = LocalMutantTextZone.current?.invoke(key)
    // B-48: the screen's keyframe loss takes this body's picture and cuts its band out of it.
    val moshScene = LocalMutantMoshScene.current
    val moshBody = rememberMoshBody(moshScene)
    val windowInfo = LocalWindowInfo.current
    val view = remember(windowInfo) { BodyView { windowInfo.containerSize } }
    val reach = with(androidx.compose.ui.platform.LocalDensity.current) { OFF_SCREEN_REACH.dp.toPx() }
    val bodyFill = fill ?: colors.fillOf(p.fill)
    // B-179: inside a tuning host the body tells it its slot, which the host draws as a mosaic while it tunes in or out.
    // A [tune] of its own is drawn the same way over its own slot.
    val tuneBodies = LocalMutantTuneBodies.current
    val tuned = remember { MutantTunedBody() }
    tuned.fill = bodyFill
    tuned.radius = p.radius
    tuned.seed = "$cassette/$key"
    tuned.member = member
    if (tuneBodies != null) {
        androidx.compose.runtime.DisposableEffect(tuneBodies, tuned) {
            tuneBodies.add(tuned)
            onDispose { tuneBodies.remove(tuned) }
        }
    }
    // B-181: a body losing its signal steps into «нет сигнала» (the draw reads the loss's step), and tunes in on its own
    // slot when enabled again, as B-179's bodies appear.
    val tuneStill = tuneStands(clock)
    val signal = remember { MutantSignal(state) }
    signal.follow(state, clock.nowMs, tuneStill)
    val enableTune = remember { MutantTune(true, clock.nowMs, play = false) }
    // A loss started while the body still tunes in takes over: the tune-in ends where it is.
    if (signal.lost) enableTune.follow(true, clock.nowMs, still = true)
    enableTune.restartFor(signal.enablings, clock.nowMs, tuneStill)
    val steps = io.github.youndie.mutant.theme.LocalMutantSteppedMotion.current
    turn.clean = state == BodyState.Success && group?.lends != null
    // Its words come at the end of the way, on its own fill.
    moves.pourMost = if (turn.clean) MutantMotion.SLIDE_MS else Double.POSITIVE_INFINITY
    turn.hold(
        tuneStill,
        (state != BodyState.Disabled && state != BodyState.Success) || turn.clean,
        tuneBodies?.hidesNow(clock) == true,
        steps,
        wear,
    )
    val pastContour = io.github.youndie.mutant.theme.LocalMutantMosaicPastContour.current
    moves.follow(bodyFill, slide, clock.nowMs, drawnPlain[0]?.slot?.h, steps, instant, colors)
    val look =
        BodyLook(
            fill = bodyFill,
            highlight = highlightFor(bodyFill, colors),
            ink = stroke ?: colors.ink,
            outline = p.outline.toFloat(),
            slip = (slip ?: if (colors.print && !p.round) PRINT_SLIP else 0.0).toFloat(),
            shadow = shadow,
        )
    // B-176: the pause ends the running moves and lands a cooling heat, so lifting it replays nothing.
    if (instant) moves.stand()
    boil.hold(instant, clock.nowMs)
    // B-91: the fill a boiling body shows now, for its words to read against; null at rest. Derived per frame, its
    // readers recompose only when their pick of colour changes.
    val fillNow by androidx.compose.runtime.rememberUpdatedState(bodyFill)
    val colorsNow by androidx.compose.runtime.rememberUpdatedState(colors)
    val heatNow by androidx.compose.runtime.rememberUpdatedState(heat)
    // B-94: while a new fill pours down from the top, what stands under the label is the old fill until the front, its
    // drips included, has passed the label's middle. The instance comes from the body's last draw ([drawn]).
    val instantNow by androidx.compose.runtime.rememberUpdatedState(instant)
    val cassetteNow by androidx.compose.runtime.rememberUpdatedState(cassette)
    val steppedNow by androidx.compose.runtime.rememberUpdatedState(steps)
    val ground =
        remember(boil, clock) {
            androidx.compose.runtime.derivedStateOf {
                // The clock's time is not state; its ticks are. The ground is followed as the body draws its fill (B-104):
                // on every frame while the heat moves (B-241, [HeatMachine.fill]), or, stepped, on the hot tick.
                if (steppedNow) clock.hotTick
                val now = clock.nowMs
                // B-190: a press under the pause stands at heat 1's fill, as the body draws it.
                val pausedPress = instantNow && heatNow == null && boil.on
                val k = heatNow ?: if (pausedPress) 1.0 else boil.at(now)
                val from = moves.pourUnder
                val g = drawn.value
                val p = g?.let { stepped(now - moves.pourSince, moves.pourMs(it.slot.h), steppedNow) } ?: 1.0
                // A pour asked for before the body first draws starts when it does: the old fill stands until then.
                val pouring = from != null && !instantNow && (g == null || p < 1)
                // A pour is drawn on every frame, and its front read on every frame with it.
                if (pouring) clock.frame
                val under =
                    if (pouring && g == null) {
                        from.base
                    } else if (pouring && g != null) {
                        val el = g.slot
                        val depth = MutantGenerator(cassetteNow).pourFront(g, p).depthUnderLabel(el.ox, el.oy, el.w)
                        // B-171: under the front, the picture the pour runs over, bands of an interrupted pour included.
                        if (depth < el.h / 2) from.underLabel(g) else fillNow
                    } else {
                        fillNow
                    }
                // Asked whatever the heat is: at the press it is still 0, and the next frame is to be heard of.
                val smooth = if (steppedNow) null else boil.fill(under, colorsNow, clock, heatNow, instantNow)
                when {
                    k <= 0 && !pouring -> null
                    smooth != null -> smooth
                    pausedPress -> mutantPausedPressFill(under, colorsNow)
                    else -> boilFill(under, colorsNow, k, clock.hotTimeMs(), stepped = true)
                }
            }
        }
    // B-149: whether this body's first frame waits for its build, and the slot and signature a size gives, at layout
    // or at draw.
    val waits = LocalMutantFirstFrameWaits.current ?: firstFrameWaits
    val tickWaits = waits && LocalMutantTickWaits.current
    val setOut = LocalMutantSetOut.current
    val aheadOn = LocalMutantAheadOn.current
    val standInProbe = LocalMutantStandInProbe.current
    val densityNow = androidx.compose.ui.platform.LocalDensity.current.density
    val directionNow = androidx.compose.ui.platform.LocalLayoutDirection.current

    fun slotOf(
        d: Float,
        widthPx: Float,
        heightPx: Float,
    ): Triple<Slot, List<Any?>, DoubleArray?>? {
        val zone = registry.union(d)
        var w = engineSize?.width?.toDouble() ?: (widthPx / d.toDouble())
        var h = engineSize?.height?.toDouble() ?: (heightPx / d.toDouble())
        if (w < 1 || h < 1) return null
        // B-293: the page is scaled, not the body: its size is the one its instance was made for, and so are its words, which another
        // density sets a little wider or narrower.
        val made =
            keep.held.current
                ?.first
                ?.slot
                ?.takeIf { engineSize == null && d != keep.madeAt }
        val steady = made != null && sameButRounded(doubleArrayOf(made.w, made.h), keep.madeAt, doubleArrayOf(w, h), d)
        if (made != null && steady) {
            w = made.w
            h = made.h
        }
        val tz =
            engineZone ?: zone
                ?.let {
                    doubleArrayOf(
                        it.left - MutantGrid.CLEAN_ZONE_HORIZONTAL,
                        it.top - MutantGrid.CLEAN_ZONE_VERTICAL,
                        it.width + 2 * MutantGrid.CLEAN_ZONE_HORIZONTAL,
                        it.height + 2 * MutantGrid.CLEAN_ZONE_VERTICAL,
                    )
                }?.let { now ->
                    made?.textZone?.takeIf { steady && sameButRounded(it, keep.madeAt, now, d, more = WORDS_ROUNDED) }
                        ?: now
                }
        val slot =
            Slot(
                ox = origin?.x?.toDouble() ?: 0.0,
                oy = origin?.y?.toDouble() ?: 0.0,
                w = w,
                h = h,
                r = minOf(p.radius, w / 2, h / 2),
                over = p.overhang * (if (wear < 1) .4 + .6 * wear else 1.0),
                dripShare = p.dripShare,
                wobble = p.wobble,
                round = p.round,
                calm = wear,
                dead = p.deadPixels,
                marks = p.marks,
                edge = p.mosaic,
                textZone = tz ?: doubleArrayOf(-99.0, -99.0, 0.0, 0.0),
                cleanZone =
                    tz?.let { doubleArrayOf(it[0] - 2, it[1] - 2, it[2] + 4, it[3] + 4) }
                        ?: doubleArrayOf(0.0, 0.0, 0.0, 0.0),
            )
        val signature =
            listOf(
                cassette,
                key,
                slot.w,
                slot.h,
                slot.calm,
                body,
                // A profile overridden per slot: its numbers, not its identity, shape the instance. How far the drips hang
                // is the profile's and the wear's, each here by itself (B-243).
                listOf(slot.r, p.overhang, slot.dripShare, slot.wobble, slot.marks, slot.edge),
                tz?.toList(),
                state == BodyState.Disabled || state == BodyState.Success,
                // B-233: a body that may join has a wider grid.
                group?.k,
            )
        return Triple(slot, signature, tz)
    }

    fun newCache() = FieldCache().also { it.joinRadius = group?.k ?: 0.0 }

    fun build(slot: Slot): Triple<Instance, FieldCache, io.github.youndie.mutant.gen.DeadPixels?> {
        val gen = MutantGenerator(cassette)
        val g = gen.instance(slot, key)
        return Triple(g, newCache(), if (slot.dead) gen.deadPixels(g) else null)
    }

    // B-225: a body whose size is on the move is drawn from the instance it has. Once the size has stood for a tick its own is
    // built, off the frame, and the body goes over to it. Under the pause it has its own in one frame. Asked by the body's draw or
    // by a neighbour's before it, so that both draw it from the same one (B-263).
    fun stretchedNow(
        slot: Slot,
        signature: List<Any?>,
    ): Boolean =
        if (!turn.stretches || keep.held.isEmpty) {
            false
        } else if (keep.held.signatureNow == signature) {
            keep.held.settle()
            false
        } else if (!sameBody(keep.held.signatureNow, signature)) {
            turn.drop()
            false
        } else if (!turn.stood(clock.nowMs)) {
            true
        } else if (!offFrame || (waits && !turn.onlyWaits(clock.nowMs) && keep.recentOf(signature) != null)) {
            // Turned back on its way, to what it was: at once, or it would go a frame further first.
            false
        } else if (waits) {
            val now = clock.nowMs
            val gen = MutantGenerator(cassette)

            // B-286: with the very frames the frame that takes it draws: its own, and the one of the body as it was that it goes
            // over from. Both with their layers, which a body on its way is drawn from.
            fun frameOf(
                of: Pair<Instance, FieldCache>,
                at: Double,
                paths: Boolean,
            ) = FirstFrame(
                gen.frame(of.first, of.second, at, 0.0, steadyWebs = steadyWebs, paths = paths, layers = true),
                at,
                paths,
            )
            val tick = maxOf(clock.restTimeMs(), inFrame.drawnAt(now))
            // The tick the next frame falls in.
            val at = clock.nextRestTimeMs().takeIf { it - now <= FRAME_MS } ?: tick
            val paths = !onGpu
            // One it had before needs no building, but its frame of now does.
            val back = keep.recentOf(signature)
            val made =
                keep.held.takeNext(
                    signature,
                    now,
                    scope,
                    inFrame,
                    inTurn,
                    // One that only changes its wear stands as it did until then: nobody sees it wait. One that moves, or that others
                    // join, goes over in the frame they all do; and where no picture may depend on how fast a thread runs, so does it.
                    wait = tickWaits || member != null || !turn.onlyWaits(now),
                    leave = { frameOf(it.first to it.second, tick, paths = false) },
                ) {
                    val built = back ?: build(slot)
                    NextBuilt(built, frameOf(built.first to built.second, at, paths))
                }
            if (made != null) keep.of(signature) { made }
            made == null
        } else {
            // The browser builds it between frames, and the body's own draw asks for that.
            true
        }

    // B-261: what its owner stretches it by now, null where it is as it is laid out.
    fun stretchNow(): Size? = stretch?.invoke()?.takeIf { it.width != 1f || it.height != 1f }

    // The frame the body is drawn from now: its tick's, or its heat's.
    fun pick(
        g: Instance,
        cache: FieldCache,
    ): BodyPick {
        val gen = MutantGenerator(cassette)
        // B-190: under the pause a press is a still frame at heat 1 (D24): the rest frame's shape, with no bubbles,
        // no tremble and no running mosaic, in heat 1's fill; it goes with the release, in its frame.
        val pausedPress = instant && heat == null && boil.on
        // B-193: a hover trembles the outline alone; under the pause it shows that tremble at once, still, at the
        // resting tick's time, as a hover draws nothing else to keep (F-checks-switch-05). Its state is read first,
        // so the mouse's arrival and departure redraw the body under the pause too.
        val mouseOver = boil.hovered
        val hovering = heat == null && !instant && (mouseOver || boil.hoverAt(clock.nowMs) > 0)
        val hot =
            !pausedPress && (heat?.let { it > 0 } ?: (boil.on || boil.at(clock.nowMs) > 0 || hovering))
        // The held drops of a press, not under the pause (B-190).
        val pressedShape = boil.on && !pausedPress

        fun now(): BodyPick {
            // B-220: the two ticks do not fall together, so a body going from one to the other could step back by up to 42
            // ms; it never draws a time before the one it last drew.
            val runs = !clock.frozen && !clock.paused && clock.holds == 0
            val drawnAt = if (clock.frozen) Double.NEGATIVE_INFINITY else inFrame.drawnAt(clock.nowMs)
            val tickAt =
                when {
                    clock.frozen -> clock.nowMs

                    hot -> maxOf(clock.hotTimeMs(), drawnAt)

                    // B-251: nor does another instance of it, which has no frame of that time to go on with.
                    runs -> maxOf(clock.restTimeMs(), drawnAt)

                    else -> clock.restTimeMs()
                }
            // The press's heat, for the fill, the bubbles, the held drops and the running mosaic.
            val k = if (pausedPress) 0.0 else heat ?: boil.at(clock.nowMs)
            // The heat the outline trembles at: the press's, or the hover's where it is the higher (B-193).
            val kt = if (pausedPress) 0.0 else heat ?: boil.trembleAt(clock.nowMs)
            // A resting tick's frame depends on its time alone, and the next tick's time is known: it is built
            // ahead on a background thread and taken here (B-75). A pressed or heated body, a frozen clock and a
            // frame not ready in time build in the frame, as before.
            val resting = offFrame && !hot && !boil.on && kt == 0.0
            // B-153, B-155: in the browser the latest frame done is drawn, a tick or more behind, rather than one built here.
            val early =
                if (resting) {
                    keep.ahead.take(g, tickAt, orEarlier = !waits, wait = tickWaits, notBefore = drawnAt)
                } else {
                    null
                }
            // B-220: a body that has just cooled goes on drawing its last hot frame until a resting one of a later time is
            // there: the next tick's, or in the browser the one still being built. A clock that stands has no next
            // tick, so there the finished resting frame is built at once.
            val kept =
                if (early == null && runs && !hot && !boil.on && kt == 0.0 &&
                    (drawnAt > clock.restTimeMs() || !waits)
                ) {
                    inFrame.builtAt(g, drawnAt)
                } else {
                    null
                }
            val t = if (kept != null) drawnAt else tickAt
            // A pressed or hovered body is drawn by paths from the frame of its press, whose fill the shader's brush
            // would hold until the next tick (B-241).
            val hotPaths = pausedPress || kt > 0 || (heat == null && boil.on)
            val frame =
                early?.frame
                    ?: kept
                    ?: inFrame.of(g, t, kt, k, pressedShape, !onGpu || hotPaths) {
                        gen.frame(
                            g,
                            cache,
                            t,
                            kt,
                            pressed = pressedShape,
                            steadyWebs = steadyWebs,
                            paths = !onGpu || hotPaths,
                            pressHeat = k,
                            layers = stretchNow() != null,
                        )
                    }
            return BodyPick(frame, t, kt, k, pressedShape, early, kept != null, resting, hotPaths)
        }
        // B-233: one frame a tick, whoever asks for it first, the body or a neighbour that joins it.
        val tick =
            if (hot && !clock.frozen) {
                clock.hotTimeMs()
            } else if (clock.frozen) {
                clock.nowMs
            } else {
                clock.restTimeMs()
            }
        return member?.picked(
            listOf(g, tick, hot, boil.on, pausedPress, heat, onGpu, clock.holds, clock.paused, clock.frozen),
            ::now,
        ) ?: now()
    }

    // A body on its way to another place in its own slot is drawn where its layout does not say.
    fun sliding(): Boolean {
        val at = slideAt?.first ?: moves.slideRun.progress(clock.nowMs, instant, steps)
        if (at < 1) clock.frame
        return at < 1
    }

    // B-243: the drips of [g] were they as long as [lengths] has them at [at], at a press's heat [k], and a boil's bubbles.
    fun dripsOf(
        g: Instance,
        at: Double,
        k: Double,
        pressedShape: Boolean,
        lengths: List<Drip>,
    ): List<Primitive> {
        val gen = MutantGenerator(cassette)
        val longer = Instance(g.slot, g.k, g.bottomRadius, g.wave, g.shape, lengths, g.seed)
        return gen.primitives(longer, at, k > 0 || pressedShape) +
            if (k > 0) gen.bubbles(g, at, k) else emptyList()
    }

    // Asked by the body's draw or by a neighbour's before it (B-256).
    fun startTurn() = turn.start(clock, bodyFill, moves, boil.takeIf { heatMachine == null && heat == null })
    turn.follows = { engineSize == null && !fitted && !turn.clean }
    turn.scope = scope.takeIf { offFrame }
    turn.buildsInFrame = waits
    if (member != null) {
        member.turn = turn
        member.density = densityNow
        member.over = p.overhang
        member.radius = p.radius
        member.ink = p.outline
        member.casts = look.shadow != null
        member.red = state == BodyState.Error
        member.rightToLeft = directionNow == androidx.compose.ui.unit.LayoutDirection.Rtl
        member.instant = instant
        member.group.steps = steps
        member.slime = { state != BodyState.Disabled && state != BodyState.Success }
        member.joins = {
            member.slime() && !turn.lent && tuneBodies?.hidden != true &&
                tune?.hides(clock, tuneStill) != true && !enableTune.hides(clock, tuneStill) && !sliding()
        }
        member.asks = { tuneBodies?.bud?.asks(clock.nowMs) == true }
        member.there = { member.built() != null || turn.waits }
        member.comes = { turn.comes }
        member.begin = { if (member.built() != null) startTurn() }
        member.shown = {
            val size = registry.surface?.takeIf { it.isAttached }?.size
            val slot = size?.let { slotOf(densityNow, it.width.toFloat(), it.height.toFloat()) }?.first
            val built = member.built()
            if (built == null) {
                // B-256: what it comes to is still being built: it stands as what it comes from left it.
                slot
                    ?.takeIf { turn.waits && turn.runs(clock) }
                    ?.let { turn.lines(clock, null, null, null, it) { emptyList() } }
                    ?.let { it.body to it.frame.body }
            } else {
                val (g, cache, dead) = built
                startTurn()
                val now = pick(g, cache)
                if (slot != null && turn.buds()) {
                    turn.budding(clock, g, now.frame, dead, slot).let { it.second to it.first.body }
                } else if (slot != null && turn.runs(clock)) {
                    val at = if (now.early != null) keep.ahead.takenAt else now.t
                    turn
                        .lines(clock, g, now.frame, dead, slot) { dripsOf(g, at, now.k, now.pressedShape, it) }
                        .let { it.body to it.frame.body }
                } else {
                    g to now.frame
                }
            }
        }

        member.pick = ::pick
        member.built = {
            // A body arriving is heard of, and one the browser still builds is not waited for: it joins when it is there.
            keep.held.arrivals
            val size = registry.surface?.takeIf { it.isAttached }?.size
            val slotNow = size?.let { slotOf(densityNow, it.width.toFloat(), it.height.toFloat()) }
            if (slotNow == null) {
                null
            } else {
                val (slot, signature, _) = slotNow
                if (keep.held.isEmpty) keep.restore(signature)
                if (offFrame && keep.held.isEmpty && waits) keep.held.takeFirst(signature, inFrame)
                val held = keep.held.current
                val b =
                    if (stretchedNow(slot, signature)) {
                        held
                    } else if (offFrame && !waits &&
                        (held == null || keep.held.signatureNow != signature)
                    ) {
                        held
                    } else {
                        keep.of(signature) { build(slot) }
                    }
                if (b != null) turn.drawnFrom(b.first, clock.nowMs)
                b
            }
        }
        member.next = { at ->
            val b = member.built()
            val resting = b != null && pick(b.first, b.second).resting
            if (b == null || !resting || turn.buds() || member.turns()) {
                null
            } else {
                member.frameAt(b.first, at) {
                    val paths = !onGpu || member.pathsAhead
                    scope.async(aheadDispatcher) {
                        val gen = MutantGenerator(cassette)
                        if (waits) {
                            gen
                                .frame(
                                    b.first,
                                    b.second,
                                    at,
                                    0.0,
                                    pressed = false,
                                    steadyWebs = steadyWebs,
                                    grow = false,
                                    paths = paths,
                                )
                        } else {
                            val built = gen.frameSteps(b.first, b.second, at, 0.0, false, steadyWebs, true, paths)
                            inSteps { built.columns(it) }
                            built.frame()
                        }
                    }
                }
            }
        }
        // What the body is drawn as changed with this composition: those beside it draw their side of it again.
        androidx.compose.runtime.SideEffect { member.group.changed(member) }
    }
    Box(
        modifier
            .then(if (morphKey != null) Modifier.lent(turn) else Modifier)
            .then(if (interactionSource != null) Modifier.mutantPressHoldWatch(pressHold) else Modifier)
            .onSizeChanged { size ->
                // B-284: most of a first build needs the size alone, and a row a lazy list prefetches is measured well before it is
                // placed and drawn. Nothing read here is the measure's to follow.
                androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation {
                    val still = state == BodyState.Disabled || state == BodyState.Success
                    val stands = clock.paused || clock.holds > 0
                    if (waits && offFrame && keep.held.isEmpty && !keep.held.starting && !still && !stands) {
                        slotOf(densityNow, size.width.toFloat(), size.height.toFloat())?.let { (slot, signature, _) ->
                            keep.held.prime(signature, scope) {
                                Priming(MutantGenerator(cassette).instance(slot, key, still = true), newCache())
                            }
                        }
                    }
                }
            }.onGloballyPositioned {
                pressHold.coords = it
                registry.surface = it
                moshBody.coords = it
                tuned.coords = it
                view.place(it, reach)
                if (member != null) {
                    member.group.placed(member, it)
                } else {
                    turn.placed(it, clock.nowMs, densityNow)
                }
                tuneBodies?.placed(clock.nowMs)
                // B-149: no instance yet, and a running clock: ask for the first build, started with the frame's others
                // by the first body drawn in it. A standing clock's first build also makes its image (B-83): in its draw.
                // B-156: a body the pool holds for this key is taken back in the draw instead, where its signature is
                // whole (the clean zones registered by then).
                val pooled = keep.pooled && BodyPool.holds(cassette, key)
                val standing = clock.paused || clock.holds > 0
                if (waits && offFrame && keep.held.isEmpty && !keep.held.starting && !standing && !pooled) {
                    val coords = it
                    FirstBuilds.ask { first ->
                        if (!coords.isAttached || !keep.held.isEmpty) return@ask
                        val (slot, signature, _) =
                            slotOf(densityNow, coords.size.width.toFloat(), coords.size.height.toFloat()) ?: return@ask
                        val still = state == BodyState.Disabled || state == BodyState.Success
                        // B-284: the very frame the body is about to be drawn from, not one like it to fill the cache with. Asked in
                        // some body's draw, which must not take the tick for its own: a still one would be drawn again at the next.
                        val firstAt =
                            androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation {
                                if (clock.frozen) clock.nowMs else clock.restTimeMs()
                            }
                        val paths = !onGpu
                        // Under mosaics, in a window that waits or where it does not show no draw comes for it yet, so a background
                        // thread makes it.
                        val drawsNow =
                            first && setOut == null && view.whereNow(coords, reach) == SHOWN &&
                                androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation {
                                    tuneBodies?.hidden != true && tune?.hides(clock, tuneStill) != true
                                }
                        keep.held.startFirst(signature, scope, here = drawsNow) { filled ->
                            val built = build(slot).let { if (filled == null) it else it.copy(second = filled) }
                            filled?.takenBy(built.first)
                            val frame =
                                if (still) {
                                    null
                                } else {
                                    MutantGenerator(cassette).frame(
                                        built.first,
                                        built.second,
                                        firstAt,
                                        0.0,
                                        pressed = false,
                                        steadyWebs = steadyWebs,
                                        paths = paths,
                                    )
                                }
                            built to frame?.let { FirstFrame(it, firstAt, paths) }
                        }
                    }
                }
            }.then(
                if (tune == null) {
                    Modifier
                } else {
                    Modifier.mutantTuneDraw(tune, clock, tuneStill) { side ->
                        drawTuneMosaic(tuned, size.width / density, size.height / density, side, colors)
                    }
                },
            ).mutantTuneDraw(enableTune, clock, tuneStill) { side ->
                drawTuneMosaic(tuned, size.width / density, size.height / density, side, colors)
            }
            // B-135: a layer of its own, so a tick records the body and its content and nothing beside it.
            .graphicsLayer()
            .drawWithCache {
                // An instance built off the frame arriving invalidates this cache.
                keep.held.arrivals
                // B-149: the frame's first builds start together, every clean zone of the frame registered by now.
                FirstBuilds.start()
                // B-87: a body off the screen builds no tick and reads no clock; its layout tells it when it shows
                // again ([BodyView.place]). Off the window it draws nothing; outside a box it is laid out in but on the
                // window, which that box may not clip, it draws its last picture.
                view.flips
                val last = moshBody.draw
                val where = view.whereNow(registry.surface, reach)
                if (last != null && where != SHOWN) {
                    if (where == OFF_WINDOW) return@drawWithCache onDrawBehind {}
                    return@drawWithCache moshBehind(moshScene, moshBody, snapshot = moshBody.snapshot, block = last)
                }
                val d = density
                // B-181: the loss of signal's step, the body redrawn on every frame while it runs. Under its first two
                // steps the body still shows what it was, its fill desaturating a third at each, with the tear band over it;
                // on the third it is «нет сигнала» under the band.
                val loss = signal.step(clock.nowMs, tuneStill)
                if (loss != null) clock.frame
                val losing = loss != null && loss < SIGNAL_LOSS_STEPS - 1
                val shownState =
                    if (losing) {
                        signal.from.takeIf {
                            it != BodyState.Disabled
                        } ?: BodyState.Rest
                    } else {
                        state
                    }
                val baseFill =
                    if (losing) {
                        mixColor(look.fill, disabledFill(look.fill, look.highlight, colors), signalLossShare(loss), 0.0)
                    } else {
                        look.fill
                    }
                val gen = MutantGenerator(cassette)
                val (slot, signature, tz) = slotOf(d, size.width, size.height) ?: return@drawWithCache onDrawBehind {}
                val tearHeight = disabledBandHeight(slot.h)
                val tearTop = loss?.let { signalTearTop(slot, tearHeight, it) }
                moshBody.zone = tz
                val still = state == BodyState.Disabled || state == BodyState.Success
                // B-190: under the pause a press is a still frame at heat 1 (D24): the rest frame's shape, with no bubbles,
                // no tremble and no running mosaic, in heat 1's fill; it goes with the release, in its frame.
                val pausedPress = instant && heat == null && boil.on
                val build = { build(slot) }
                val speckle = Speckle.of(cassette, stage, REST_ROUGH * wear)

                // B-243: the instance held may still be the one of the wear before.
                fun speckleOf(g: Instance?): Speckle =
                    if (g == null || g.slot.calm == wear) {
                        speckle
                    } else {
                        Speckle.of(cassette, stage, REST_ROUGH * g.slot.calm)
                    }

                // B-241: the body's fill as it is drawn: a hot one's is read here, in the draw, on every frame while its heat
                // moves; its paths stay those of the hot tick. Stepped, it is the tick's too, taken with the paths.
                fun BodyLook.hotNow(): BodyLook =
                    if (steps) this else filled(boil.fill(baseFill, colors, clock, heat, instant))

                // The look of [g]'s frame [f] at time [tt] and heat [kk]; its fill is unheated unless the motion is stepped ([hotNow]).
                fun lookAt(
                    g: Instance,
                    f: BodyFrame,
                    tt: Double,
                    kk: Double,
                ): BodyLook {
                    val outline = outlineOverride?.invoke(key) ?: outlineWidth(g, p.outline, f.boilPhase, f.boil)
                    return BodyLook(
                        if (!steps) {
                            baseFill
                        } else if (pausedPress) {
                            mutantPausedPressFill(
                                baseFill,
                                colors,
                            )
                        } else {
                            boilFill(baseFill, colors, kk, tt, stepped = true)
                        },
                        look.highlight,
                        look.ink,
                        outline,
                        look.slip,
                        look.shadow,
                        p.outline.toFloat(),
                    )
                }

                // What a body's picture is drawn with at time [tt] and heat [kk], from its frame; its fill is unheated
                // unless the motion is stepped ([hotNow]).
                fun pictureOf(
                    g: Instance,
                    f: BodyFrame,
                    tt: Double,
                    kk: Double,
                    joined: BodyPaths? = null,
                ): BodyPicture =
                    BodyPicture(
                        joined ?: BodyPaths.of(f),
                        lookAt(g, f, tt, kk),
                        gen.decorOf(g, shownState, focused, kk, tt, colors),
                    )

                // B-163: whether this body's decorations need its paths (B-131's list): its frames are then built with them,
                // ahead as well, so the frame never builds them itself.
                fun decorNeedsPaths(
                    g: Instance,
                    tt: Double,
                ): Boolean {
                    val decor = gen.decorOf(g, shownState, focused, 0.0, tt, colors)
                    return decor.runningMosaic != null || decor.errorBlocks.isNotEmpty() || decor.bands.isNotEmpty() ||
                        decor.errorOutline != null
                }

                // B-131: the shader's brush with every decoration, or null where the body keeps its paths: anything else
                // drawn under the clip, or a surface off whole pixels, whose grid the still layers' image would miss.
                fun shaderOf(
                    g: Instance,
                    f: io.github.youndie.mutant.gen.BodyFrame,
                    dead: io.github.youndie.mutant.gen.DeadPixels?,
                    tt: Double,
                    kk: Double,
                    joined: BodyPaths? = null,
                ): androidx.compose.ui.graphics.Brush? {
                    val pic = pictureOf(g, f, tt, kk, joined)
                    val decor = pic.decor
                    if (decor.runningMosaic != null || decor.errorBlocks.isNotEmpty() || decor.bands.isNotEmpty() ||
                        decor.errorOutline != null
                    ) {
                        return null
                    }
                    val layers = listOf(BodyPart.Speckle, BodyPart.Mosaic, BodyPart.DeadPixels).any { it !in skipParts }
                    val still =
                        if (!layers) {
                            null
                        } else {
                            if (!onWholePixels(registry.surface)) return null
                            val grid = Offset(slot.ox.toFloat(), slot.oy.toFloat())
                            keep.stillLayers.of(
                                g,
                                listOf(
                                    look.slip,
                                    colors,
                                    d,
                                    layoutDirection,
                                    skipParts,
                                    cassette,
                                    stage,
                                    g.slot.calm,
                                    dead,
                                    grid,
                                ),
                            ) {
                                stillLayersImage(
                                    g,
                                    look.slip,
                                    colors,
                                    speckleOf(g),
                                    Offset.Zero,
                                    dead,
                                    skipParts,
                                    d,
                                    layoutDirection,
                                    grid.x,
                                    grid.y,
                                )
                            }
                        }
                    val flow =
                        if (BodyPart.FlowLines in
                            skipParts
                        ) {
                            io.github.youndie.mutant.gen.GenPath.Empty
                        } else {
                            f.flowLines
                        }
                    return bodyShaderBrush(f.field, slot, pic.look, d, still, flow, joined?.texels)
                }

                // B-117: the body's still layers, drawn once for its instance and what they are drawn with.
                fun stillOf(
                    g: Instance,
                    dead: io.github.youndie.mutant.gen.DeadPixels?,
                    inFrame: Boolean,
                ): StillImage? {
                    if (!stillOnce) return null
                    // The surface's grid, the slot's origin at its pixel (0, 0): the tick's image is drawn on it (B-115), and
                    // so is the frame, where the surface stands on whole pixels; elsewhere the layers are drawn as before.
                    // A frozen clock (fixtures, references) draws them as before, as it draws vectors and no tick image (B-82).
                    if (inFrame && (clock.frozen || moshScene != null || !onWholePixels(registry.surface))) return null
                    val grid = Offset(slot.ox.toFloat(), slot.oy.toFloat())
                    return keep.stillLayers.of(
                        g,
                        listOf(
                            look.slip,
                            colors,
                            d,
                            layoutDirection,
                            skipParts,
                            cassette,
                            stage,
                            g.slot.calm,
                            dead,
                            grid,
                        ),
                    ) {
                        stillLayersImage(
                            g,
                            look.slip,
                            colors,
                            speckleOf(g),
                            Offset.Zero,
                            dead,
                            skipParts,
                            d,
                            layoutDirection,
                            grid.x,
                            grid.y,
                        )
                    }
                }

                // B-166: what a body's picture is drawn with besides its frame — a brush built ahead bakes them in, and is
                // used only while they are still what it was built with: a chip chosen pours its new fill in, and drew
                // its old one again from a brush built ahead before it was chosen once the pour was over.
                fun lookOf(
                    g: Instance,
                    dead: io.github.youndie.mutant.gen.DeadPixels?,
                ): List<Any?> =
                    listOf(
                        outlineOverride?.invoke(key),
                        look.fill,
                        look.highlight,
                        look.ink,
                        look.outline,
                        look.slip,
                        look.shadow,
                        colors,
                        shownState,
                        focused,
                        layoutDirection,
                        skipParts,
                        cassette,
                        stage,
                        g.slot.calm,
                        dead,
                    )

                // B-82: everything the image of a resting body depends on besides its frame. An image built ahead is
                // used only if these are still what they were when it was prepared.
                fun imageInputsOf(
                    g: Instance,
                    dead: io.github.youndie.mutant.gen.DeadPixels?,
                ): List<Any?>? = if (bodyAsImage) lookOf(g, dead) else null

                // A resting frame at [next], built off the frame, with its image when the body is drawn as one (B-75, B-82).
                fun aheadOf(
                    g: Instance,
                    dead: io.github.youndie.mutant.gen.DeadPixels?,
                    next: Double,
                    band: Rect?,
                    f: io.github.youndie.mutant.gen.BodyFrame,
                    parts: List<JoinPart> = emptyList(),
                    joined: BodyPaths? = null,
                ): Ahead {
                    // B-110: a body the shader draws gets its brush ahead, with its frame, and no image; a joined one is
                    // drawn by its paths (B-233).
                    if (onGpu) {
                        return Ahead(
                            f,
                            null,
                            lookOf(g, dead),
                            if (joined == null ||
                                joined.texels != null
                            ) {
                                shaderOf(g, f, dead, next, 0.0, joined)
                            } else {
                                null
                            },
                            parts,
                            joined,
                            d,
                        )
                    }
                    val inputs = imageInputsOf(g, dead)
                    val image =
                        inputs?.let {
                            val t0 =
                                kotlin.time.TimeSource.Monotonic
                                    .markNow()
                            val pic = pictureOf(g, f, next, 0.0, joined)
                            val still = stillOf(g, dead, inFrame = false)
                            val spare = if (joined != null) group?.spill(parts[0]) ?: 0.0 else 0.0
                            rasterisedBody(g, slot.ox, slot.oy, d, layoutDirection, band, spare) {
                                drawBody(
                                    g,
                                    pic.paths,
                                    pic.look,
                                    colors,
                                    speckleOf(g),
                                    Offset.Zero,
                                    dead,
                                    pic.decor,
                                    null,
                                    skipParts,
                                    still,
                                    pastContour,
                                )
                            }.also {
                                rasterProbe?.invoke(
                                    t0.elapsedNow().inWholeNanoseconds,
                                    it.image.width * it.image.height * 4L,
                                )
                            }
                        }
                    return Ahead(f, image, inputs, null, parts, joined, d)
                }

                fun buildAhead(
                    g: Instance,
                    cache: FieldCache,
                    dead: io.github.youndie.mutant.gen.DeadPixels?,
                    next: Double,
                    band: Rect?,
                    grow: Boolean = false,
                ): Ahead {
                    // Built off the frame's thread: the field's grid is not grown here (B-97), but for a body's first
                    // frame in the browser, whose one thread is the frame's too (B-153).
                    val f =
                        gen.frame(
                            g,
                            cache,
                            next,
                            0.0,
                            pressed = false,
                            steadyWebs = steadyWebs,
                            grow = grow,
                            paths = !onGpu || decorNeedsPaths(g, next),
                            layers = turn.layered || (fitted && !waits) || stretchNow() != null,
                        )
                    return aheadOf(g, dead, next, band, f)
                }

                // B-161: in the browser the frame's field is built a few columns at a time, the thread let go to the
                // page's frames every few milliseconds, so a build between two frames does not hold the next one up.
                suspend fun buildAheadInSteps(
                    g: Instance,
                    cache: FieldCache,
                    dead: io.github.youndie.mutant.gen.DeadPixels?,
                    next: Double,
                    band: Rect?,
                    grow: Boolean,
                ): Ahead {
                    val steps =
                        gen.frameSteps(
                            g,
                            cache,
                            next,
                            0.0,
                            false,
                            steadyWebs,
                            grow,
                            !onGpu || decorNeedsPaths(g, next),
                            layers = turn.layered || (fitted && !waits) || stretchNow() != null,
                        )
                    inSteps { steps.columns(it) }
                    return aheadOf(g, dead, next, band, steps.frame())
                }

                // B-251: a new instance that comes after the body has boiled past the tick of its [first] frame, that of [at], is
                // given a later one before it is taken, the one it replaces standing for it. That one, building nothing more of
                // its own the while, has at most one frame under way: a second round is later than any it draws. A hot body
                // is built in the frame whatever is here.
                suspend fun inTime(
                    built: Triple<Instance, FieldCache, io.github.youndie.mutant.gen.DeadPixels?>,
                    first: Ahead,
                    at: Double,
                ): Pair<Ahead, Double> {
                    var its = first to at
                    try {
                        repeat(LATER_FRAMES) {
                            val drawnAt = if (clock.frozen) Double.NEGATIVE_INFINITY else inFrame.drawnAt(clock.nowMs)
                            if (its.second >= drawnAt) return its
                            keep.ahead.gives = true
                            val later = maxOf(clock.restTimeMs(), drawnAt)
                            val (g, cache, dead) = built
                            val next =
                                scope.async(aheadOn) { buildAheadInSteps(g, cache, dead, later, null, grow = true) }
                            its = next.await() to later
                        }
                        return its
                    } finally {
                        keep.ahead.gives = false
                    }
                }

                // The instance of this signature, built between frames or taken back from those the surface held before, with its
                // frame; the one it replaces is drawn until then (B-162, B-266).
                fun builtBetweenFrames(inTurn: Boolean) =
                    keep.buildOffFrame(
                        signature,
                        scope,
                        clock.restTimeMs(),
                        aheadOn,
                        inTurn,
                        renew = ::inTime,
                        picture = { (g, cache, dead), at ->
                            if (still) null else buildAheadInSteps(g, cache, dead, at, null, grow = true)
                        },
                        build = build,
                    )

                // B-236: the body on its way from another, or, while what it comes to is not built, as that one left it.
                fun drawTurn(
                    slot: Slot,
                    moment: MorphMoment?,
                    to: Instance? = null,
                    pour: BodyPour? = null,
                    decor: BodyDecor = BodyDecor(),
                    joined: BodyPaths? = null,
                ): androidx.compose.ui.draw.DrawResult {
                    val m = moment ?: turn.moment(clock, null, null, null, slot, look)
                    // B-256: it is joined by what it comes from until its own body is there.
                    val held =
                        joined ?: member?.takeIf { moment == null }?.let {
                            it.stirred
                            val beside = it.group.beside(it, m.body, m.frame.body)
                            if (beside.isEmpty()) {
                                null
                            } else {
                                it
                                    .pathsWith(beside.map { b -> b.g }, beside.map { b -> b.part })
                            }
                        }
                    val here = m.body.slot
                    val f = m.frame
                    val paths =
                        held
                            ?: BodyPaths(f.contour.toPath(), f.highlight.toPath(), f.flowLines.toPath(evenOdd = false))
                    val poured =
                        if (to == null) {
                            m.under
                        } else {
                            pour?.let { was ->
                                BodyPour(
                                    was.front.fitted(to.slot, here),
                                    was.base,
                                    was.bands.map { (path, color) -> path.fitted(to.slot, here) to color },
                                )
                            }
                        }
                    val origin = Offset((f.x - slot.ox).toFloat(), (f.y - slot.oy).toFloat())
                    return moshBehind(moshScene, moshBody) {
                        scale(d, Offset.Zero) {
                            translate(-slot.ox.toFloat(), -slot.oy.toFloat()) {
                                drawBody(
                                    m.body,
                                    paths,
                                    m.look,
                                    colors,
                                    m.speckle ?: if (turn.clean) Speckle.None else speckleOf(to),
                                    origin,
                                    m.dead,
                                    decor,
                                    poured,
                                    skipParts,
                                    null,
                                    pastContour,
                                    moves = true,
                                )
                            }
                        }
                    }
                }
                // B-156: a body this signature left in the pool is taken back, with its last frame: nothing to build.
                if (keep.held.isEmpty) keep.restore(signature)
                // B-277: in a window that has not set out yet nothing shows: its first build is not waited for.
                if (setOut != null && keep.held.isEmpty && setOut.holds(keep.held)) return@drawWithCache onDrawBehind {}
                // B-284: nor under the mosaics it tunes in behind, which stand for 213 ms and need no body. Asked on every frame of
                // them; the frame that shows the body waits for what is still missing. Not where a picture must not depend on how fast
                // that thread ran ([LocalMutantTickWaits]): a body's first frame has no still layers yet, two levels off with them.
                if (!tickWaits && keep.held.isEmpty && keep.held.starting && !keep.held.firstDone &&
                    (tuneBodies?.hidden == true || tune?.hides(clock, tuneStill) == true)
                ) {
                    return@drawWithCache onDrawBehind {}
                }
                // B-286: nor does one that does not show yet, a carousel's card past its edge: it is told when it does ([BodyView.place]).
                if (!tickWaits && where != SHOWN && keep.held.isEmpty && keep.held.starting && !keep.held.firstDone) {
                    return@drawWithCache onDrawBehind {}
                }
                // B-149: a first build started for this frame is taken here, waited for.
                if (offFrame && keep.held.isEmpty && waits) {
                    if (keep.held.starting && !keep.held.firstDone) builtHere?.invoke(key, true)
                    keep.held.takeFirst(signature, inFrame)
                }
                if (offFrame && keep.held.isEmpty) {
                    // The static layers are what makes a first frame ten times a warm one: where the frame cannot wait
                    // for another thread (the browser), they are built there with the instance and the body is drawn
                    // from the frame that takes them, a stand-in until then (B-50, B-149).
                    val warmAt = clock.nowMs
                    // B-83: a clock that stands (held by a dialog, paused) has no next tick, so a body under it would
                    // never be given an image and would draw its vectors on every frame something else asks for. Its
                    // first build also rasterises it for the time it stands at, and the body draws that image from its
                    // first frame: nothing switches under the stopped clock.
                    val firstAt = clock.restTimeMs()
                    val firstImage =
                        bodyAsImage && !still && heat == null && !boil.on && (clock.paused || clock.holds > 0)
                    val firstOf = {
                        val built = build()
                        val (g, cache, dead) = built
                        val first =
                            when {
                                // A standing clock has no next tick to follow a scroll: its one image is the whole body.
                                firstImage -> {
                                    buildAhead(g, cache, dead, firstAt, null)
                                }

                                !still -> {
                                    null.also {
                                        gen.frame(
                                            g,
                                            cache,
                                            warmAt,
                                            0.0,
                                            pressed = false,
                                            steadyWebs = steadyWebs,
                                        )
                                    }
                                }

                                else -> {
                                    null
                                }
                            }
                        built to first
                    }
                    if (waits) {
                        // Nothing was started for this frame (a standing clock, a slot changed since layout): built here.
                        val (built, first) = firstOf()
                        keep.held.of(signature) { built }
                        first?.let { keep.ahead.preset(built.first, firstAt, it) }
                    } else {
                        // B-153: in the browser the first build is a task of its own between frames, never the frame's,
                        // and it is the whole first picture: the frame of the tick it is drawn at, with its brush or its
                        // image, so the frame that takes it builds nothing.
                        keep.held.buildOffFrame(
                            signature,
                            scope,
                            on = aheadOn,
                            taken = { built, first: Ahead? ->
                                first?.let { keep.ahead.preset(built.first, firstAt, it) }
                            },
                        ) {
                            val built = build()
                            val (g, cache, dead) = built
                            built to if (still) null else buildAheadInSteps(g, cache, dead, firstAt, null, grow = true)
                        }
                        if (turn.waits && turn.runs(clock)) return@drawWithCache drawTurn(slot, null)
                        // B-237: one that is to come out of its neighbour is still in it.
                        if (turn.buds()) return@drawWithCache onDrawBehind {}
                        standInProbe?.invoke()
                        // B-177: the stand-in draws the body's state, its heat and its stroke, as far as no instance is needed.
                        val standInHeat = heat ?: boil.at(clock.nowMs)
                        val standInHot = heat?.let { it > 0 } ?: (boil.on || boil.hovered || standInHeat > 0)
                        val standIn =
                            StandInState(
                                state,
                                focused,
                                if (steps) standInHeat else 0.0,
                                if (standInHot) clock.hotTimeMs() else clock.restTimeMs(),
                                "${gen.cassette}/$key",
                                gen,
                                colors,
                            ) { StagePatterns.of(cassette, stage) }
                        return@drawWithCache onDrawBehind {
                            val hotLook =
                                if (steps) {
                                    look
                                } else {
                                    look
                                        .filled(boil.fill(look.fill, colors, clock, heat, instant))
                                }
                            drawStandIn(slot, hotLook, d, standIn)
                        }
                    }
                }
                // B-162: in the browser a body whose slot changed (a text zone, a size settled once its font came) goes
                // on drawing the instance it has while the new one is built between frames, never in the frame.
                val held = keep.held.current
                if (sliding()) turn.drop()
                val stretched =
                    stretchedNow(slot, signature)
                if (stretched && !waits && offFrame && turn.stood(clock.nowMs)) {
                    builtBetweenFrames(inTurn = false)
                }
                val later = !stretched && !waits && offFrame && held != null && keep.held.signatureNow != signature
                if (later) builtBetweenFrames(inTurn = fitted)
                if (later && turn.waits && turn.runs(clock)) return@drawWithCache drawTurn(slot, null)
                val (g, cache, dead) = if (later || stretched) checkNotNull(held) else keep.of(signature, build)
                turn.drawnFrom(g, clock.nowMs)
                if (!stretched) turn.fits()
                member?.bud?.ready(clock.nowMs)
                startTurn()
                // Compared through a plain reference: reading the state here would make this cache depend on its own write.
                keep.drawnAt(g, d)
                if (drawnPlain[0] !== g) {
                    drawnPlain[0] = g
                    drawn.value = g
                }
                probe?.invoke(g)
                if (turn.clean && shownState == BodyState.Success) {
                    // B-274: a clean frame on its way from the body it comes out of, or that goes on from it, which has slime.
                    val now = clock.nowMs
                    val poured = if (instant) 1.0 else stepped(now - moves.pourSince, moves.pourMs(slot.h), steps)
                    val under = moves.pourUnder?.takeIf { poured < 1 }
                    if (under != null) clock.frame
                    val plain = Instance(g.slot, g.k, g.bottomRadius, g.wave, g.shape, emptyList(), g.seed)
                    val own =
                        BodyLook(look.fill, look.highlight, look.ink, look.outline, shadow = null)
                    val moment =
                        if (turn.runs(clock) || under != null) {
                            turn.moment(clock, plain, null, null, slot, own)
                        } else {
                            null
                        }
                    turn.showed(clock, plain, null, moment, { moment?.look ?: own }, bodyFill, Speckle.None, boil, d, {
                        turn.shapeOf(plain, null)
                    }) { at -> moves.picture(g, bodyFill, at, steps, instant) }
                    if (moment != null) {
                        val pour =
                            under?.let { was ->
                                BodyPour(
                                    gen.pourFront(g, poured).toPath(),
                                    was.base,
                                    was.bands.filter { it.p > poured }.map { it.path(g) to it.color },
                                )
                            }
                        return@drawWithCache drawTurn(slot, moment, g, pour)
                    }
                }
                if (shownState == BodyState.Disabled || shownState == BodyState.Success) {
                    if (shownState == BodyState.Disabled && slot.edge && slot.w >= 40 &&
                        g.mosaicTiles.isEmpty()
                    ) {
                        gen.edgeMosaic(g)
                    }
                    val patterns = StagePatterns.of(cassette, stage)
                    return@drawWithCache moshBehind(moshScene, moshBody) {
                        scale(d, Offset.Zero) {
                            translate(-slot.ox.toFloat(), -slot.oy.toFloat()) {
                                if (shownState == BodyState.Disabled) {
                                    drawDisabledBody(
                                        g,
                                        look.fill,
                                        look.highlight,
                                        colors,
                                        p.outline.toFloat(),
                                        patterns,
                                        Offset.Zero,
                                        tearTop,
                                    )
                                } else {
                                    // B-249: another size's, until its own is built: a clean body has no drip to scale.
                                    val late = fitted && later
                                    val sx = if (late) (slot.w / g.slot.w).toFloat() else 1f
                                    val sy = if (late) (slot.h / g.slot.h).toFloat() else 1f
                                    scale(sx, sy, Offset(slot.ox.toFloat(), slot.oy.toFloat())) {
                                        drawCleanBody(g, baseFill, look.highlight, look.ink, p.outline.toFloat())
                                    }
                                    // B-181: a clean frame losing its signal tears as a slime body does.
                                    if (tearTop != null) {
                                        drawTearBand(slot, tearTop, tearHeight, disabledShiftOf(g.seed), colors) {
                                            drawCleanBody(g, baseFill, look.highlight, look.ink, p.outline.toFloat())
                                        }
                                    }
                                    // A Success body is still a control: its keyboard focus shows (B-57).
                                    if (focused) drawBrackets(g, colors.focus)
                                }
                            }
                        }
                    }
                }
                val now0 = pick(g, cache)
                val (t, kt, k) = Triple(now0.t, now0.kt, now0.k)
                val pressedShape = now0.pressedShape
                val early = now0.early
                val resting = now0.resting
                val hotPaths = now0.hotPaths
                var frame = now0.frame
                member?.stirred
                // B-237: out of a neighbour or into it, it is joined as its picture is.
                // B-286: while the instance of another wear is built, in the size it has, it stands as it did. A focus shows on the
                // body at once.
                val asItWas =
                    stretched && member == null && !focused && g.slot.calm != FOCUS_CALM && g.slot.w == slot.w &&
                        g.slot.h == slot.h &&
                        turn.onlyWaits(clock.nowMs)
                val moving = turn.runs(clock) && !asItWas
                val beside =
                    if (member == null) {
                        emptyList()
                    } else if (moving) {
                        checkNotNull(member.shown()).let { (of, drawn) -> member.group.beside(member, of, drawn) }
                    } else {
                        member.group.beside(member, g, frame)
                    }
                val parts = beside.map { it.part }
                val joined =
                    when {
                        member == null || parts.isEmpty() -> null
                        early != null && early.frame === frame && early.beside == parts -> early.joined
                        else -> member.pathsWith(beside.map { it.g }, parts, onGpu && !hotPaths && !moving)
                    }
                // B-86: what the window shows of the body now, in the surface's pixels; an image covering less is not drawn.
                val shown = registry.surface?.takeIf { it.isAttached }?.let { view.shownOf(it) }
                // B-155, B-284: the next tick is built ahead from the first, whatever its cache still lacks filled there. A clock
                // that stands has no next tick, and the picture of one would take the place of the body's own (B-83).
                val runs = !clock.paused && clock.holds == 0
                if (resting && !keep.ahead.gives && (runs || !waits)) {
                    // B-89: the next tick's time as the clock will read it, so the frame built for it is found.
                    val next = clock.nextRestTimeMs()
                    // B-233: a body in a group shares the frame with those that join it, and is joined there too.
                    member?.pathsAhead = onGpu && decorNeedsPaths(g, next)
                    val shared = member?.next(next)
                    val besideNext = if (shared == null) null else member.group.besideAt(member, next)
                    keep.ahead.prepare(g, next, shown, scope, aheadOn) { band ->
                        val f = shared?.orNull()
                        if (f != null) {
                            val frames = besideNext?.map { it.frame.orNull() }
                            if (frames.isNullOrEmpty() || null in frames) {
                                aheadOf(g, dead, next, band, f)
                            } else {
                                val nextParts = besideNext.mapIndexed { i, b -> b.part(checkNotNull(frames[i])) }
                                val with =
                                    member.group
                                        .joinedAhead(
                                            besideNext.map { it.g },
                                            nextParts,
                                            onGpu && !decorNeedsPaths(g, next),
                                        )
                                aheadOf(g, dead, next, band, f, nextParts, with)
                            }
                        } else if (waits) {
                            buildAhead(
                                g,
                                cache,
                                dead,
                                next,
                                band,
                            )
                        } else {
                            buildAheadInSteps(g, cache, dead, next, band, true)
                        }
                    }
                }
                val now = clock.nowMs
                val pourP =
                    pourAt?.first ?: if (instant) 1.0 else stepped(now - moves.pourSince, moves.pourMs(slot.h), steps)
                val pourUnder = pourAt?.second?.let { MutantPourUnder(it) } ?: moves.pourUnder
                val run = moves.slideRun
                val slideP = slideAt?.first ?: run.progress(now, instant, steps)
                val slideDx = slideAt?.second ?: run.dx
                val slideDy = if (slideAt != null) 0.0 else run.dy
                // B-171: a re-aimed run's stretch, eased from what it showed; the engine's own where nothing was carried.
                val slideSx = if (slideAt != null || slideP >= 1) null else run.stretchX(slideP)
                val slideSy = if (slideAt != null || slideP >= 1) null else run.stretchY(slideP)
                // A running transition is evaluated on every frame, as the engine does, so its steps keep to the event.
                if (pourP < 1 || slideP < 1) clock.frame
                val pour =
                    if (pourP < 1 && pourUnder != null) {
                        BodyPour(
                            gen.pourFront(g, pourP).toPath(),
                            pourUnder.base,
                            // A band the front has passed is covered; drawn, its edge would leave a hairline seam.
                            pourUnder.bands.filter { it.p > pourP }.map { it.path(g) to it.color },
                        )
                    } else {
                        null
                    }
                // B-110: a pouring or sliding body is drawn by paths, as before; so is a press under the pause, as a hot body is (D23),
                // and a hovered one, whose outline trembles hot (B-193).
                val byPathsNow = onGpu && (pour != null || slideP < 1 || hotPaths || losing)
                // B-233: a joined body has its paths from the join, whatever its frame was built with.
                val drawnNow = if (early != null && (joined != null || !byPathsNow)) keep.ahead.takenAt else t
                inFrame.drawn(drawnNow)
                drawnTimeProbe?.invoke(key, drawnNow, byPathsNow || (early == null && !now0.kept))

                // B-225: the frame with its layers: a body alone keeps them only while it is on its way.
                fun layers(): BodyFrame =
                    if (frame.field.layers != null) {
                        frame
                    } else {
                        inTurn.of(g, drawnNow, kt, k, pressedShape, false) {
                            gen.frame(
                                g,
                                cache,
                                drawnNow,
                                kt,
                                pressed = pressedShape,
                                steadyWebs = steadyWebs,
                                paths = false,
                                pressHeat = k,
                                layers = true,
                            )
                        }
                    }

                fun lookNow() = lookAt(g, frame, t, k).hotNow()

                // B-249: one whose size its owner changes at every tick is stretched to it, its drips and its outline as they
                // are, until that size is built: scaled, a tongue of 10 dp drawn at 34 had drips three times its own.
                val by = stretchNow()
                val stretchedNow = moving || (fitted && later) || by != null
                val slotNow = if (by == null) slot else slot.stretched(by)
                val moment =
                    if (stretchedNow) {
                        turn.moment(clock, g, layers(), dead, slotNow, lookNow()) {
                            dripsOf(g, drawnNow, k, pressedShape, it)
                        }
                    } else {
                        null
                    }
                turn.showed(clock, g, dead, moment, { moment?.look ?: lookNow() }, bodyFill, speckleOf(g), boil, d, {
                    MorphShape.of(g, layers())
                }) { at ->
                    moves.picture(g, boil.fill(bodyFill, colors, clock, heat, instant), at, steps, instant)
                }
                if (moment != null) {
                    val decor =
                        if (turn.hidesWords(clock)) {
                            BodyDecor()
                        } else {
                            gen.decorOf(moment.body, shownState, focused, k, t, colors)
                        }
                    return@drawWithCache drawTurn(slot, moment, g, pour, decor, joined)
                }
                if (joined != null && (byPathsNow || joined.texels == null)) {
                    // Drawn below, from [joined].
                } else if (byPathsNow) {
                    frame =
                        inFrame.of(g, t, kt, k, pressedShape, true) {
                            gen.frame(g, cache, t, kt, pressed = pressedShape, steadyWebs = steadyWebs, pressHeat = k)
                        }
                } else if (onGpu) {
                    val shaded =
                        early?.shaded.takeIf {
                            // B-293: scaled, a page draws the brush it has larger or smaller, and has a sharp one with the next tick: made
                            // here for every body at once they stopped it.
                            early?.frame === frame && early.joined === joined && early.inputs == lookOf(g, dead) &&
                                (early.density == d || runs)
                        } ?: shaderOf(g, frame, dead, t, k, joined)
                    if (shaded != null) {
                        view.drawn = null
                        frameProbe?.invoke(early != null, false, frame.steadyWebs)
                        val ox = slot.ox.toFloat()
                        val oy = slot.oy.toFloat()
                        // B-133: the keyframe loss's snapshot is a CPU bitmap, where the shader would run pixel by pixel;
                        // there the body draws by paths, built only when a loss takes its snapshot.
                        // B-154: the snapshot draws each of its strips with this, so the frame is built once for all of them.
                        val byPathsPicture by lazy {
                            pictureOf(
                                g,
                                if (joined != null) {
                                    frame
                                } else {
                                    gen.frame(
                                        g,
                                        cache,
                                        t,
                                        kt,
                                        pressed = pressedShape,
                                        steadyWebs = steadyWebs,
                                        pressHeat = k,
                                    )
                                },
                                t,
                                k,
                                joined,
                            )
                        }
                        val byPaths: DrawScope.() -> Unit = {
                            val (pp, pl, pd) = byPathsPicture
                            scale(d, Offset.Zero) {
                                translate(-ox, -oy) {
                                    drawBody(
                                        g,
                                        pp,
                                        pl,
                                        colors,
                                        speckleOf(g),
                                        Offset.Zero,
                                        dead,
                                        pd,
                                        null,
                                        skipParts,
                                        null,
                                    )
                                }
                            }
                        }
                        return@drawWithCache moshBehind(moshScene, moshBody, snapshot = byPaths) {
                            scale(d, Offset.Zero) {
                                translate(-ox, -oy) {
                                    // B-234: a joined body goes on past the box it fills alone.
                                    val more = joined?.texels?.spill ?: 0f
                                    drawRect(
                                        shaded,
                                        Offset(ox - 16 - more, oy - 19 - more),
                                        androidx.compose.ui.geometry.Size(
                                            slot.w.toFloat() + 34 + 2 * more,
                                            (slot.h + maxOf(slot.over, g.slot.over)).toFloat() + 55 + 2 * more,
                                        ),
                                    )
                                    // B-234: a focus's brackets stand outside the outline, over all of it.
                                    if (focused) drawBrackets(g, colors.focus)
                                }
                            }
                        }
                    }
                    // B-163: a frame built ahead with its paths is drawn as it is; so is a joined one, whose paths are the join's.
                    frame =
                        frame.takeIf { joined != null || ((early?.frame === it || now0.kept) && !it.contour.isEmpty) }
                            ?: inFrame.of(g, t, kt, k, pressedShape, true) {
                                gen.frame(
                                    g,
                                    cache,
                                    t,
                                    kt,
                                    pressed = pressedShape,
                                    steadyWebs = steadyWebs,
                                    pressHeat = k,
                                )
                            }
                }
                val imageInputs = imageInputsOf(g, dead)
                val image =
                    early?.image?.takeIf {
                        imageInputs != null && early.inputs == imageInputs && early.density == d &&
                            early.joined === joined && pour == null &&
                            slideP >= 1 && !losing && it.covers(shown)
                    }
                view.drawn = image
                frameProbe?.invoke(early != null, image != null, frame.steadyWebs)
                if (image != null) {
                    return@drawWithCache moshBehind(moshScene, moshBody) {
                        drawImage(
                            image.image,
                            dstOffset = image.offset,
                            dstSize =
                                androidx.compose.ui.unit
                                    .IntSize(image.image.width, image.image.height),
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
                        )
                    }
                }
                val (paths, frameLook, decor) = pictureOf(g, frame, t, k, joined)
                // B-117: drawn in the frame too, where a body is drawn when its tick's image is not ready (a thread too
                // busy to build ahead), on the surface's own grid. Not mid-slide.
                val stillLayer = if (slideP >= 1) stillOf(g, dead, inFrame = true) else null
                moshBehind(moshScene, moshBody) {
                    val hotLook = frameLook.hotNow()
                    scale(d, Offset.Zero) {
                        translate(-slot.ox.toFloat(), -slot.oy.toFloat()) {
                            slid(
                                g,
                                slideP,
                                slideDx,
                                slideDy,
                                slideSx,
                                slideSy,
                            ) {
                                drawBody(
                                    g,
                                    paths,
                                    hotLook,
                                    colors,
                                    speckleOf(g),
                                    Offset.Zero,
                                    dead,
                                    decor,
                                    pour,
                                    skipParts,
                                    stillLayer,
                                    pastContour,
                                )
                                // B-181: the tear band over a body losing its signal: the body again, shifted, veiled.
                                if (tearTop != null) {
                                    drawTearBand(slot, tearTop, tearHeight, disabledShiftOf(g.seed), colors) {
                                        drawBody(
                                            g,
                                            paths,
                                            hotLook,
                                            colors,
                                            speckleOf(g),
                                            Offset.Zero,
                                            dead,
                                            decor,
                                            pour,
                                            skipParts,
                                            stillLayer,
                                            pastContour,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }.then(
                // B-236: the words of a body on its way come with it whole. They are drawn, into nothing, so that what is
                // among them is built by then.
                // B-225: those of a body that grows come out from under its edge.
                // B-263: those of a body carried with its neighbour go with it.
                Modifier.drawWithContent {
                    val to = if (turn.hidesWords(clock)) Rect.Zero else turn.shortOf(clock, size, density)
                    val by = (turn.carriedBy(clock) ?: Offset.Zero) * density
                    translate(by.x, by.y) {
                        if (to != null) {
                            clipRect(to.left, to.top, to.right, to.bottom) { this@drawWithContent.drawContent() }
                        } else {
                            this@drawWithContent.drawContent()
                        }
                    }
                },
            ),
        propagateMinConstraints = true,
    ) {
        if (member != null) with(member) { Around() }
        CompositionLocalProvider(
            LocalCleanZone provides registry,
            LocalMutantBodyGround provides ground,
            LocalMutantMorphGroup provides null,
            LocalMutantMorphKey provides null,
        ) { content() }
    }
}

/**
 * How far past its box a body can ink, dp — its drips, shadow, slip and outline (B-82's raster margin and more) — so
 * a body counts as on the screen while any of that may show (B-87).
 */
private const val OFF_SCREEN_REACH = 64

/** The print theme's default slip, dp (tokens `genome.slip`: «тема «Копия» 1.5»). */
private const val PRINT_SLIP: Double = 1.5

/** B-274: the body and its words, not drawn while another shows in their stead, and drawn elsewhere while they are lifted. */
private fun Modifier.lent(turn: MorphTurn): Modifier =
    drawWithContent {
        if (turn.lent) return@drawWithContent
        val to = turn.lifted
        if (to == null) drawContent() else to.record { this@drawWithContent.drawContent() }
    }

/** What one frame of a body is drawn with. */
internal data class BodyPicture(
    val paths: BodyPaths,
    val look: BodyLook,
    val decor: BodyDecor,
)

/** A frame of a screen of 60 Hz, ms. */
private const val FRAME_MS = 1000.0 / 60

/** How much wider or narrower the words of a body may be set at another density, dp, for its clean zone to be the one it had (B-293). */
private const val WORDS_ROUNDED = 1.0

/** A focused body's wear (`data-calm=".3"`: «повреждения 30 %»). */
private const val FOCUS_CALM: Double = .3

/**
 * Whether two signatures of a body differ by its size and wear alone (B-225, B-243): its sides, the corners they leave room
 * for, and where the words stand.
 */
private fun sameBody(
    a: List<Any?>?,
    b: List<Any?>,
): Boolean =
    a != null && a.size == b.size &&
        a.indices.all {
            when (it) {
                SIGNATURE_W, SIGNATURE_H, SIGNATURE_CALM, SIGNATURE_ZONE -> true
                SIGNATURE_PROFILE -> (a[it] as List<*>).drop(1) == (b[it] as List<*>).drop(1)
                else -> a[it] == b[it]
            }
        }

/** Whether two signatures of a body differ by its clean zone at most (B-284). */
internal fun sameButZone(
    a: List<Any?>,
    b: List<Any?>,
): Boolean = a.size == b.size && a.indices.all { it == SIGNATURE_ZONE || a[it] == b[it] }

private const val SIGNATURE_W = 2
private const val SIGNATURE_H = 3
private const val SIGNATURE_CALM = 4
private const val SIGNATURE_PROFILE = 6
private const val SIGNATURE_ZONE = 7
