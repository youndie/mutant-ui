package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.gen.BodyFrame
import io.github.youndie.mutant.gen.DeadPixels
import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.FieldJoin
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.JoinBody
import io.github.youndie.mutant.gen.JoinedBody
import io.github.youndie.mutant.gen.NeckArm
import io.github.youndie.mutant.gen.NeckLife
import io.github.youndie.mutant.gen.NeckPlace
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Lets the slime bodies in [content] flow into each other (B-233): two that come nearer than [spacing] reach for each other
 * and are one body with one outline, by a strand at first and along their whole sides from about half of [spacing]. Drawn
 * apart they hold on to 1.6 of [spacing], the strand thinning; then it tears and draws back into both (B-232). A row to be
 * one piece keeps its gaps under half of [spacing], and one of separate bodies at [spacing] or over it.
 *
 * Bodies laid out near each other are joined from their first frame; the catch and the tear are for those that move. Under
 * reduce motion they join and part at once.
 *
 * Only the picture changes. The layout, the touch targets, the order of focus and what a reader hears are what they would
 * be without the group, a neck takes no room and no press, and it stays out of the clean zone around words and icons.
 *
 * The bodies are those of the kit's components placed in [content], at any depth, but for a body inside another: a card's
 * button is the card's content and joins nothing. A group inside a group is its own, and its bodies join each other alone.
 * One that a [MutantAppear] brings in buds from a neighbour beside its place, and one it takes out goes back into it (B-237).
 *
 * They may be moved in any way that keeps their size: by layout, `Modifier.offset`, a scroll, a layer's translation; one
 * that a layer turns or scales stands by itself meanwhile. So does one that a clip parts from its neighbour, as the last row
 * a list shows from a body under the list; one that shows no slime (disabled, or a clean frame of success); and one that is
 * tuning in or out or sliding in its own slot. One that becomes another by a [MutantMorphKey], or takes another size, keeps
 * its necks all the way, and tears or catches where its picture leaves the reach or comes into it (B-256).
 * Those joined to it that the layout moves in the same frame, as the rest of a row, go to their places with it: their pictures
 * and words do, and their touch targets are there at once (B-263).
 *
 * Bodies of different fills join too, each keeping its own up to where the later one ends.
 *
 * The content stands in a box that passes its minimum size on, as [Box] with `propagateMinConstraints`.
 */
@Composable
public fun MutantMorphGroup(
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    val k = spacing.value.toDouble()
    val group = remember(k) { if (k > 0) MorphGroup(k) else null }
    Box(
        modifier
            .onGloballyPositioned { group?.placed(it) }
            // B-237: bodies on their way out of each other are told of each frame before it is drawn.
            .layout { measurable, c ->
                val p = measurable.measure(c)
                layout(p.width, p.height) {
                    group?.travel()
                    p.place(0, 0)
                }
            },
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalMutantMorphGroup provides group) { content() }
    }
}

/** The group a body joins its neighbours in: the nearest [MutantMorphGroup], and none inside another body. */
internal val LocalMutantMorphGroup = staticCompositionLocalOf<MorphGroup?> { null }

