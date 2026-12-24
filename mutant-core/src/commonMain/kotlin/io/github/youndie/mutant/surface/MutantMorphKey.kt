package io.github.youndie.mutant.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.IntSize
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.gen.BodyFrame
import io.github.youndie.mutant.gen.DeadPixel
import io.github.youndie.mutant.gen.DeadPixels
import io.github.youndie.mutant.gen.FieldMorph
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.MorphFrame
import io.github.youndie.mutant.gen.MorphShape
import io.github.youndie.mutant.gen.MosaicTile
import io.github.youndie.mutant.gen.Slot
import io.github.youndie.mutant.gen.Stretched
import io.github.youndie.mutant.tokens.MutantMotion

/**
 * Makes the slime body in [content] the same thing as the body that had this [key] before it (B-236): inside a
 * [MutantMorphGroup], when a body with a key leaves the composition and another with the same key comes in its place, in one
 * change of state, the shape of the first runs into the second's over 330 ms. So does a body whose own size changes.
 *
 * ```
 * MutantMorphGroup {
 *     if (open) {
 *         MutantMorphKey("note") { MutantCard(Modifier.align(Alignment.Center)) { … } }
 *     } else {
 *         MutantMorphKey("note") { MutantFab(MutantIcons.Edit, "Note", onClick = { open = true }) }
 *     }
 * }
 * ```
 *
 * Only the picture runs. The new body is laid out in its place at once, with its touch targets and what a reader hears.
 * Words and icons are never stretched: the old ones leave at once and the new ones come with the body whole. A fill that
 * differs pours down. Turned back half-way, the shape goes back from where it stands. Under reduce motion the new body stands
 * at once, and so it does if either is disabled, a clean frame of success, or tuning in.
 *
 * The key is that of the first body in [content], not of those inside it. Two bodies with one key at once are each by
 * themselves. While it runs the body joins none of its neighbours. A size that changes on every frame starts the run anew on
 * every frame, and the body comes after it: give it in one step.
 */
@Composable
public fun MutantMorphKey(
    key: Any,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMutantMorphKey provides key) { content() }
}

/** The key of the next body down the composition; a body gives none on to its content. */
internal val LocalMutantMorphKey = staticCompositionLocalOf<Any?> { null }

/** The layers of a body that do not move with its outline: they go with their side, whole. */
internal class MorphStill(
    private val shape: MorphShape,
    private val g: Instance,
    private val dead: DeadPixels?,
) {
    /** These in the slot of [f], as a body [drawBody] draws, and its dead pixels. */
    fun of(f: MorphFrame): Pair<Instance, DeadPixels?> {
        val el = g.slot
        val slot =
            Slot(
                f.x,
                f.y,
                f.w,
                f.h,
                f.r,
                f.over,
                el.dripShare,
                el.wobble,
                el.round,
                el.calm,
                el.dead,
                el.marks,
                el.edge,
                el.textZone,
                el.cleanZone,
            )
        val x = f.x - el.ox
        val y = f.y - el.oy
        val side = g.mosaicSide
        val (dx, dy) = if (side == null) 0.0 to 0.0 else Stretched(shape, f.w, f.h).shift(side, g.mosaic, f.w, f.h)

        fun List<MosaicTile>.put() =
            map { MosaicTile(it.x + x + dx, it.y + y + dy, it.size, it.black, it.opacity, it.row) }
        val body = Instance(slot, g.k, g.bottomRadius, g.wave, g.shape, g.drips, g.seed)
        body.mosaicSide = side
        body.mosaic =
            g.mosaic.map {
                io.github.youndie.mutant.gen
                    .Block(it.x + dx, it.y + dy, it.size)
            }
        body.mosaicTiles = g.mosaicTiles.put()
        body.spillTiles = g.spillTiles.put()
        // The dirty corner is at the right, at the top or the bottom.
        val foot = (g.deadZone?.get(1) ?: 0.0) > 0
        body.deadZone = g.deadZone?.let { doubleArrayOf(f.w, if (foot) f.h else 0.0, it[2]) }
        val cx = x + f.w - el.w
        val cy = y + if (foot) f.h - el.h else 0.0
        return body to
            dead?.let { d ->
                DeadPixels(
                    d.pixels.map { DeadPixel(it.x + cx, it.y + cy, it.size, it.color) },
                    d.lineX1 + cx,
                    d.lineX2 + cx,
                    d.lineY + cy,
                )
            }
    }
}

