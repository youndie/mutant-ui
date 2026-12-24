package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.gen.BodyFrame
import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.FieldJoin
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.JoinBody
import io.github.youndie.mutant.gen.JoinedBody
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Lets the slime bodies in [content] flow into each other (B-233): two that come near grow a neck between them and are one
 * body with one outline while they stay near; drawn apart they are two again. How near is [spacing], the radius they blend
 * over: a neck stands from a gap of about nine tenths of it between two flat sides, closer at rounded corners. A row to be
 * one piece keeps its gaps under half of [spacing], and one of separate bodies over it.
 *
 * Only the picture changes. The layout, the touch targets, the order of focus and what a reader hears are what they would
 * be without the group, a neck takes no room and no press, and it stays out of the clean zone around words and icons.
 *
 * The bodies are those of the kit's components placed in [content], at any depth, but for a body inside another: a card's
 * button is the card's content and joins nothing. A group inside a group is its own, and its bodies join each other alone.
 * They may be moved in any way that keeps their size: by layout, `Modifier.offset`, a scroll, a layer's translation; one
 * that a layer turns or scales stands by itself meanwhile. So does one that a clip parts from its neighbour, as the last row
 * a list shows from a body under the list; one that shows no slime (disabled, or a clean frame of success); and one that is
 * tuning in or out or sliding in its own slot.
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
    Box(modifier, propagateMinConstraints = true) {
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

    // The joins of the next tick, made off the frame's thread, one at a time.
    private val aheadTurn = Mutex()
    private val aheadJoin = FieldJoin()
    private val aheadOut = JoinedBody()

    /** What [frame] of [g] draws joined with the bodies of [parts], made off the frame's thread. */
    suspend fun joinedAhead(
        g: Instance,
        frame: BodyFrame,
        with: List<Instance>,
        parts: List<JoinPart>,
    ): BodyPaths? = aheadTurn.withLock { joinedPaths(aheadJoin, aheadOut, k, g, frame, with, parts) }

    fun add(member: MorphMember) {
        members += member
    }

    fun remove(member: MorphMember) {
        members -= member
        for (o in member.near.keys) {
            o.near.remove(member)
            o.stirred++
        }
        member.near.clear()
    }

    /**
     * After a layout moved [member]: a body whose place beside another changed draws again in this frame, and so does the
     * other. A scroll moves them all and changes nothing between them.
     */
    fun moved(member: MorphMember) {
        for (o in members) {
            if (o === member) continue
            val now = member.besides(o)
            if (now == member.near[o]) continue
            if (now == null) {
                member.near.remove(o)
                o.near.remove(member)
            } else {
                member.near[o] = now
                o.near[member] = now.back()
            }
            member.stirred++
            o.stirred++
        }
    }

    /** What [member] is drawn as changed in composition: the bodies beside it draw their side of it again. */
    fun changed(member: MorphMember) {
        for (o in member.near.keys) o.stirred++
    }

    /** The bodies [member] may join, where they stand now, each with its frame of this moment; none if it joins nothing. */
    fun beside(member: MorphMember): List<Beside> {
        if (member.near.isEmpty() || !member.joins()) return emptyList()
        return members.mapNotNull { o ->
            if (o === member || o !in member.near || !o.joins()) return@mapNotNull null
            val at = member.besides(o) ?: return@mapNotNull null
            val built = o.built() ?: return@mapNotNull null
            Beside(o, built.first, o.pick(built.first, built.second).frame, at.dx / o.density, at.dy / o.density)
        }
    }

    /** The bodies [member] may join at the next tick, [at], if they stay where they are; null if one of them is not at rest. */
    fun besideAt(
        member: MorphMember,
        at: Double,
    ): List<BesideNext>? {
        if (member.near.isEmpty() || !member.joins()) return emptyList()
        val out = ArrayList<BesideNext>()
        for (o in members) {
            if (o === member || o !in member.near || !o.joins()) continue
            val place = member.besides(o) ?: continue
            val g = o.built()?.first ?: continue
            out += BesideNext(g, o.next(at) ?: return null, place.dx / o.density, place.dy / o.density)
        }
        return out
    }

    /** How far past its slot, dp, a body can be felt by another: what [FieldJoin] looks over. */
    val reach: Double get() = 1.25 * k + 10

    /** How far past its own contour, dp, a joined body is drawn (`FieldJoin`'s cap). */
    val spill: Double get() = ceil(k / 4 + 2)
}

/** Where one body stands from another, px, and the size of its slot. */
internal data class BesideAt(
    val dx: Double,
    val dy: Double,
) {
    /** From the other one; not `-dx`, whose −0.0 is another place than 0.0 to a data class. */
    fun back() = BesideAt(0.0 - dx, 0.0 - dy)
}