/** The bodies of one [MutantMorphGroup], which join over [k] dp. All of it is the frame's thread's. */
internal class MorphGroup(
    val k: Double,
) {
    private val members = LinkedHashSet<MorphMember>()
    val join = FieldJoin()

    init {
        ProgramWarmUp.joins = true
    }

    // The joins of the next tick, made off the frame's thread, one at a time.
    private val aheadTurn = Mutex()
    private val aheadJoin = FieldJoin()
    private val aheadOut = JoinedBody()

    /** What the first of [parts] draws joined with the others, made off the frame's thread. */
    suspend fun joinedAhead(
        of: List<Instance>,
        parts: List<JoinPart>,
        onGpu: Boolean,
    ): BodyPaths? =
        aheadTurn.withLock { joinedOf(aheadJoin, aheadOut, k, of, parts, spill(parts[0]).toFloat().takeIf { onGpu }) }

    /** The next [MutantBud.rank]. */
    var ranks = 0

    /** Whether the theme steps its transitions; a member's surface tells it. */
    var steps = false
    private val pace = { elapsed: Double, duration: Double -> stepped(elapsed, duration, steps) }

    var coords: LayoutCoordinates? = null

    // B-263: where the group stood in the window, and how far it went in the frame of [rootAt].
    private var root: Offset? = null
    private var rootAt = Double.NaN
    private var rootWent = Offset.Zero
    private var rootDensity = Float.NaN

    fun placed(at: LayoutCoordinates) {
        coords = at
        members.firstOrNull()?.let { movedIn(it.clock.nowMs) }
    }

    /** How far the group itself went in the window in the frame of [now], px. */
    fun movedIn(now: Double): Offset {
        val here = coords?.takeIf { it.isAttached }?.positionInRoot() ?: return Offset.Zero
        val density = members.firstOrNull()?.density ?: rootDensity
        val went =
            here - (root?.let { if (rootDensity.isNaN()) it else rescaled(it, rootDensity, here, density) } ?: here)
        rootDensity = density
        rootWent = if (rootAt == now) rootWent + went else went
        rootAt = now
        root = here
        return rootWent
    }

    /** Where [at] stands in the group, px; null before the group is laid out. */
    fun placeOf(at: LayoutCoordinates): Offset? {
        val c = coords?.takeIf { it.isAttached } ?: return null
        return if (at.isAttached) c.localPositionOf(at, Offset.Zero) else null
    }

    /** What a body that comes with a key goes on from where none of this group left it: one of another group (B-274). */
    var lends: (() -> MorphFrom?)? = null

    /** The way of the body with [key]. */
    fun turnOf(key: Any): MorphTurn? = members.find { it.key == key }?.turn

    /** The body with [key] shows again, or shows no more. */
    fun keyChanged(key: Any) {
        members.find { it.key == key }?.let { changed(it) }
    }

    // B-236: what the keyed bodies that left in this frame showed.
    private val left = HashMap<Any, MorphFrom>()

    fun leave(
        key: Any,
        from: MorphFrom,
    ) {
        left.values.removeAll { it.left != from.left }
        left[key] = from
    }

    /** What the body with [key] that left at [now] showed, once; null if none did. */
    fun take(
        key: Any,
        now: Double,
    ): MorphFrom? = left.remove(key)?.takeIf { it.left == now }

    /**
     * What held the body [from] is of to its neighbours holds [member], which goes on from it (B-256). A neighbour that left in
     * the same frame is the one with its key: whichever of the two is laid out last finds the other.
     */
    fun inherit(
        member: MorphMember,
        from: MorphFrom,
    ) {
        for ((o, neck) in from.necks) {
            val other = if (o in members) o else members.find { it !== member && it.key != null && it.key == o.key }
            if (other == null) continue
            val first = if (neck.first === o) other else member
            Neck(first, if (first === member) other else member, neck.life)
                .also {
                    it.place = neck.place
                    it.over = if (neck.over === o) other else member
                    it.away = neck.away
                }.between(member, other)
        }
    }

    // Bodies composed together are of one batch, which the layout after them ends.
    private var batch = 0
    private var open = false

    fun add(member: MorphMember) {
        if (members.add(member)) member.batch = batch
        open = true
    }

    fun remove(member: MorphMember) {
        val now = member.clock.nowMs
        member.turn?.release(now)
        late -= member
        member.bud?.takeIf { it.travels(now) }?.let { gone(it, now) }
        members -= member
        travellers -= member
        for (o in member.near.keys.toList()) part(member, o)
        for (o in members) o.forget(member)
    }

    // B-268: those the layout moved while one that comes is still to say out of what, and the rows of those gone in the frame of
    // [closedAt], whose room the layout takes away in it.
    private val late = LinkedHashSet<MorphMember>()
    private val closed = LinkedHashSet<MorphMember>()
    private var closedAt = Double.NaN

    /** The body of [bud] has left the composition: its row goes on from where it stands, wherever the layout has it now. */
    private fun gone(
        bud: MutantBud,
        now: Double,
    ) {
        if (closedAt != now) closed.clear()
        closedAt = now
        for (m in bud.row.keys) {
            if (m !in members) continue
            // It has given its hold back by now.
            if (bud.of?.pushes(m) == true) {
                bud.source
                    ?.necks
                    ?.get(m)
                    ?.takeIf { lentTo(it) >= 1 }
                    ?.life
                    ?.hold()
            }
            m.turn?.outlive(bud, now)
            closed += m
            turns(m)
        }
    }

    /** One that came has said what it comes out of, or that it does not: once all have, those they moved are placed. */
    fun told(now: Double) {
        if (members.any { it.asks() }) return
        val all = late.toList()
        late.clear()
        for (m in all) relaid(m, now)
    }

    /** Those joined to [member], each to the next, but it. */
    fun rowOf(
        member: MorphMember,
        now: Double,
    ): List<MorphMember> = joinedTo(member, now) - member

    // B-237: the bodies on their way out of a neighbour or into it; B-256: and those from another body or size.
    private val travellers = LinkedHashSet<MorphMember>()
    private var setOut by mutableIntStateOf(0)

    /** [member] sets out from a neighbour or for one; a [new] one is nothing to anybody in the slot it is not in yet. */
    fun sets(
        member: MorphMember,
        new: Boolean,
    ) {
        if (new) for (o in member.near.keys.toList()) part(member, o)
        moved(member)
        turns(member)
    }

    /** [member] is on its way: its neighbours hear of it in each frame. */
    fun turns(member: MorphMember) {
        if (travellers.add(member)) setOut++
    }

    /** Moves the bodies on their way to where they are in this frame. Run as the group is placed: it is told of each frame. */
    fun travel() {
        setOut
        if (travellers.isEmpty()) return
        for (m in travellers.toList()) {
            m.clock.frame
            // What is told here is read by nobody here: a placement that reads what it writes runs again for ever, frame or none.
            Snapshot.withoutReadObservation {
                moved(m)
                m.stirred++
                changed(m)
                if (!m.travels()) m.bud?.rest()
                if (!m.travels() && !m.turns()) travellers -= m
            }
        }
    }

    /**
     * The body that [member] comes out of or goes back into: the one with the key [named], or, with none, [last], or the nearest.
     * It has slime, stands still, was there before, and is beside the slot, within the reach of a neck unless it is named; null: none.
     */
    fun beside(
        member: MorphMember,
        named: Any?,
        last: MorphMember?,
        now: Double,
    ): MorphMember? {
        var best: MorphMember? = null
        var least = if (named != null) Double.POSITIVE_INFINITY else NeckPlace.TEAR * k
        for (o in members) {
            if (o === member || (named != null && o.key != named)) continue
            if (o.since.isNaN() || o.since >= now || o.travels() || o.turn?.changes(now) == true || !o.joins()) continue
            // Its picture may stand off its slot, over this one's, while a room beside it opens (B-269).
            val gap = member.placeOf(o, member.besides(o, held = true) ?: continue, laidOut = true).gap
            if (gap < 0 || gap >= least) continue
            if (o === last) return o
            best = o
            least = gap
        }
        return best
    }

    /** [a] and [b] are nothing to each other from this frame on. */
    private fun part(
        a: MorphMember,
        b: MorphMember,
    ) {
        a.necks.remove(b)
        b.necks.remove(a)
        if (a.near.remove(b) == null) return
        b.near.remove(a)
        a.stirred++
        b.stirred++
    }

    /**
     * After a layout, for each body it placed anew ([at]). Where one began to go to another size or shape, those joined to it, each
     * to the next, go with it (B-263): what the layout moved any of them by, but for what moved them all, runs out as that one's way
     * does, so that the gaps between their pictures are the layout's. All of them are placed here with the first the layout tells
     * of, before a neck is looked at: by the slots alone it would tear.
     */
    fun placed(
        member: MorphMember,
        at: LayoutCoordinates,
    ) {
        member.coords = at
        val now = member.clock.nowMs
        val changed = member.turn?.placed(at, now, member.density) == true
        when {
            // Where each is laid out may be read from all of them already, so none is looked at before it is known.
            !member.asks() && members.any { it.asks() } -> {
                late += member
                turns(member)
            }

            changed || (closedAt == now && member in closed) -> {
                relaid(member, now)
            }

            else -> {
                moved(member)
            }
        }
    }

    private fun relaid(
        member: MorphMember,
        now: Double,
    ) {
        val closes = closedAt == now && member in closed
        if (closes) for (m in closed) m.coords?.takeIf { it.isAttached }?.let { m.turn?.placed(it, now, m.density) }
        val all = joinedTo(member, now).let { if (closes) (it + closed).distinct() else it }
        val turned = closes || all.any { it.turn?.leaptAt(now) == true }
        val comers =
            if (turned) emptyList() else members.filter { it.bud?.comes(now) == true && it.bud?.source in all }
        if (!turned && comers.isEmpty()) return moved(member)
        val over = all.map { checkNotNull(it.turn).overAt(now) }
        val with =
            Offset(
                0f.coerceIn(over.minOf { it.x }, over.maxOf { it.x }),
                0f.coerceIn(over.minOf { it.y }, over.maxOf { it.y }),
            )
        if (comers.isEmpty()) carry(all, with, now) else open(comers, all, with, now)
        for (m in all) moved(m)
    }

    /** What the layout moved each of [all] by more than [with] runs out as the way of the one that turned does. */
    private fun carry(
        all: List<MorphMember>,
        with: Offset,
        now: Double,
    ) {
        val waits = all.firstNotNullOfOrNull { m -> m.turn?.takeIf { it.waits } }
        for (m in all) {
            checkNotNull(m.turn).carry(with, now, waits)
            if (m.turns()) turns(m)
            // Where the last two of a row go alike, neither's place beside the other changes.
            m.stirred++
        }
    }

    /**
     * What the layout moved each of [all] by more than [with] is the room of [comers], which opens as they come (B-268): of each,
     * by its size, that is on the side the body was moved from.
     */
    private fun open(
        comers: List<MorphMember>,
        all: List<MorphMember>,
        with: Offset,
        now: Double,
    ) {
        val rooms = comers.associateWith { LinkedHashMap<MorphMember, Offset>() }
        for (m in all) {
            val by = checkNotNull(m.turn).overAt(now) - with
            val across = comers.filter { it.wayTo(m).x * by.x > 0 }
            val down = comers.filter { it.wayTo(m).y * by.y > 0 }
            val wide = across.sumOf { it.size().width.toDouble() }.toFloat()
            val high = down.sumOf { it.size().height.toDouble() }.toFloat()
            for ((c, room) in rooms) {
                room[m] =
                    Offset(
                        if (c in across) by.x * c.size().width / wide else 0f,
                        if (c in down) by.y * c.size().height / high else 0f,
                    )
            }
        }
        for ((c, room) in rooms) {
            val bud = checkNotNull(c.bud)
            bud.opens(room)
            for ((m, by) in room) m.push(bud, by)
        }
        // B-269: each that comes stands in the room of the others that are on their way.
        for (c in comers) {
            for (o in travellers.toList()) if (o !== c && (o in comers || o in all)) o.bud?.takes(c)
        }
        // What each is to the others is known only now.
        for (c in comers) sets(c, new = true)
    }

    /** [member] and those joined to it, each to the next, all where the layout has them now. */
    private fun joinedTo(
        member: MorphMember,
        now: Double,
    ): List<MorphMember> {
        val all = linkedSetOf(member)
        do {
            val had = all.size
            // Placed, a body that comes takes over the necks of the one before it.
            for (m in all.toList()) {
                for ((o, neck) in m.necks.toList()) {
                    if (o in all || !neck.life.joined || neck.away) continue
                    val at = o.coords?.takeIf { it.isAttached } ?: continue
                    o.turn?.placed(at, now, o.density)
                    if (o.goes()) all += o
                }
            }
        } while (all.size > had)
        return all.filter { it.goes() }
    }

    /**
     * After a layout moved [member]: a body whose place beside another changed draws again in this frame, and so does the
     * other. A scroll moves them all and changes nothing between them. Here a pair catches and tears (B-232), by the gap
     * between their slots: a pair whose clock stands, or one of which was laid out in this very frame, is what it is at once.
     */
    fun moved(member: MorphMember) {
        if (open) {
            open = false
            batch++
        }
        val clock = member.clock
        val now = clock.nowMs
        if (member.since.isNaN()) member.since = now
        for (o in members) {
            if (o === member) continue
            val had = member.necks[o]
            val held = had != null && (had.life.joined || had.life.runs(now, pace))
            val at = member.besides(o, held)
            if (at == null) {
                part(member, o)
                continue
            }
            val neck = had ?: Neck(member, o, NeckLife(false)).also { it.between(member, o) }
            neck.place = if (neck.first === member) member.placeOf(o, at) else o.placeOf(member, at.back())
            if (had == null) {
                neck.over = if (later(member, o, at)) member else o
                neck.away = !(member.joins() && o.joins())
            }
            val atOnce = clock.holds > 0 || (had == null && (member.since == now || o.since == now))
            // B-268: one on its way and those of its row are to each other what they are where they are laid out; how much of it shows
            // is [Neck.share]'s.
            val gap =
                if (member.pushes(o) || o.pushes(member)) member.placeOf(o, at, laidOut = true).gap else neck.place.gap
            val turned = !neck.away && neck.life.follow(gap, k, now, atOnce, pace)
            if (at == member.near[o] && !turned) continue
            member.near[o] = at
            o.near[member] = at.back()
            member.stirred++
            o.stirred++
        }
    }

    /**
     * Whether [a] is drawn after [b], which stands at [at] from it: two composed together as they were composed; one put in
     * later as a list or a row has it, further down or along. Nothing in Compose tells it, and a `zIndex` or a body dropped
     * into a [Box] may make it wrong: the seam then lies up to `k / 4 + 2` dp past its place, and nothing shows between them.
     */
    private fun later(
        a: MorphMember,
        b: MorphMember,
        at: BesideAt,
    ): Boolean {
        // B-237: one that came out of the other ends at their seam on its way, so it does at home too.
        if (a.bud?.source === b) return true
        if (b.bud?.source === a) return false
        if (a.batch == b.batch) return members.indexOf(a) > members.indexOf(b)
        if (abs(at.dy) >= abs(at.dx)) return at.dy < 0
        return if (a.rightToLeft) at.dx > 0 else at.dx < 0
    }

    private fun Neck.between(
        a: MorphMember,
        b: MorphMember,
    ) {
        a.necks[b] = this
        b.necks[a] = this
    }

    /** What [member] is drawn as changed in composition: the bodies beside it draw their side of it again. */
    fun changed(member: MorphMember) {
        for (o in member.near.keys) o.stirred++
    }

    /** How far the pair of [neck] has grown together, 0…1; its reader hears of the next frame while that changes. */
    private fun lifeOf(neck: Neck): Double {
        val clock = neck.first.clock
        // The pause ends what moves, as it does every transition (D7).
        if (neck.first.instant || clock.paused || clock.frozen) neck.life.land()
        if (neck.life.runs(clock.nowMs, pace)) clock.frame
        return max(neck.life.at(clock.nowMs, pace) * neck.share(), lentTo(neck))
    }

    /**
     * What the bodies on their way between [neck]'s two have let go of their hold on them (B-268), 0…1: the two are held by what is
     * between them while it is there and by their own neck where it is not, so the row is one piece all the way. Between them may
     * be several, each joined to the next where they are laid out (B-269): the least of what they let go counts.
     */
    private fun lentTo(neck: Neck): Double {
        val a = neck.first
        val b = neck.second
        var best = 0.0

        fun via(
            at: MorphMember,
            least: Double,
            been: List<MorphMember>,
        ) {
            for ((o, link) in at.necks) {
                if (!link.life.joined || link.away) continue
                if (o === b) {
                    if (been.isNotEmpty()) best = max(best, least)
                } else if (o !== a && o !in been) {
                    val left = min(least, 1 - o.held())
                    if (left > best) via(o, left, been + o)
                }
            }
        }
        if (travellers.isNotEmpty()) via(a, 1.0, emptyList())
        return best
    }

    /**
     * [member] and the bodies it may join where they stand now, itself first; none if there are none. A body that loses its
     * slime tears off, and its neighbour's half of the strand draws back alone (B-235); one that gets it back catches.
     */
    private fun standing(member: MorphMember): List<Standing> {
        if (member.near.isEmpty()) return emptyList()
        val there = member.joins()
        val all = arrayListOf(member)
        val places = arrayListOf(HERE)
        for (o in members) {
            val neck = member.necks[o] ?: continue
            // Asked again: a clip may have come between them since the layout.
            val at = member.besides(o, held = true)
            settle(neck, there && at != null && o.joins())
            if (neck.away || at == null || !o.there()) continue
            all += o
            places += at
        }
        if (!there) return emptyList()
        val standing =
            all.mapIndexed { i, m ->
                Standing(
                    m,
                    places[i],
                    m.necks.flatMap { (o, neck) ->
                        // A neck of a neighbour's own with a third body.
                        if (m !== member && o !== member) settle(neck, o.joins())
                        neck.armOf(m, lifeOf(neck), k)
                    },
                    all.map { o -> m.necks[o]?.let { lifeOf(it) } ?: 0.0 },
                    all.map { o -> m.necks[o]?.over === m },
                    if (m.travels()) all.indexOf(m.bud?.source) else -1,
                )
            }
        return if (standing.size == 1 && standing[0].arms.isEmpty()) emptyList() else standing
    }

    /** Tears [neck] when its two are no longer [both] there to be joined, and lets it catch again when they are. */
    private fun settle(
        neck: Neck,
        both: Boolean,
    ) {
        if (neck.away == !both) return
        neck.away = !both
        val clock = neck.first.clock
        if (both) {
            neck.life.follow(neck.place.gap, k, clock.nowMs, clock.holds > 0, pace)
        } else {
            neck.life.tear(clock.nowMs, clock.holds > 0, pace)
        }
    }

    /**
     * [member], whose frame at this moment is [frame] of [g], and the bodies it may join, each with its own; none if it joins
     * nothing.
     */
    fun beside(
        member: MorphMember,
        g: Instance,
        frame: BodyFrame,
    ): List<Beside> =
        standing(member).map { s ->
            if (s.of === member) {
                Beside(g, s.part(frame, member))
            } else {
                val (of, drawn) = checkNotNull(s.of.shown())
                Beside(of, s.part(drawn, member))
            }
        }

    /**
     * [member] and the bodies it may join at the next tick, [at], if they stay where they are; null if one of them is not at
     * rest.
     */
    fun besideAt(
        member: MorphMember,
        at: Double,
    ): List<BesideNext>? =
        standing(member).map { s ->
            val g = s.of.built()?.first ?: return null
            BesideNext(g, s.of.next(at) ?: return null) { s.part(it, member) }
        }

    /** How far past its slot, dp, a body can be felt by another: what [FieldJoin] looks over. */
    val reach: Double get() = 1.25 * k + 10

    /** How far past its own contour, dp, a joined body is drawn: `FieldJoin`'s cap, or its half of a strand in [part]. */
    fun spill(part: JoinPart): Double = ceil(max(k / 4, part.arms.maxOfOrNull { it.out } ?: 0.0) + 2)
}

