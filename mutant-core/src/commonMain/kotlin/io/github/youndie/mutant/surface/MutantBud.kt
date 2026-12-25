package io.github.youndie.mutant.surface

import androidx.compose.ui.geometry.Offset
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.gen.NeckPlace
import io.github.youndie.mutant.tokens.MutantMotion
import kotlin.math.max
import kotlin.math.min

/**
 * How the body of a [MutantAppear] comes out of a neighbour in its [MutantMorphGroup] and goes back into it (B-237).
 *
 * The way is one number, 0 inside the neighbour and 1 at home, which grows or falls at one rate: leaving is coming backwards,
 * and a turn goes on from where the body is. Only the picture goes, from [START] of the neighbour's shorter side inside it
 * to the slot; the slot stands. All of it is the frame's thread's.
 */
internal class MutantBud(
    private val group: MorphGroup,
) {
    /** The [MutantMorphKey] of the body to come out of; null: the nearest one beside the place. */
    var named: Any? = null

    /** The body it came out of or goes into, and the body itself. */
    var source: MorphMember? = null
        private set
    private var member: MorphMember? = null
    val of: MorphMember? get() = member

    /** The neighbour is still to be looked for: the content has only just been composed. */
    var pending = false
        private set

    /** Whether the body goes this way; else it tunes in and out. */
    var leads = false
        private set

    private var out = true
    private var from = 0.0

    /** When it set out from [from]; NaN while the browser still builds it. */
    private var since = Double.NaN

    // The box it starts from, dp from its slot's corner, as it was when the neighbour last stood there.
    private var x = 0.0
    private var y = 0.0
    private var w = 0.0
    private var h = 0.0

    private var asked = Double.NaN

    /** Its place among all that were composed anew in the group. */
    var rank = 0
        private set

    /**
     * B-268: those of its row, joined to its neighbour and each to the next, and how far its room moved each of them as the layout
     * opened it, dp. While it is on its way the pictures of [row] stand off their slots by what is still to open.
     */
    private var opened: Map<MorphMember, Offset> = emptyMap()
    var row: Map<MorphMember, Offset> = emptyMap()
        private set

    /** Those that came with it. */
    private var cascade: BudCascade? = null

    /** The layout moved those of its row by [by] to make its room. */
    fun opens(by: Map<MorphMember, Offset>) {
        opened = by
        row = by
    }

    /**
     * It leaves [all], its row. The layout keeps its room until it has gone, so what its going will move them by is what its coming
     * did; one that joined them since goes as its neighbour on that side.
     */
    private fun closes(all: List<MorphMember>) {
        row = all.associateWith { o -> opened[o] ?: beside(o, opened.filterKeys { it in all }) }
    }

    /** What its room moves [o] by: what it does the nearest of [known] on that side. */
    private fun beside(
        o: MorphMember,
        known: Map<MorphMember, Offset>,
    ): Offset {
        val of = checkNotNull(member)
        val on = of.wayTo(o)
        return known.entries
            .filter { (m, _) -> of.wayTo(m).let { it.x * on.x + it.y * on.y > 0 } }
            .minByOrNull { (m, _) -> m.wayTo(o).getDistance() }
            ?.value ?: Offset.Zero
    }

    /** [o] sets out in the row while this one is on its way: its slot is where the room of this one is open (B-269). */
    fun takes(o: MorphMember) {
        val by = beside(o, row)
        row = row + (o to by)
        o.push(this, by)
    }

    /** It is no longer on its way. */
    fun rest() {
        for (m in row.keys) m.turn?.unpush(this)
        row = emptyMap()
    }

    /** Whether it set out from its neighbour in the frame of [now]. */
    fun comes(now: Double): Boolean = leads && out && asked == now

    /** The share of the way still to its slot, as its box goes: 1 in the neighbour. */
    fun leftAt(now: Double): Double = if (travels(now)) (1 - at(now)) * (1 - at(now)) else 0.0

    /** The content is composed anew at [now]. */
    fun ask(now: Double) {
        pending = true
        leads = false
        asked = now
        rank = group.ranks++
    }

    /** Whether the layout of now is that composition's; one laid out later has begun to tune in. */
    fun inTime(now: Double): Boolean = now - asked <= MutantClock.MAX_STEP_MS

    /** Whether the layout of now is to tell what it comes out of, and has not yet. */
    fun asks(now: Double): Boolean = pending && inTime(now)

    /** What stands beside the place is known: [source] is what the body [of] comes out of; null if it is to tune in. */
    fun come(
        of: MorphMember?,
        source: MorphMember?,
        now: Double,
    ) {
        pending = false
        if (of == null || source == null) return
        leads = true
        out = true
        from = 0.0
        since = Double.NaN
        between(of, source, now)
        cascade = source.cascade?.takeIf { it.asked == now } ?: BudCascade(now).also { source.cascade = it }
        cascade?.add(this)
        of.group.sets(of, new = true)
    }

    /** The body can be drawn. */
    fun ready(now: Double) {
        if (leads && since.isNaN()) since = inTurn(now, cascade)
    }

    /** Turns back out half-way. */
    fun back(now: Double) {
        if (!leads) return
        from = at(now)
        out = true
        since = now
    }

    /** Leaves for the neighbour, if there is one now; one half-way turns and goes back to where it came from. */
    fun leave(now: Double) {
        pending = false
        val of = member ?: return
        if (leads && !home(now)) {
            from = at(now)
            out = false
            since = now
            return
        }
        val to = of.group.beside(of, named, source, now)
        leads = to != null
        if (to == null) return
        from = 1.0
        out = false
        between(of, to, now)
        closes(of.group.rowOf(of, now))
        for ((m, by) in row) m.push(this, by)
        since = inTurn(now, null)
        of.group.sets(of, new = false)
    }

    /** It is where it was going, at once: the pause ends every transition (D7). */
    fun land() {
        pending = false
        if (!leads) return
        leads = false
        member?.let { it.group.sets(it, new = false) }
    }

    /**
     * The bodies of one neighbour go one after another, the brief's cascade, and all are home by its 500 ms. Those that
     * come together ([with]) go in the order they stand in the composition, whichever the browser has built first (B-259); one
     * built after its time goes at once.
     */
    private fun inTurn(
        now: Double,
        with: BudCascade?,
    ): Double {
        val source = checkNotNull(source)
        val free = max(now, source.budAt + CASCADE_MS)
        val due = if (with == null) free else max(now, with.from(free) + with.turnOf(this) * CASCADE_MS)
        val at = min(due, now + LAST_MS)
        source.budAt = max(source.budAt, at)
        return at
    }

    private fun between(
        of: MorphMember,
        source: MorphMember,
        now: Double,
    ) {
        this.source = source
        if (member !== of) {
            member = of
            of.bud = this
        }
        place(now)
    }

    /** 0 in the neighbour, 1 at home. */
    fun at(now: Double): Double {
        if (!leads) return 1.0
        val p =
            if (since.isNaN()) 0.0 else stepped(now - since, MutantMotion.SLIDE_MS, member?.group?.steps == true)
        return if (out) min(1.0, from + p) else max(0.0, from - p)
    }

    fun home(now: Double): Boolean = out && at(now) >= 1

    /** Whether the body is drawn elsewhere than in its slot, or is about to be. */
    fun travels(now: Double): Boolean = leads && !home(now)

    fun runs(now: Double): Boolean = leads && if (out) at(now) < 1 else at(now) > 0

    fun gone(now: Double): Boolean = !out && at(now) <= 0

    /** Where the neighbour has it start: well inside, as near to the slot as that goes. */
    private fun place(now: Double) {
        val of = checkNotNull(member)
        val source = checkNotNull(source)
        val a = of.coords?.takeIf { it.isAttached } ?: return
        val b = source.coords?.takeIf { it.isAttached } ?: return
        val d = of.density.toDouble()
        val at = a.localPositionOf(b, Offset.Zero)
        val bw = b.size.width / d
        val bh = b.size.height / d
        val side = min(bw, bh) * START
        w = min(a.size.width / d, side)
        h = min(a.size.height / d, side)
        // Its middle is where a strand of the neighbour's may start, so the two are not yet out of each other at all.
        val inset = max(NeckPlace.roundOf(bw, bh, source.radius), side / 2 + INSIDE + source.radius * CORNER)
        // B-268: its neighbour may stand off its slot, moved by the room of this one: it is the place it had without that room.
        val off = source.turn?.offAt(now, whole = this) ?: Offset.Zero
        val x0 = at.x / d
        val y0 = at.y / d

        fun near(
            middle: Double,
            from: Double,
            length: Double,
        ) = if (length <= 2 * inset) from + length / 2 else middle.coerceIn(from + inset, from + length - inset)
        x = near(a.size.width / d / 2, x0, bw) - w / 2 + off.x
        y = near(a.size.height / d / 2, y0, bh) - h / 2 + off.y
    }

    /** Where the picture of a body is whose own box is ([bx], [by], [bw], [bh]), dp from the slot's corner. */
    fun box(
        now: Double,
        bx: Double,
        by: Double,
        bw: Double,
        bh: Double,
    ): DoubleArray {
        if (!travels(now)) return doubleArrayOf(bx, by, bw, bh)
        place(now)
        val left = leftAt(now)
        return doubleArrayOf(bx + (x - bx) * left, by + (y - by) * left, bw + (w - bw) * left, bh + (h - bh) * left)
    }

    private companion object {
        /** What it is as it starts, of the neighbour's shorter side: a square this large lies well inside a circle. */
        const val START = .5

        /** How far inside the neighbour's slot it is then, dp, past its corner: neither its edge's waves nor its outline show. */
        const val INSIDE = 5.0

        /** How far a square's corner is to go in to lie within a round one, of its radius: 1 − 1 / √2. */
        const val CORNER = .293

        /** How far apart the bodies of one neighbour set out, ms: the brief's cascade of a card's appearing. */
        const val CASCADE_MS = 40.0

        /** The latest a body of a cascade sets out, ms: the brief has a screen whole by 500. */
        const val LAST_MS = 500 - MutantMotion.SLIDE_MS
    }
}

/** The bodies that come out of one neighbour together, [asked] for at one moment. */
internal class BudCascade(
    val asked: Double,
) {
    private val ranks = ArrayList<Int>()
    private var first = Double.NaN

    fun add(bud: MutantBud) {
        ranks += bud.rank
    }

    /**
     * How many go before [bud]. Compose tells of bodies as deep as each other in the order of their hashes, so the order they are told
     * of in is no order at all (B-271).
     */
    fun turnOf(bud: MutantBud): Int = ranks.count { it < bud.rank }

    /** When its first is due: as the first body of it, whichever that is, can be drawn at [free]. */
    fun from(free: Double): Double {
        if (first.isNaN()) first = free
        return first
    }
}
