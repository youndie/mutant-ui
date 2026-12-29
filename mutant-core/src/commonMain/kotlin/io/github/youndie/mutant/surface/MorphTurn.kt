package io.github.youndie.mutant.surface

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.gen.BodyFrame
import io.github.youndie.mutant.gen.DeadPixel
import io.github.youndie.mutant.gen.DeadPixels
import io.github.youndie.mutant.gen.Drip
import io.github.youndie.mutant.gen.FieldMorph
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.MorphFrame
import io.github.youndie.mutant.gen.MorphShape
import io.github.youndie.mutant.gen.MorphWear
import io.github.youndie.mutant.gen.MosaicTile
import io.github.youndie.mutant.gen.Primitive
import io.github.youndie.mutant.gen.Slot
import io.github.youndie.mutant.gen.Stretched
import io.github.youndie.mutant.gen.dripsBetween
import io.github.youndie.mutant.tokens.MutantMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/** The layers of a body that do not move with its outline: they go with their side, whole. */
internal class MorphStill(
    private val shape: MorphShape,
    private val g: Instance,
    private val dead: DeadPixels?,
) {
    /** These in the slot of [f], as a body [drawBody] draws, and its dead pixels. [words] has the words' zone of now. */
    fun of(
        f: MorphFrame,
        words: Slot? = null,
    ): Pair<Instance, DeadPixels?> {
        val el = g.slot
        val now = words ?: el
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
                now.textZone,
                now.cleanZone,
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
    /** Its speckle, and, where it hung whole in its own slot, whose drips it had and how long they were (B-243). */
    val speckle: Speckle,
    val drips: MorphDrips?,
) {
    /** This in another group, whose clock this one's is [ahead] of, ms, and where it stands at [place] (B-274). */
    fun handed(
        place: Offset,
        ahead: Double,
    ): MorphFrom =
        MorphFrom(
            shape,
            still,
            look,
            fill,
            under,
            pouring,
            boil,
            place,
            left - ahead,
            ran?.minus(ahead),
            speckle,
            drips,
        ).also { it.ahead = this.ahead + ahead }

    /** How far the clock of [boil] is ahead of the one this is told by, ms. */
    var ahead = 0.0
        private set

    /** The body of the group that showed it, and what held it to its neighbours: a neck is of the key (B-256). */
    var of: MorphMember? = null
    var necks: Map<MorphMember, Neck> = emptyMap()
}

/** The drips a body showed: [g]'s, as long as [lengths] has them. */
internal class MorphDrips(
    val g: Instance,
    val lengths: List<Drip>,
) {
    /** These on their way to [to]'s, [e] of it; null where [to] is not the same body of another wear. */
    fun towards(
        to: Instance,
        e: Double,
    ): MorphDrips? {
        val a = g.slot
        val b = to.slot
        if (g.seed != to.seed || a.w != b.w || a.h != b.h || a.r != b.r) return null
        return dripsBetween(lengths, to.drips, e)?.let { MorphDrips(to, it) }
    }
}

/** The lines of one moment of a run, and what stands still on them: what a neighbour joins (B-256). */
internal class MorphLines(
    val frame: MorphFrame,
    val body: Instance,
    val dead: DeadPixels?,
    val speckle: Speckle?,
    val drips: MorphDrips?,
    /** What it comes from, while its shape runs, and how far it has come. */
    val from: MorphFrom?,
    val e: Double,
)

/** One moment of a run: the lines, the still layers in their places, the look, and how far it is. */
internal class MorphMoment(
    val frame: MorphFrame,
    val body: Instance,
    val dead: DeadPixels?,
    val look: BodyLook,
    /** What is over the look's fill where nothing pours yet: a pour the body it comes from was in, as it stood. */
    val under: BodyPour? = null,
    /** The speckle where it is not the body's own yet, and the drips where they are between two wears (B-243). */
    val speckle: Speckle? = null,
    val drips: MorphDrips? = null,
)

/**
 * One axis of how the picture's box differs from the slot's: where its near side is from the slot's and how much longer it
 * is, dp. A length that changes by itself leaves such a leap, which runs out over 330 ms. One that goes on the same way from
 * frame to frame is a length on the move and adds nothing: the picture goes with it.
 *
 * Beside that it may be carried (B-263): the whole of it, words and all, stands off its slot by what a body it is joined to left it
 * when that one changed, and that runs out by the same curve.
 */
internal class LeapAxis {
    private var near = 0.0
    private var more = 0.0
    private var at = Double.NEGATIVE_INFINITY
    private var changedAt = Double.NEGATIVE_INFINITY
    private var sign = 0

    private var carried = 0.0
    private var carriedAt = Double.NEGATIVE_INFINITY

    // What the frame of [seen] did so far: [over] is how far the slot went that no leap makes up for, [leapt] whether one began, and
    // the rest the carry as it was before it.
    private var seen = Double.NaN
    private var over = 0.0
    private var leapt = false
    private var was = 0.0
    private var wasNow = 0.0
    private var wasAt = Double.NEGATIVE_INFINITY

    /** The share left at [now] of what began at [at]. */
    private fun left(
        now: Double,
        steps: Boolean,
        at: Double = this.at,
    ): Double {
        val p = if (at.isNaN()) 0.0 else stepped(now - at, MutantMotion.SLIDE_MS, steps)
        return (1 - p) * (1 - p)
    }

    fun runs(
        now: Double,
        steps: Boolean,
    ) = ((near != 0.0 || more != 0.0) && left(now, steps) > 0) || carriedNow(now, steps) != 0.0

    fun carriedNow(
        now: Double,
        steps: Boolean,
    ) = if (carried == 0.0) 0.0 else carried * left(now, steps, carriedAt)

    private fun see(
        now: Double,
        steps: Boolean,
    ) {
        if (seen == now) return
        seen = now
        over = 0.0
        leapt = false
        was = carried
        wasAt = carriedAt
        wasNow = carriedNow(now, steps)
    }

    /** How far the slot went in the frame of [now] that no leap makes up for. */
    fun overAt(now: Double): Double = if (seen == now) over else 0.0

    fun leaptAt(now: Double): Boolean = seen == now && leapt

    /**
     * It stands together with bodies that all went [with] in the frame of [now], which is let be; how much further its slot went it is
     * carried back, from now on, or, with [waits], from when it is told to [begin]. Asked again in a frame, the last counts.
     */
    fun carry(
        with: Double,
        now: Double,
        steps: Boolean,
        waits: Boolean,
    ) {
        see(now, steps)
        val by = over - with
        if (abs(by) < SAME) {
            carried = was
            carriedAt = wasAt
        } else {
            carried = wasNow - by
            carriedAt = if (waits) Double.NaN else now
        }
    }

    /** It stands [by] off its slot for another reason that ends in the frame of [now]: from now on that is carried. */
    fun give(
        by: Double,
        now: Double,
        steps: Boolean,
    ) {
        see(now, steps)
        carried = carriedNow(now, steps) + by
        carriedAt = now
        was = carried
        wasAt = now
        wasNow = carried
    }

    /** A carry that waits begins. */
    fun begin(now: Double) {
        if (carriedAt.isNaN()) carriedAt = now
    }

    fun nearNow(
        now: Double,
        steps: Boolean,
    ) = near * left(now, steps)

    fun moreNow(
        now: Double,
        steps: Boolean,
    ) = more * left(now, steps)

    /** The whole of it, standing until [start]; what is about it went [moved] in the frame of [now]. */
    fun stand(
        near: Double,
        more: Double,
        moved: Double,
        now: Double,
        steps: Boolean,
    ) {
        see(now, steps)
        over = moved
        leapt = true
        this.near = near
        this.more = more
        at = Double.NaN
    }

    fun start(now: Double) {
        at = now
        begin(now)
    }

    fun drop() {
        near = 0.0
        more = 0.0
        carried = 0.0
        was = 0.0
        wasNow = 0.0
    }

    /** The slot is [by] dp longer than it was, and its near side [moved] dp on from where that was. */
    fun change(
        by: Double,
        moved: Double,
        now: Double,
        steps: Boolean,
    ) {
        see(now, steps)
        val on = by == 0.0 || (now - changedAt <= NEXT_MS && sign == by.sign.toInt())
        if (by != 0.0) {
            changedAt = now
            sign = by.sign.toInt()
        }
        if (on) {
            over += moved - moved.coerceIn(min(0.0, -by), max(0.0, -by))
            return
        }
        val m = moreNow(now, steps) - by
        val had = nearNow(now, steps)
        // One of the two boxes lies in the other: what else moved the body moves its picture with it.
        near = (had - moved).coerceIn(min(0.0, -m), max(0.0, -m))
        over += moved - (had - near)
        more = m
        at = now
        leapt = true
    }

    private companion object {
        /** Two ways that are the same, dp. */
        const val SAME = .01

        /** The longest from one frame to the next, ms: a clock's longest step. */
        const val NEXT_MS = MutantClock.MAX_STEP_MS
    }
}

/**
 * A body on its way (B-236, B-225): from the one that had its key before, or from its own size of a moment ago.
 *
 * Two things run, each over 330 ms: the picture's box to the slot's ([LeapAxis]), and the shape from one instance to another.
 * The shape goes at once where the body came for another, and where its own size changed once that has stood for a tick. Until
 * then the instance the body has is stretched.
 *
 * All of it is the frame's thread's.
 */
internal class MorphTurn(
    val key: Any?,
    private val member: MorphMember?,
) {
    private val field = FieldMorph()

    /** What the last draw showed, with the slot's corner in its surface, dp; null for a body with no slime. */
    private var shown: ((now: Double) -> MorphFrom)? = null

    /** The instance it is drawn from. */
    private var on: Instance? = null
    private var coords: LayoutCoordinates? = null
    private var place: Offset? = null
    private var root = Offset.Zero
    private var size: IntSize? = null

    // B-293: the pixels a dp these three were measured at.
    private var measuredAt = Float.NaN

    private var from: MorphFrom? = null

    /** Whether what it comes from was another body, whose words are gone. */
    private var foreign = false
    private var since = Double.NaN
    private var waited = false

    private val across = LeapAxis()
    private val down = LeapAxis()
    private var changedAt = Double.NEGATIVE_INFINITY

    private var wear = Double.NaN

    /** The slot has a size, or the body a wear (B-243), its instance was not made for, and the instance is stretched to it. */
    var stretches = false
        private set

    // B-237: the body out of a neighbour or into it, as it is at one moment: who draws it first has it made.
    private var way: Triple<MorphFrame, Instance, DeadPixels?>? = null
    private var wayOf: List<Any?> = emptyList()

    // B-256: the same of a body on its way from another or from its own size.
    private var lines: MorphLines? = null
    private var linesOf: List<Any?> = emptyList()

    /** The body stands: reduce motion, a clock that does, no slime. What it is on its way from is forgotten. */
    private var stands = false
    private var steps = false

    // B-257: under the pause a size on the move stretches the instance too, and how long it has stood is counted in frames.
    private var unmoved = 0
    private var count: Job? = null
    private val settled = mutableIntStateOf(0)

    /** Where the frames are asked for that a size under the pause has to stand; null where each size is drawn as its own. */
    var scope: CoroutineScope? = null

    /** Whether a new instance may be built in the frame that draws it. */
    var buildsInFrame = true

    /** The body does not go out of a neighbour or into it: as [stands], but one in a host that still tunes may be about to. */
    private var stays = false

    /** B-274: the body is a clean frame that its [MorphGroup.lends] runs all the same: by its plain shape. */
    var clean = false

    /** B-274: another body in another group shows in this one's stead. Nothing of this one is drawn, and it joins nothing. */
    var lent by mutableStateOf(false)

    /** B-274: what draws this body, over what covers its own place; null where it is drawn there. */
    var lifted by mutableStateOf<GraphicsLayer?>(null)

    /** The body's surface. */
    val at: LayoutCoordinates? get() = coords?.takeIf { it.isAttached }

    /** What it shows at [now], for a body of another group to go on from (B-274); null where there is nothing to. */
    fun shows(now: Double): MorphFrom? = shown?.takeIf { place != null }?.invoke(now)

    /** Whether it has slime, or a plain shape to run by; a body losing its signal still draws what it had, and has none. */
    var slimy = false
        private set

    /** It has stood in its place all along, unseen, and goes on from [f] there (B-274). */
    fun comeFrom(
        f: MorphFrom,
        now: Double,
    ) {
        val m = member ?: return
        val here = place ?: return
        val size = size ?: return
        drop()
        // Its clock runs again from this frame on, and it is told so only by its next composition.
        stands = false
        stays = false
        from = f
        foreign = true
        since = Double.NaN
        waited = false
        stand(f, here, size, Offset.Zero, now, m.density)
        m.group.turns(m)
    }

    /** The picture stands where [f] left it, by a slot at [here] of [size]. */
    private fun stand(
        f: MorphFrom,
        here: Offset,
        size: IntSize,
        by: Offset,
        now: Double,
        density: Float,
    ) {
        fun of(
            axis: LeapAxis,
            was: Float,
            now0: Float,
            long: Double,
            by: Float,
        ) = axis.stand(((was - now0) / density).toDouble(), long, (by / density).toDouble(), now, steps)
        of(across, f.place.x, here.x, f.shape.w - size.width / density, by.x)
        of(down, f.place.y, here.y, f.shape.h - size.height / density, by.y)
    }

    /** Whether a change of the body's own size is run. */
    var follows: () -> Boolean = { true }

    fun hold(
        stands: Boolean,
        slime: Boolean,
        hidden: Boolean,
        steps: Boolean,
        wear: Double,
    ) {
        val stood = this.stands
        slimy = slime
        stays = stands || !slime
        this.stands = stays || hidden
        this.steps = steps
        // B-243: another wear is gone over to as another size is, without a tick's rest; stepped, it is one frame.
        val worn = !this.wear.isNaN() && this.wear != wear
        if (this.stands) {
            // B-257: a size on the move under the pause is not at rest for being composed again.
            val kept = stretches && stood && slime && !hidden && !worn
            drop()
            stretches = kept
        }
        if (!slime || hidden) shown = null
        this.wear = wear
        if (worn && !this.stands && !steps && shown != null && follows()) {
            stretches = true
            member?.let { it.group.turns(it) }
        }
    }

    // B-263: those carried with this body while it waits to begin.
    private val followers = LinkedHashSet<MorphTurn>()
    private var leader: MorphTurn? = null
    private val carries = mutableIntStateOf(0)

    /** Those that wait for this body begin without it. */
    fun release(now: Double) {
        for (f in followers) f.begin(now)
        followers.clear()
    }

    private fun begin(now: Double) {
        across.begin(now)
        down.begin(now)
    }

    /** Whether it can go with a body it is joined to: it was there before, and its size and place are run at all. */
    fun goes(): Boolean = shown != null && !stands && follows()

    /** Whether the body began to go to another place or size in the frame of [now]. */
    fun leaptAt(now: Double): Boolean = across.leaptAt(now) || down.leaptAt(now)

    /** How far its slot went in that frame that its own way does not make up for, dp. */
    fun overAt(now: Double): Offset = Offset(across.overAt(now).toFloat(), down.overAt(now).toFloat())

    /** It stands with bodies that went [with] in the frame of [now], and is carried back what it went further ([LeapAxis.carry]). */
    fun carry(
        with: Offset,
        now: Double,
        waitsFor: MorphTurn?,
    ) {
        across.carry(with.x.toDouble(), now, steps, waitsFor != null)
        down.carry(with.y.toDouble(), now, steps, waitsFor != null)
        leader = waitsFor?.takeIf { it !== this }
        leader?.followers?.add(this)
        carries.intValue++
    }

    // B-268: the bodies on their way out of a neighbour or into it whose room moved this one, and by how much, dp.
    private val pushes = LinkedHashMap<MutantBud, Offset>()

    /** The room of [bud] moved the slot [by]; the picture goes as [bud] does. */
    fun push(
        bud: MutantBud,
        by: Offset,
    ) {
        // One that is only about to come out of its neighbour is moved too (B-269).
        if (stays || by == Offset.Zero) return unpush(bud)
        pushes[bud] = by
        carries.intValue++
    }

    fun unpush(bud: MutantBud) {
        pushes.remove(bud)
    }

    /** [bud] has gone and its room goes with it in this frame: where the picture stands it is carried from. */
    fun outlive(
        bud: MutantBud,
        now: Double,
    ) {
        val by = pushes.remove(bud) ?: return
        val left = bud.leftAt(now)
        across.give(-by.x * left, now, steps)
        down.give(-by.y * left, now, steps)
        carries.intValue++
    }

    /**
     * How far off its slot all of the body is now, dp: carried with a neighbour that turned, or pushed by one that buds. With
     * [whole] it is where it stands as that one is all in its neighbour.
     */
    fun offAt(
        now: Double,
        whole: MutantBud? = null,
    ): Offset {
        var x = across.carriedNow(now, steps)
        var y = down.carriedNow(now, steps)
        for ((bud, by) in pushes) {
            val left = if (bud === whole) 1.0 else bud.leftAt(now)
            x -= by.x * left
            y -= by.y * left
        }
        return Offset(x.toFloat(), y.toFloat())
    }

    /** How far off its slot all of the body is, its words too, dp; null where it is not (B-263). */
    fun carriedBy(clock: MutantClock): Offset? {
        carries.intValue
        if (stands) return null
        if (!runs(clock)) return null
        return offAt(clock.nowMs).takeIf { it != Offset.Zero }
    }

    /** It is where it is laid out, with an instance of its own. */
    fun drop() {
        member?.let { release(it.clock.nowMs) }
        from = null
        across.drop()
        down.drop()
        stretches = false
    }

    private fun progress(
        now: Double,
        from: Double,
    ): Double = if (from.isNaN()) 0.0 else stepped(now - from, MutantMotion.SLIDE_MS, steps)

    private fun shapeRuns(now: Double) = from != null && progress(now, since) < 1

    private fun leaps(now: Double) = across.runs(now, steps) || down.runs(now, steps)

    /** Whether it is on its way from another body or its own size; asked outside a draw, it asks for no frame. */
    fun turns(now: Double): Boolean = changes(now) || (!stands && pushes.keys.any { it.travels(now) })

    /** Whether it only waits for the instance of its new size or wear, and nothing of it moves yet (B-286). */
    fun onlyWaits(now: Double): Boolean =
        stretches && !stands && !shapeRuns(now) && !leaps(now) && !buds() && pushes.keys.none { it.travels(now) }

    /** As [turns], but for a body that only stands off its slot for one that buds (B-268). */
    fun changes(now: Double): Boolean = stretches || (!stands && (shapeRuns(now) || leaps(now)))

    /** The picture's box now, by the corner of a slot of [w] by [h] dp: left, top, width and height. */
    fun box(
        now: Double,
        w: Double,
        h: Double,
    ): DoubleArray =
        offAt(now).let { off ->
            doubleArrayOf(
                off.x + across.nearNow(now, steps),
                off.y + down.nearNow(now, steps),
                max(LEAST, w + across.moreNow(now, steps)),
                max(LEAST, h + down.moreNow(now, steps)),
            )
        }

    /** What was [was] in what it comes from and is [own] at home, now. */
    fun between(
        now: Double,
        own: Double,
        was: (MorphFrom) -> Double,
    ): Double {
        val f = from
        if (stands || f == null) return own
        val left = 1 - progress(now, since)
        return own + (was(f) - own) * left * left
    }

    /** Whether it still casts the shadow of what it comes from. */
    fun casts(now: Double): Boolean = !stands && shapeRuns(now) && from?.look?.shadow != null

    /** Whether a frame is to keep its layers; read outside a draw, it asks for nothing. */
    var layered = false
        private set

    /** Whether the body is on its way; its reader then hears of the next frame. */
    fun runs(clock: MutantClock): Boolean {
        val now = clock.nowMs
        // B-263: the one it goes with may be drawn after it in this frame, and begins in it all the same.
        leader
            ?.takeIf { it.waits }
            ?.member
            ?.begin
            ?.invoke()
        val runs = buds() || turns(now)
        // B-257: under the pause what is built meanwhile is what it comes to rest as, for good.
        layered = runs && !stands
        if (runs) clock.frame
        return runs
    }

    /** Whether it is on its way out of a neighbour or into it (B-237). */
    fun buds(): Boolean = !stays && member?.travels() == true

    /** Whether the body goes on from another that had its key. */
    val comes: Boolean get() = from != null

    /**
     * The body on its way out of a neighbour or into it, [g] as [frame] draws it, in the box of now: its lines, what stands
     * still on it, and its dead pixels. Its own drips, mosaic and flow lines come in the second half of the way.
     */
    fun budding(
        clock: MutantClock,
        g: Instance,
        frame: BodyFrame,
        dead: DeadPixels?,
        slot: Slot,
    ): Triple<MorphFrame, Instance, DeadPixels?> {
        val now = clock.nowMs
        val bud = checkNotNull(member?.bud)
        val off = offAt(now)
        val of = listOf(now, frame, slot.w, slot.h, bud.at(now), off)
        way?.takeIf { wayOf == of }?.let { return it }
        val (x, y, w, h) = bud.box(now, slot.ox + off.x, slot.oy + off.y, slot.w, slot.h).map { it }
        val out = max(0.0, 2 * bud.at(now) - 1)
        val shape = MorphShape.of(g, frame)
        field.joinRadius = checkNotNull(member).group.k
        val drawn = field.draw(shape, null, x, y, max(LEAST, w), max(LEAST, h), (1 - out) / 2, 0.0)

        // The words are not there yet, but their room is, and grows with the body: at home a neck finds it as it was.
        fun DoubleArray.put() =
            if (this[2] <= 0) {
                this
            } else {
                doubleArrayOf(
                    this[0] * w / slot.w,
                    this[1] * h / slot.h,
                    this[2] * w / slot.w,
                    this[3] * h / slot.h,
                )
            }
        val (body, spots) = MorphStill(shape, g, dead).of(drawn, slot.with(slot.textZone.put(), slot.cleanZone.put()))
        if (out <= 0) {
            body.mosaicTiles = emptyList()
            body.spillTiles = emptyList()
        }
        return Triple(drawn, body, spots.takeIf { out > 0 }).also {
            way = it
            wayOf = of
        }
    }

    /** Whether it is still to be told what it comes to: the browser builds that between frames. */
    val waits: Boolean get() = from != null && since.isNaN()

    /**
     * After a layout, before the group hears of it: a body that comes takes what left, one of another size what it showed. Whether
     * it has another size or another place in its group than it had.
     */
    fun placed(
        at: LayoutCoordinates,
        now: Double,
        density: Float,
    ): Boolean {
        coords = at
        val here = member?.group?.placeOf(at)
        if (density != measuredAt) {
            // B-293: a page that is scaled has every body measured again, and none of them has another size or place for it.
            if (!measuredAt.isNaN()) {
                size = size?.let { rescaled(it, measuredAt, at.size, density) }
                if (here != null) place = place?.let { rescaled(it, measuredAt, here, density) }
                root = rescaled(root, measuredAt, at.positionInRoot(), density)
            }
            measuredAt = density
        }
        val had = size
        size = at.size
        if (had == null && key != null && here != null) {
            from = (member.group.take(key, now) ?: member.group.lends?.invoke())?.takeIf { !stands }
            foreign = from != null
            from?.let { member.group.inherit(member, it) }
        }
        val stood = had == at.size && place == here
        place = here
        val f = from
        if (f != null && since.isNaN() && here != null) {
            stand(f, here, at.size, member.group.movedIn(now), now, density)
        }
        val moved = at.positionInRoot() - root
        if (had != null && !waits) {
            if (had != at.size) {
                resized(had, at, moved, now, density)
            } else if (member != null) {
                across.change(0.0, (moved.x / density).toDouble(), now, steps)
                down.change(0.0, (moved.y / density).toDouble(), now, steps)
            }
        }
        if (member != null && turns(now)) member.group.turns(member)
        root = at.positionInRoot()
        return !stood
    }

    private fun resized(
        had: IntSize,
        at: LayoutCoordinates,
        moved: Offset,
        now: Double,
        density: Float,
    ) {
        if (shown == null || !follows()) return drop()
        changedAt = now
        if (stands) return movedUnderPause()
        stretches = true

        fun of(
            axis: LeapAxis,
            was: Int,
            now0: Int,
            by: Float,
        ) = axis.change((now0 - was) / density.toDouble(), by / density.toDouble(), now, steps)
        of(across, had.width, at.size.width, moved.x)
        of(down, had.height, at.size.height, moved.y)
    }

    /**
     * B-257: a size changed under the pause. The first change is drawn as its own at once; one that comes before the last has
     * stood for [UNMOVED_FRAMES] is a size on the move, and stretches the instance until it has. The clock stands and tells no
     * time, so frames are counted, and asked for only until then.
     */
    private fun movedUnderPause() {
        val scope = scope ?: return drop()
        stretches = unmoved > 0
        unmoved = UNMOVED_FRAMES
        if (count?.isActive == true) return
        count =
            scope.launch {
                while (unmoved > 0) {
                    withFrameNanos { }
                    unmoved--
                }
                if (!stretches || !stands) return@launch
                if (buildsInFrame) stretches = false
                settled.intValue++
                // Nothing draws those beside it again by itself under the pause.
                member?.let { it.group.changed(it) }
            }
    }

    /** Whether the size has stood for a tick, or its frames under the pause, and the body is to have an instance of it. */
    fun stood(now: Double): Boolean {
        if (!stands) return now - changedAt >= MutantMotion.TICK_MS
        settled.intValue
        return unmoved <= 0
    }

    /**
     * It is drawn from [g] now. Where that is another than it showed, while its size is on the move, its own or one of a size it has
     * left again, it goes on to that. Told by its own draw or by a neighbour's before it, whichever the frame has first (B-263).
     */
    fun drawnFrom(
        g: Instance,
        now: Double,
    ) {
        if (on === g) return
        on = g
        if (!stretches || stands) return
        from = shown?.invoke(now)
        // Words that were not to be seen yet come at the end of this run instead.
        if (!shapeRuns(now)) foreign = false
        since = now
    }

    /** The instance is the size's own. */
    fun fits() {
        stretches = false
    }

    /** Whether the words of now are not to be seen: they come with a body that was another, whole. */
    fun hidesWords(clock: MutantClock): Boolean =
        (buds() || (foreign && !stands && shapeRuns(clock.nowMs))) && runs(clock)

    /** Where the picture ends short of its slot, px of [slot]: the words past it come with it. Null where it does not. */
    fun shortOf(
        clock: MutantClock,
        slot: Size,
        density: Float,
    ): Rect? {
        if (!runs(clock)) return null
        val now = clock.nowMs
        if (!leaps(now)) return null

        fun side(
            of: LeapAxis,
            length: Float,
        ): Pair<Float, Float> {
            val near = (of.nearNow(now, steps) * density).toFloat()
            val far = length + ((of.nearNow(now, steps) + of.moreNow(now, steps)) * density).toFloat()
            return (if (near > 0) near else -PAST) to (if (far < length) far else PAST)
        }
        val (left, right) = side(across, slot.width)
        val (top, bottom) = side(down, slot.height)
        return Rect(left, top, right, bottom)
    }

    /** Leaves what it last showed to the body that takes its key in this frame. */
    fun leave(now: Double) {
        val was = shown ?: return
        if (key == null || place == null || stands || member == null) return
        val from = was(now)
        from.of = member
        from.necks = LinkedHashMap(member.necks)
        member.group.leave(key, from)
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
        since = if (waited || f.ran == null) now else max(f.ran, now - MOST_BACK_MS)
        across.start(since)
        down.start(since)
        release(since)
        if (f.pouring || f.fill != fill) moves.over(f.under, since)
        boil?.takeOver(f.boil, now, f.ahead)
    }

    /**
     * The body now: [g] as [frame] draws it, stretched, or on its way to it, or, with none, as what it comes from left it.
     * [slot] is the one it is laid out in, and [to] its look. The frame has its layers. [dripsOf] has [g]'s drips of now were
     * they as long as it is told.
     */
    fun moment(
        clock: MutantClock,
        g: Instance?,
        frame: BodyFrame?,
        dead: DeadPixels?,
        slot: Slot,
        to: BodyLook,
        dripsOf: (List<Drip>) -> List<Primitive> = { emptyList() },
    ): MorphMoment {
        val now = clock.nowMs
        if (g != null && frame != null && buds()) {
            val (drawn, body, spots) = budding(clock, g, frame, dead, slot)
            return MorphMoment(drawn, body, spots, to)
        }
        val l = lines(clock, g, frame, dead, slot, dripsOf)
        val f = l.from ?: return MorphMoment(l.frame, l.body, l.dead, to, drips = l.drips)
        if (g != null) {
            val look = lookBetween(f.look, to, l.e)
            return MorphMoment(l.frame, l.body, l.dead, look, speckle = l.speckle, drips = l.drips)
        }
        val bands = f.under.bands.map { it.path(l.body) to it.color }
        val whole = Path().apply { addRect(Rect(Offset(-FAR, -FAR), Offset(FAR, FAR))) }
        return MorphMoment(
            l.frame,
            l.body,
            l.dead,
            f.look.filled(f.under.base),
            if (bands.isEmpty()) null else BodyPour(whole, f.under.base, bands),
            l.speckle,
        )
    }

    /** The lines of [moment]. The body and each neighbour that joins it draw the same ones: who asks first has them made. */
    fun lines(
        clock: MutantClock,
        g: Instance?,
        frame: BodyFrame?,
        dead: DeadPixels?,
        slot: Slot,
        dripsOf: (List<Drip>) -> List<Primitive>,
    ): MorphLines {
        val now = clock.nowMs
        val radius = member?.takeIf { it.near.isNotEmpty() }?.group?.k ?: 0.0
        val box = box(now, slot.w, slot.h)
        val of = listOf(now, g, frame, from, since, radius, slot.ox, slot.oy, box.toList(), slot.textZone.toList())
        lines?.takeIf { linesOf == of }?.let { return it }
        field.joinRadius = radius
        // Carried, its words are off its slot as it is: it is drawn as one laid out there.
        val by = offAt(now)
        box[0] -= by.x
        box[1] -= by.y
        return made(clock, g, frame, dead, slot.at(slot.ox + by.x, slot.oy + by.y), box, dripsOf).also {
            lines = it
            linesOf = of
        }
    }

    private fun made(
        clock: MutantClock,
        g: Instance?,
        frame: BodyFrame?,
        dead: DeadPixels?,
        slot: Slot,
        box: DoubleArray,
        dripsOf: (List<Drip>) -> List<Primitive>,
    ): MorphLines {
        val now = clock.nowMs
        if (g == null) waited = true
        val f = from?.takeIf { g == null || shapeRuns(now) }
        val x = slot.ox + box[0]
        val y = slot.oy + box[1]
        val w = box[2]
        val h = box[3]
        val z = slot.textZone
        val zone = if (z[2] <= 0) null else doubleArrayOf(slot.ox + z[0], slot.oy + z[1], z[2], z[3])
        val shape = if (g == null || (frame == null && !clean)) null else shapeOf(g, frame)
        if (f == null) {
            checkNotNull(shape)
            val drawn = field.draw(shape, null, x, y, w, h, 0.0, 0.0, zone)
            val (body, spots) = MorphStill(shape, checkNotNull(g), dead).of(drawn, wordsIn(slot, x, y))
            val whole = MorphDrips(g, g.drips).takeIf { g.slot.w == w && g.slot.h == h }
            return MorphLines(drawn, body, spots, null, whole, null, 1.0)
        }
        val p = if (g == null) 0.0 else progress(now, since)
        val e = 1 - (1 - p) * (1 - p)
        // B-243: between two wears of one body its own drips draw up or let down.
        val drips = if (g == null || foreign) null else f.drips?.towards(g, e)
        // The still layers change over at the middle, on the tick the rest of the picture steps on; of one body, on the first.
        val tick = clock.restTimeMs()
        val past = shape != null && if (drips != null) tick > since else tick >= since + MutantMotion.SLIDE_MS / 2
        val wears = drips?.let { MorphWear(dripsOf(it.lengths), past) }
        val drawn = field.draw(f.shape, shape, x, y, w, h, p, e, if (foreign) null else zone, wears)
        val still = if (past && g != null) MorphStill(shape, g, dead) else f.still
        val (body, spots) = still.of(drawn, if (foreign) null else wordsIn(slot, x, y))
        val hung = drips?.takeIf { g?.slot?.w == w && g.slot.h == h }
        return MorphLines(drawn, body, spots, f.speckle.takeIf { !past }, hung, f, e)
    }

    // The clean frame's shape is made once for a slot.
    private var plain: MorphShape? = null
    private var plainOf: Slot? = null

    /** [g]'s own shape as [frame] draws it; of a clean frame, that one's. */
    fun shapeOf(
        g: Instance,
        frame: BodyFrame?,
    ): MorphShape {
        if (!clean) return MorphShape.of(g, checkNotNull(frame))
        plain?.takeIf { plainOf === g.slot }?.let { return it }
        return MorphShape.clean(g.slot).also {
            plain = it
            plainOf = g.slot
        }
    }

    /** [slot] with its words' zones by the picture's corner, at ([x], [y]). */
    private fun wordsIn(
        slot: Slot,
        x: Double,
        y: Double,
    ): Slot {
        fun DoubleArray.put() =
            if (this[2] <= 0) this else doubleArrayOf(this[0] + slot.ox - x, this[1] + slot.oy - y, this[2], this[3])
        return slot.with(slot.textZone.put(), slot.cleanZone.put())
    }

    /**
     * Notes what this draw shows: [g] at rest or, with a [moment], on its way. [fill] is its fill at rest,
     * [under] what of it shows now, [shapeOf] its shape where it is at rest.
     */
    fun showed(
        clock: MutantClock,
        g: Instance,
        dead: DeadPixels?,
        moment: MorphMoment?,
        look: () -> BodyLook,
        fill: Color,
        speckle: Speckle,
        boil: HeatMachine,
        d: Float,
        shapeOf: () -> MorphShape,
        under: (now: Double) -> Pair<MutantPourUnder, Boolean>,
    ) {
        val at = clock.nowMs
        shown = { now ->
            val shape = if (moment != null) checkNotNull(field.shape()) else shapeOf()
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
                look(),
                fill,
                picture,
                pouring,
                boil,
                (place ?: Offset.Zero) + corner,
                now,
                at.takeIf { moment != null },
                moment?.speckle ?: speckle,
                if (moment != null) moment.drips else MorphDrips(g, g.drips),
            )
        }
    }

    private companion object {
        /** The most a turned run may start in the past, ms: a clock's longest step. */
        const val MOST_BACK_MS = 50.0

        /** The frames a size under the pause stands before the body is made for it: a tick at 120 Hz, two at 60. */
        const val UNMOVED_FRAMES = 15

        /** Past any body, dp. */
        const val FAR = 1e4f

        /** Past any body, px. */
        const val PAST = 1e6f

        /** The least side of a picture, dp, as of a slot a body is made for. */
        const val LEAST = 1.0
    }
}

/** This slot at another place. */
private fun Slot.at(
    x: Double,
    y: Double,
) = Slot(x, y, w, h, r, over, dripShare, wobble, round, calm, dead, marks, edge, textZone, cleanZone)

/** This slot with other zones. */
private fun Slot.with(
    text: DoubleArray,
    clean: DoubleArray,
) = Slot(ox, oy, w, h, r, over, dripShare, wobble, round, calm, dead, marks, edge, text, clean)

/** This slot [by] times as wide and as high, about the middle of its top, its words where they are (B-261). */
internal fun Slot.stretched(by: Size): Slot {
    val wide = w * by.width
    val near = (w - wide) / 2

    fun DoubleArray.put() = if (this[2] <= 0) this else doubleArrayOf(this[0] - near, this[1], this[2], this[3])
    return Slot(
        ox + near,
        oy,
        wide,
        h * by.height,
        r,
        over,
        dripShare,
        wobble,
        round,
        calm,
        dead,
        marks,
        edge,
        textZone.put(),
        cleanZone.put(),
    )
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