/** Where one body stands from another, px, and the size of its slot. */
internal data class BesideAt(
    val dx: Double,
    val dy: Double,
) {
    /** From the other one; not `-dx`, whose −0.0 is another place than 0.0 to a data class. */
    fun back() = BesideAt(0.0 - dx, 0.0 - dy)
}

private val HERE = BesideAt(0.0, 0.0)

/** What holds two bodies of a group together (B-232). */
internal class Neck(
    /** The one of the two that [place] is seen from. */
    val first: MorphMember,
    val second: MorphMember,
    val life: NeckLife,
) {
    lateinit var place: NeckPlace

    /** The one of the two drawn over the other (B-235). */
    lateinit var over: MorphMember

    /** One of the two was not there to be joined when they last drew. */
    var away = false

    /**
     * How much of its life a pair shows while one of them is on its way (B-237), 0…1: a body still inside the one it comes out
     * of does not swell it, and pulls nothing else before it is out.
     */
    fun share(): Double {
        val a = first.way()
        val b = second.way()
        if (a >= 1 && b >= 1) return 1.0
        if (first.pushes(second) || second.pushes(first)) return min(first.held(), second.held())
        val own = (a < 1 && first.bud?.source === second) || (b < 1 && second.bud?.source === first)
        return if (own) max(place.out, min(a, b)) else min(a, b)
    }

    /** [of]'s half of the strand at [life]. */
    fun armOf(
        of: MorphMember,
        life: Double,
        k: Double,
    ): List<NeckArm> {
        val arms = place.arms(life, k) ?: return emptyList()
        return listOf(if (of === first) arms.first else arms.second)
    }
}