/** What a body showed at one moment, for another to go on from. */
internal class MorphFrom(
    val shape: MorphShape,
    val still: MorphStill,
    val look: BodyLook,
    /** Its fill at rest, and the picture of the fill it showed. */
    val fill: Color,
    val under: MutantPourUnder,
    val pouring: Boolean,
    val boil: HeatMachine,
    /** Where the slot it showed stood in the group, px. */
    val place: Offset,
    /** When it left, and, where it was running itself, when it last drew. */
    val left: Double,
    val ran: Double?,
)

/** One moment of a run: the lines, the still layers in their places, the look, and how far it is. */
internal class MorphMoment(
    val frame: MorphFrame,
    val body: Instance,
    val dead: DeadPixels?,
    val look: BodyLook,
    /** What is over the look's fill where nothing pours yet: a pour the body it comes from was in, as it stood. */
    val under: BodyPour? = null,
)

/** A keyed body's runs (B-236): what it last showed, and what it is on its way from. All of it is the frame's thread's. */
internal class MorphTurn(
    val key: Any,
    private val member: MorphMember,
) {
    private val field = FieldMorph()

    /** What the last draw showed, with the slot's corner in its surface, dp; null for a body with no slime. */
    private var shown: ((now: Double) -> MorphFrom)? = null
    private var place: Offset? = null
    private var size: IntSize? = null

    private var from: MorphFrom? = null
    private var own = false
    private var since = Double.NaN
    private var waited = false

    /** The body stands: reduce motion, a clock that does, no slime. What it is on its way from is forgotten. */
    private var stands = false

    fun hold(
        stands: Boolean,
        slime: Boolean,
    ) {
        this.stands = stands || !slime
        if (this.stands) from = null
        if (!slime) shown = null
    }

    private fun progress(clock: MutantClock): Double =
        if (since.isNaN()) 0.0 else stepped(clock.nowMs - since, MutantMotion.SLIDE_MS, member.group.steps)

    /** Whether the body is on its way; its reader then hears of the next frame. */
    fun runs(clock: MutantClock): Boolean {
        if (from == null || stands || progress(clock) >= 1) return false
        clock.frame
        return true
    }

    /** Whether it is still to be told what it comes to: the browser builds that between frames. */
    val waits: Boolean get() = from != null && since.isNaN()

    /** After a layout, before the group hears of it: a body that comes takes what left, one of another size what it showed. */
    fun placed(now: Double) {
        val at = member.coords ?: return
        val here = member.group.placeOf(at) ?: return
        val had = size
        size = at.size
        if (had == null) {
            from = member.group.take(key, now)
            own = false
        } else if (had != at.size) {
            val was = shown
            if (was != null && place != null) {
                from = was(now)
                own = true
            }
        }
        if (had != at.size) {
            since = Double.NaN
            waited = false
            if (stands) from = null
        }
        place = here
    }

    /** Leaves what it last showed to the body that takes its key in this frame. */
    fun leave(now: Double) {
        val was = shown ?: return
        if (place != null && !stands) member.group.leave(key, was(now))
    }

    /** Starts the run where what it comes to is there, and gives the new body the old one's fill and heat. */
    fun start(
        clock: MutantClock,
        fill: Color,
        moves: BodyMoves,
        boil: HeatMachine?,
    ) {
        val f = from ?: return
        if (!since.isNaN()) return
        val now = clock.nowMs
        // One turned on its way goes on without a frame's rest.
        since = if (waited || f.ran == null) now else maxOf(f.ran, now - MOST_BACK_MS)
        if (own) return
        if (f.pouring || f.fill != fill) moves.over(f.under, since)
        boil?.takeOver(f.boil, now)
    }

    /**
     * The body now: on its way to [g] as [frame] draws it, or, with none, as what it comes from left it. [slot] is the one it
     * is laid out in, [to] its look, and [d] the density.
     */
    fun moment(
        clock: MutantClock,
        g: Instance?,
        frame: BodyFrame?,
        dead: DeadPixels?,
        slot: Slot,
        to: BodyLook,
        d: Float,
    ): MorphMoment {
        val f = checkNotNull(from)
        if (g == null) waited = true
        val p = if (g == null) 0.0 else progress(clock)
        val e = 1 - (1 - p) * (1 - p)
        val here = member.coords?.takeIf { it.isAttached }?.let { member.group.placeOf(it) } ?: f.place
        val x = slot.ox + (f.place.x - here.x) / d * (1 - e)
        val y = slot.oy + (f.place.y - here.y) / d * (1 - e)
        val w = f.shape.w + (slot.w - f.shape.w) * e
        val h = f.shape.h + (slot.h - f.shape.h) * e
        val shape = if (g == null || frame == null) null else MorphShape.of(g, frame)
        val drawn = field.draw(f.shape, shape, x, y, w, h, p, e)
        // The still layers change over at the middle, on the tick the rest of the picture steps on.
        val past = shape != null && clock.restTimeMs() >= since + MutantMotion.SLIDE_MS / 2
        val still = if (past && g != null) MorphStill(shape, g, dead) else f.still
        val (body, spots) = still.of(drawn)
        val look = if (g != null) lookBetween(f.look, to, e) else f.look
        if (g != null) return MorphMoment(drawn, body, spots, look)
        val bands = f.under.bands.map { it.path(body) to it.color }
        val whole = Path().apply { addRect(Rect(Offset(-FAR, -FAR), Offset(FAR, FAR))) }
        return MorphMoment(
            drawn,
            body,
            spots,
            look.filled(f.under.base),
            if (bands.isEmpty()) null else BodyPour(whole, f.under.base, bands),
        )
    }

    /**
     * Notes what this draw shows: [g] at rest as [frame] has it or, with a [moment], on its way. [fill] is its fill at rest,
     * [under] what of it shows now.
     */
    fun showed(
        clock: MutantClock,
        g: Instance,
        frame: BodyFrame,
        dead: DeadPixels?,
        moment: MorphMoment?,
        look: BodyLook,
        fill: Color,
        boil: HeatMachine,
        d: Float,
        under: (now: Double) -> Pair<MutantPourUnder, Boolean>,
    ) {
        val at = clock.nowMs
        shown = { now ->
            val shape = if (moment != null) checkNotNull(field.shape()) else MorphShape.of(g, frame)
            val still =
                if (moment != null) MorphStill(shape, moment.body, moment.dead) else MorphStill(shape, g, dead)
            val (picture, pouring) = under(now)
            val corner =
                if (moment == null) {
                    Offset.Zero
                } else {
                    Offset(((shape.ox - g.slot.ox) * d).toFloat(), ((shape.oy - g.slot.oy) * d).toFloat())
                }
            MorphFrom(
                shape,
                still,
                look,
                fill,
                picture,
                pouring,
                boil,
                checkNotNull(place) + corner,
                now,
                at.takeIf { moment != null },
            )
        }
    }

    private companion object {
        /** The most a turned run may start in the past, ms: a clock's longest step. */
        const val MOST_BACK_MS = 50.0

        /** Past any body, dp. */
        const val FAR = 1e4f
    }
}

/** The look [e] of the way from [a] to [b]: widths and lines go over, the fill is [b]'s, which pours. */
private fun lookBetween(
    a: BodyLook,
    b: BodyLook,
    e: Double,
): BodyLook {
    fun mid(
        x: Float,
        y: Float,
    ) = (x + (y - x) * e).toFloat()
    val s = a.shadow
    val t = b.shadow
    return BodyLook(
        b.fill,
        b.highlight,
        androidx.compose.ui.graphics
            .lerp(a.ink, b.ink, e.toFloat()),
        mid(a.outline, b.outline),
        mid(a.slip, b.slip),
        when {
            s != null && t != null -> {
                androidx.compose.ui.graphics
                    .lerp(s, t, e.toFloat())
            }

            t != null -> {
                t.copy(alpha = t.alpha * e.toFloat())
            }

            else -> {
                s?.let { it.copy(alpha = it.alpha * (1 - e).toFloat()) }
            }
        },
        mid(a.baseOutline, b.baseOutline),
    )
}