/** A body beside another at a draw: its instance and frame, [dx] and [dy] dp from the other's origin. */
internal class Beside(
    val of: MorphMember,
    val g: Instance,
    val frame: BodyFrame,
    val dx: Double,
    val dy: Double,
)

/** A body beside another at the next tick: its frame is being built. */
internal class BesideNext(
    val g: Instance,
    val frame: Deferred<BodyFrame>,
    val dx: Double,
    val dy: Double,
)

/** What this makes, waited for; null if it was cancelled, its body having left the composition. */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun Deferred<BodyFrame>.orNull(): BodyFrame? {
    join()
    return if (getCompletionExceptionOrNull() == null) getCompleted() else null
}

/** What a join was made of: another frame, or another place, is another join. */
internal data class JoinPart(
    val frame: BodyFrame,
    val dx: Double,
    val dy: Double,
)

internal fun List<Beside>.parts(): List<JoinPart> = map { JoinPart(it.frame, it.dx, it.dy) }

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
) {
    var coords: LayoutCoordinates? = null

    /** A box [MorphGroup.reach] wider all round, which takes no room: how it is clipped is how the body's surroundings are. */
    var around: LayoutCoordinates? = null
    var density = 1f

    /** The drips' reach under the slot, dp. */
    var over = 0.0

    /** Counts what asks this body to draw again: a neighbour that moved, came, went or changed. Read by its draw. */
    var stirred by mutableIntStateOf(0)

    /** The bodies near enough to be felt, and where each stands from this one. */
    val near = LinkedHashMap<MorphMember, BesideAt>()

    /** Whether it shows slime that can join, now. */
    var joins: () -> Boolean = { false }

    /** The instance it has or takes in this frame; null while the browser still builds it. */
    var built: () -> Triple<Instance, FieldCache, *>? = { null }
    var pick: (Instance, FieldCache) -> BodyPick = { _, _ -> error("a member's surface sets it") }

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

    /** The frame it last drew from, of [g]: what it still shows while it stands off the screen. */
    fun lastPicked(g: Instance): BodyPick? = picked?.takeIf { pickedFor?.first() === g }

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
    private var pathsOf: BodyFrame? = null
    private var pathsWith: List<JoinPart>? = null
    private var paths: BodyPaths? = null

    /** What [frame] of [g] draws joined with [beside], or null where none of them changes it. Kept while they stand. */
    fun pathsWith(
        g: Instance,
        frame: BodyFrame,
        beside: List<Beside>,
        parts: List<JoinPart>,
    ): BodyPaths? {
        if (pathsOf !== frame || pathsWith != parts) {
            paths = joinedPaths(group.join, out, group.k, g, frame, beside.map { it.g }, parts)
            pathsOf = frame
            pathsWith = parts
        }
        return paths
    }

    /** Where [o] stands from this body, px, or null where they cannot join: too far, turned, or parted by a clip. */
    fun besides(o: MorphMember): BesideAt? {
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
        val r = (group.reach * density).toFloat()
        val mine = Rect(-r, -r, a.size.width + r, a.size.height + (over * density).toFloat() + r)
        val other = Rect(at.x, at.y, at.x + w, at.y + h + (o.over * density).toFloat())
        if (!mine.overlaps(other) || !sameClip(o)) return null
        return BesideAt(at.x.toDouble(), at.y.toDouble())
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
                    val p = measurable.measure(Constraints.fixed(c.maxWidth + 2 * r, c.maxHeight + 2 * r))
                    layout(c.maxWidth, c.maxHeight) { p.place(-r, -r) }
                }.onGloballyPositioned {
                    // Laid out after the body itself, whose neighbours were first found without knowing its clip.
                    if (around !== it) {
                        around = it
                        group.moved(this@MorphMember)
                    }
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

/** The paths [frame] of [g] draws joined with the bodies of [parts], whose instances are [with]; null: its own. */
internal fun joinedPaths(
    join: FieldJoin,
    out: JoinedBody,
    k: Double,
    g: Instance,
    frame: BodyFrame,
    with: List<Instance>,
    parts: List<JoinPart>,
): BodyPaths? {
    val bodies = ArrayList<JoinBody>(parts.size + 1)
    bodies += JoinBody(g, frame)
    for ((i, p) in parts.withIndex()) bodies += JoinBody(with[i], p.frame, p.dx, p.dy)
    if (!join.join(bodies, 0, k, out)) return null
    return BodyPaths(
        out.fill.toPath(),
        out.highlight.toPath(),
        frame.flowLines.toPath(evenOdd = false),
        out.outline.toPath(),
    )
}