/** The part of a body's way in which it takes the hold on those of its row from its neighbour, or gives it back (B-268). */
private const val HANDED = .1

/** One body where another draws: its place from that one, and what its necks have come to. */
private class Standing(
    val of: MorphMember,
    val at: BesideAt,
    val arms: List<NeckArm>,
    val pulls: List<Double>,
    val over: List<Boolean>,
    val outOf: Int,
) {
    fun part(
        frame: BodyFrame,
        by: MorphMember,
    ): JoinPart {
        val (dx, dy) = by.steadyTo(of, at)
        return JoinPart(frame, dx, dy, arms, pulls, over, of.inkNow(), of.castsNow(), of.red, outOf)
    }
}

/** A body at a draw, itself or one beside it: its instance, its frame and place. */
internal class Beside(
    val g: Instance,
    val part: JoinPart,
)

/** A body at the next tick: its frame is being built, and [part] places it. */
internal class BesideNext(
    val g: Instance,
    val frame: Deferred<BodyFrame>,
    val part: (BodyFrame) -> JoinPart,
)

/** What this makes, waited for; null if it was cancelled, its body having left the composition. */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun Deferred<BodyFrame>.orNull(): BodyFrame? {
    join()
    return if (getCompletionExceptionOrNull() == null) getCompleted() else null
}

/** What a join was made of: another frame, another place or another moment of a neck is another join. */
internal data class JoinPart(
    val frame: BodyFrame,
    val dx: Double,
    val dy: Double,
    val arms: List<NeckArm>,
    val pulls: List<Double>,
    val over: List<Boolean>,
    val ink: Double,
    val casts: Boolean,
    val red: Boolean,
    val outOf: Int = -1,
)

/** The frame a body is drawn from at one moment, and how it was come by (`MutantSurface`). */
internal class BodyPick(
    val frame: BodyFrame,
    /** The time and the heats it is a frame of. */
    val t: Double,
    val kt: Double,
    val k: Double,
    val pressedShape: Boolean,
    /** Built ahead for its tick, or null. */
    val early: Ahead?,
    /** A body just cooled goes on drawing its last hot frame. */
    val kept: Boolean,
    val resting: Boolean,
    /** Drawn by paths where the shader draws a resting body. */
    val hotPaths: Boolean,
)

/** One body of a group: what its surface tells of it, and what it draws with its neighbours. */
internal class MorphMember(
    var group: MorphGroup,
    val clock: MutantClock,
) {
    var coords: LayoutCoordinates? = null

    /** A box [MorphGroup.reach] wider all round, which takes no room: how it is clipped is how the body's surroundings are. */
    var around: LayoutCoordinates? = null
    var density = 1f

    /** The drips' reach under the slot and the radius of its corners, dp. */
    var over = 0.0
    var radius = 0.0

    /** What it was composed together with, and whether its layout runs from right to left. */
    var batch = 0
    var rightToLeft = false

    /** Its outline's width, dp, and whether it has a shadow (B-235). */
    var ink = 0.0
    var casts = false
    var red = false

    /** The theme's reduce motion. */
    var instant = false

    /** The clock when the body was first laid out. */
    var since = Double.NaN

    /** Counts what asks this body to draw again: a neighbour that moved, came, went or changed. Read by its draw. */
    var stirred by mutableIntStateOf(0)

    /** Its [MutantMorphKey]. */
    var key: Any? = null

    /** Its way out of a neighbour and back (B-237), and when the last one set out from this body or for it. */
    var bud: MutantBud? = null
    var budAt = Double.NEGATIVE_INFINITY

    /** The last that came out of this body together (B-259). */
    var cascade: BudCascade? = null

    fun travels(): Boolean = bud?.travels(clock.nowMs) == true

    /** How far it is on its way, 1 at home. */
    fun way(): Double = bud?.at(clock.nowMs) ?: 1.0

    /** Its way from another body or its own size (B-256); null: it knows none. */
    var turn: MorphTurn? = null

    fun turns(): Boolean = turn?.turns(clock.nowMs) == true

    /** The room of [bud] moved the slot [by] (B-268): the picture is there as [bud] is. */
    fun push(
        bud: MutantBud,
        by: Offset,
    ) {
        turn?.push(bud, by)
        if (turns()) group.turns(this)
        stirred++
    }

    /** Whether it is laid out in this frame to come out of a neighbour, and is yet to say of which (B-268). */
    var asks: () -> Boolean = { false }

    /** Whether it is on its way out of a neighbour or into it, and [o] is of the row whose room that is (B-268). */
    fun pushes(o: MorphMember?): Boolean = travels() && bud?.row?.containsKey(o) == true && bud?.source !== o

    /** How much of the hold on those of its row it has, 1 at home (B-268). */
    fun held(): Double = min(1.0, way() / HANDED)

    /** Its slot's size, px, and the way from its middle to that of [o]. */
    fun size(): Size = coords?.size?.toSize() ?: Size.Zero

    fun wayTo(o: MorphMember): Offset {
        val a = coords?.takeIf { it.isAttached } ?: return Offset.Zero
        val b = o.coords?.takeIf { it.isAttached } ?: return Offset.Zero
        return a.localPositionOf(b, o.size().center) - size().center
    }

    /** Whether it can go with a body it is joined to (B-263), or comes for another itself. */
    fun goes(): Boolean = turn?.let { it.goes() || it.waits } == true

    fun inkNow(): Double = turn?.between(clock.nowMs, ink) { it.look.baseOutline.toDouble() } ?: ink

    fun castsNow(): Boolean = casts || turn?.casts(clock.nowMs) == true

    /** The radius of its corners now, in a box of [w] by [h] dp. */
    private fun radiusNow(
        w: Double,
        h: Double,
    ): Double = min(radius, min(w, h) / 2).let { own -> turn?.between(clock.nowMs, own) { it.shape.r } ?: own }

    /** Whether it has something to be joined by: an instance, or what it comes from while that is being built. */
    var there: () -> Boolean = { false }

    /** Whether it goes on from a body that had its key (B-236). */
    var comes: () -> Boolean = { false }

    /** The bodies near enough to be felt, and where each stands from this one. */
    val near = LinkedHashMap<MorphMember, BesideAt>()

    /** What holds it to each of [near]. */
    val necks = LinkedHashMap<MorphMember, Neck>()

    /** Whether its state has slime at all. */
    var slime: () -> Boolean = { false }

    /** Whether it shows slime that can join, now. */
    var joins: () -> Boolean = { false }

    /** The instance it has or takes in this frame; null while the browser still builds it. */
    var built: () -> Triple<Instance, FieldCache, DeadPixels?>? = { null }
    var pick: (Instance, FieldCache) -> BodyPick = { _, _ -> error("a member's surface sets it") }

    /** The instance and the frame it is drawn from now: on its way, the picture's, in a slot of its own. */
    var shown: () -> Pair<Instance, BodyFrame>? = { null }

    /** Begins its way from another body, if what it comes to is there: asked by one that waits for it (B-263). */
    var begin: () -> Unit = {}

    /** Its resting frame at the next tick, being built; null where it will not rest. */
    var next: (Double) -> Deferred<BodyFrame>? = { null }

    /** Whether that frame is to have its own paths too: its decorations are drawn by them (B-163). */
    var pathsAhead = false

    private var nextFor: Instance? = null
    private var nextAt = Double.NaN
    private var nextFrame: Deferred<BodyFrame>? = null

    /** The frame of [g] at [t], started once by [build]: the body and each of its neighbours wait for the same one. */
    fun frameAt(
        g: Instance,
        t: Double,
        build: () -> Deferred<BodyFrame>,
    ): Deferred<BodyFrame> {
        val f = nextFrame
        if (f != null && nextFor === g && nextAt == t && !f.isCancelled) return f
        return build().also {
            nextFor = g
            nextAt = t
            nextFrame = it
        }
    }

    private var picked: BodyPick? = null
    private var pickedFor: List<Any?>? = null

    /** The frame picked for [inputs], kept while they stand: this body and its neighbours draw it from the same one. */
    fun picked(
        inputs: List<Any?>,
        pick: () -> BodyPick,
    ): BodyPick {
        val p = picked
        if (p != null && pickedFor == inputs) return p
        return pick().also {
            picked = it
            pickedFor = inputs
        }
    }

    private val out = JoinedBody()
    private var pathsWith: List<JoinPart>? = null
    private var pathsOnGpu = false
    private var paths: BodyPaths? = null

    /** What the first of [parts], this body, draws joined with the others, or null where none changes it. Kept while they stand. */
    fun pathsWith(
        of: List<Instance>,
        parts: List<JoinPart>,
        onGpu: Boolean = false,
    ): BodyPaths? {
        if (pathsWith != parts || pathsOnGpu != onGpu) {
            paths = joinedOf(group.join, out, group.k, of, parts, group.spill(parts[0]).toFloat().takeIf { onGpu })
            pathsWith = parts
            pathsOnGpu = onGpu
        }
        return paths
    }

    /**
     * Where [o] stands from this body, px, or null where they cannot join: turned, parted by a clip, or too far, unless they
     * are [held] together.
     */
    fun besides(
        o: MorphMember,
        held: Boolean,
    ): BesideAt? {
        val a = coords?.takeIf { it.isAttached } ?: return null
        val b = o.coords?.takeIf { it.isAttached } ?: return null
        if (o.density != density || a.findRoot() !== b.findRoot()) return null
        val at = a.localPositionOf(b, Offset.Zero)
        val w = b.size.width.toFloat()
        val h = b.size.height.toFloat()
        // Another scale or a turn between them: their dp are not the same.
        val x = a.localPositionOf(b, Offset(w, 0f)) - at
        val y = a.localPositionOf(b, Offset(0f, h)) - at
        if (abs(x.x - w) > TURNED || abs(x.y) > TURNED || abs(y.x) > TURNED || abs(y.y - h) > TURNED) return null
        val place = BesideAt(at.x.toDouble(), at.y.toDouble())
        return place.takeIf { (held || reaches(o, it)) && sameClip(o) }
    }

    /** Whether [o], at [at] from this body, is near enough to be felt. */
    private fun reaches(
        o: MorphMember,
        at: BesideAt,
    ): Boolean {
        val a = box() ?: return false
        val b = o.box() ?: return false
        val r = group.reach

        fun rect(
            of: DoubleArray,
            x: Double,
            y: Double,
            by: Double,
            drips: Double,
        ) = Rect(
            (of[0] + x - by).toFloat(),
            (of[1] + y - by).toFloat(),
            (of[0] + x + of[2] + by).toFloat(),
            (of[1] + y + of[3] + drips + by).toFloat(),
        )
        return rect(a, 0.0, 0.0, r, over).overlaps(rect(b, at.dx / density, at.dy / density, 0.0, o.over))
    }

    // B-293: its size and how the others stand to it, in dp, whatever the page is scaled to.
    private val steadySize = SteadyDp()
    private val steadyPlaces = HashMap<MorphMember, SteadyDp>()

    /** [at], where [o] stands from it, in dp. */
    fun steadyTo(
        o: MorphMember,
        at: BesideAt,
    ): DoubleArray = steadyPlaces.getOrPut(o) { SteadyDp() }.of(density, at.dx.toFloat(), at.dy.toFloat())

    /** It is beside [o] no more. */
    fun forget(o: MorphMember) {
        steadyPlaces.remove(o)
    }

    /** The box it is drawn in, dp from its slot's corner: the slot, but on its way (B-237, B-256). */
    private fun box(laidOut: Boolean = false): DoubleArray? {
        val size = coords?.size ?: return null
        val (w, h) = steadySize.of(density, size.width.toFloat(), size.height.toFloat())
        if (laidOut) return doubleArrayOf(0.0, 0.0, w, h)
        val now = clock.nowMs
        if (travels()) {
            // B-269: where its slot is while the rooms of others on their way are not yet open.
            val off = turn?.offAt(now) ?: Offset.Zero
            return bud?.box(now, off.x.toDouble(), off.y.toDouble(), w, h)
        }
        return turn?.takeIf { it.turns(now) }?.box(now, w, h) ?: doubleArrayOf(0.0, 0.0, w, h)
    }

    /** How the picture of [o], whose slot is at [at] from this body's, stands to this one's; with [laidOut], how the slots do. */
    fun placeOf(
        o: MorphMember,
        at: BesideAt,
        laidOut: Boolean = false,
    ): NeckPlace {
        val a = checkNotNull(box(laidOut))
        val b = checkNotNull(o.box(laidOut))
        val (dx, dy) = steadyTo(o, at)
        return NeckPlace.of(
            a[2],
            a[3],
            radiusNow(a[2], a[3]),
            b[2],
            b[3],
            o.radiusNow(b[2], b[3]),
            dx + b[0] - a[0],
            dy + b[1] - a[1],
        )
    }

    /** Whether whatever clips this body and [o] between them and the window leaves the same of what lies around both. */
    private fun sameClip(o: MorphMember): Boolean {
        val a = around?.takeIf { it.isAttached } ?: return true
        val b = o.around?.takeIf { it.isAttached } ?: return true
        val root = a.findRoot()
        val both = root.localBoundingBoxOf(a, false).intersect(root.localBoundingBoxOf(b, false))
        val ofA = root.localBoundingBoxOf(a, true).intersect(both)
        val ofB = root.localBoundingBoxOf(b, true).intersect(both)
        if (ofA.isEmpty && ofB.isEmpty) return true
        return abs(ofA.left - ofB.left) < TURNED && abs(ofA.top - ofB.top) < TURNED &&
            abs(ofA.right - ofB.right) < TURNED && abs(ofA.bottom - ofB.bottom) < TURNED
    }

    /** The box around the body whose clip [sameClip] reads: as large as its surface, and [MorphGroup.reach] more. */
    @Composable
    fun BoxScope.Around() {
        Box(
            Modifier
                .matchParentSize()
                .layout { measurable, c ->
                    val r = (group.reach * density).toInt()
                    // Asked for its intrinsic size, as a chip asks its body, it has no bounds, and takes no room (B-236).
                    val w = if (c.hasBoundedWidth) c.maxWidth else 0
                    val h = if (c.hasBoundedHeight) c.maxHeight else 0
                    val p = measurable.measure(Constraints.fixed(w + 2 * r, h + 2 * r))
                    layout(w, h) { p.place(-r, -r) }
                }.onGloballyPositioned {
                    around = it
                },
        )
    }

    private companion object {
        /** Px between two places that are the same. */
        const val TURNED = .01f
    }
}

private fun LayoutCoordinates.findRoot(): LayoutCoordinates {
    var root = this
    while (true) root = root.parentCoordinates ?: return root
}

/**
 * What the first of [parts] draws joined with the others, [of] being the instance of each; null: its frame's own. With [spill], how
 * far past its own it may go, it is for the shader (B-234).
 */
private fun joinedOf(
    join: FieldJoin,
    out: JoinedBody,
    k: Double,
    of: List<Instance>,
    parts: List<JoinPart>,
    spill: Float?,
): BodyPaths? {
    if (spill == null) return joinedPaths(join, out, k, of, parts)
    val f = parts[0].frame.field
    val texels =
        join.joined(bodiesOf(of, parts), 0, k) { joinTexels(it, f.nx, f.ny, parts[0].casts, spill) } ?: return null
    // Asked for on whatever thread, seldom: with arrays of its own.
    return BodyPaths(texels) { checkNotNull(joinedPaths(FieldJoin(), JoinedBody(), k, of, parts)) }
}

private fun bodiesOf(
    of: List<Instance>,
    parts: List<JoinPart>,
): List<JoinBody> =
    parts.mapIndexed { i, p ->
        JoinBody(of[i], p.frame, p.dx, p.dy, p.arms, p.pulls, p.over, p.ink, p.casts, p.red, p.outOf)
    }

/** The paths the first of [parts] draws joined with the others, [of] being the instance of each; null: its frame's own. */
internal fun joinedPaths(
    join: FieldJoin,
    out: JoinedBody,
    k: Double,
    of: List<Instance>,
    parts: List<JoinPart>,
): BodyPaths? {
    if (!join.join(bodiesOf(of, parts), 0, k, out)) return null
    return BodyPaths(
        out.fill.toPath(),
        out.highlight.toPath(),
        parts[0].frame.flowLines.toPath(evenOdd = false),
        JoinedInk(
            out.outline.byWidth(),
            if (parts[0].red) out.still.toPath() else null,
            if (parts[0].casts) out.shape.toPath() else null,
        ),
    )
}
