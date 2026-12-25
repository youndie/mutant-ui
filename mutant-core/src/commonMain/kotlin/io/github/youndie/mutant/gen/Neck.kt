package io.github.youndie.mutant.gen

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

/*
 * B-232: the life of a neck. Two bodies of a group catch when they come nearer than its radius k, and tear when they are
 * drawn further than 1.6 k apart; between the two a strand holds them. Everything here is a function of the gap between the
 * slots and of one number, the neck's life: 0 apart, 1 joined. Designed here, not by the design (research D15).
 */

/** One body's half of a strand: a capsule in dp from its slot's corner, thick at the root inside it, thin at its tip. */
internal data class NeckArm(
    val x0: Double,
    val y0: Double,
    val x1: Double,
    val y1: Double,
    val root: Double,
    val tip: Double,
    /** How far past the slot it goes. */
    val out: Double,
)

/** How two slots stand: the [gap] between them, dp, and where each is nearest to the other, from its own corner. */
internal class NeckPlace(
    val gap: Double,
    private val ax: Double,
    private val ay: Double,
    private val bx: Double,
    private val by: Double,
    /** The way from the first to the second, of length 1. */
    private val ux: Double,
    private val uy: Double,
    /** How far the two are out of each other: 0 where one's middle is in the other's, 1 from where their slots only touch. */
    val out: Double,
) {
    /** The two halves of the strand at [life] in a group of radius [k], the first body's and the second's; null: none shows. */
    fun arms(
        life: Double,
        k: Double,
    ): Pair<NeckArm, NeckArm>? {
        val thin = THIN * k
        val hidden = thin + ARM_BLEND + ARM_CLEAR
        if (life <= 0 || gap <= 1 - 2 * hidden) return null
        // Up to a half the two halves reach for each other, and from there they thicken.
        val reached = min(1.0, 2 * life)
        val thick = max(0.0, 2 * life - 1)
        // The wider the gap the thinner the strand: its area holds.
        val full = HELD * k * k / max(gap, k / 2)
        val root = thin + full * reached
        val tip = thin + (full - thin) * thick
        val from = -hidden - (root - thin)
        // Torn apart faster than it draws back, a strand is no longer than it was when it tore.
        val to = -hidden + (min(gap, TEAR * k) / 2 + hidden) * reached
        return NeckArm(ax + ux * from, ay + uy * from, ax + ux * to, ay + uy * to, root, tip, to + tip) to
            NeckArm(bx - ux * from, by - uy * from, bx - ux * to, by - uy * to, root, tip, to + tip)
    }

    companion object {
        /** At how many radii a joined pair tears. */
        const val TEAR = 1.6

        /** The radius a half has while it reaches, and at which a strand snaps, in radii of the group. */
        const val THIN = .1

        /** A strand's radius at a gap of k, in radii of the group. */
        const val HELD = .2

        /** The blend of a strand with the bodies, dp: a drip's. */
        const val ARM_BLEND = 4.0

        /** How much deeper than its blend an arm of life 0 lies, dp: the edge noise takes this much off a body at most. */
        private const val ARM_CLEAR = 2.0

        /** A slot's corner is taken at least this round, dp, so the way between two slots turns and does not jump. */
        private const val ROUND = 8.0

        /**
         * How a slot of [aw] × [ah] dp and corners [ar] stands to one of [bw] × [bh] and [br] that is [dx], [dy] dp from it.
         * Where they face each other the strand is at the middle of what faces; past that it is from corner to corner.
         */
        fun of(
            aw: Double,
            ah: Double,
            ar: Double,
            bw: Double,
            bh: Double,
            br: Double,
            dx: Double,
            dy: Double,
        ): NeckPlace {
            val ra = roundOf(aw, ah, ar)
            val rb = roundOf(bw, bh, br)
            val (px, qx) = nearest(ra, aw - ra, dx + rb, dx + bw - rb)
            val (py, qy) = nearest(ra, ah - ra, dy + rb, dy + bh - rb)
            val d = jsHypot(qx - px, qy - py)
            // One inside the other: they are one shape, and there is no way between them.
            if (d < 1e-6) return NeckPlace(-ra - rb, px, py, qx - dx, qy - dy, 1.0, 0.0, 0.0)
            val ux = (qx - px) / d
            val uy = (qy - py) / d
            val out = min(1.0, d / (ra + rb))
            return NeckPlace(d - ra - rb, px + ux * ra, py + uy * ra, qx - dx - ux * rb, qy - dy - uy * rb, ux, uy, out)
        }

        /** How far in from the sides of a slot of [w] × [h] dp and corners [r] its strands start from. */
        fun roundOf(
            w: Double,
            h: Double,
            r: Double,
        ): Double = min(max(r, ROUND), min(w, h) / 2)

        /** The two nearest points of [a0]…[a1] and [b0]…[b1]; where they overlap, the middle of that twice. */
        private fun nearest(
            a0: Double,
            a1: Double,
            b0: Double,
            b1: Double,
        ): Pair<Double, Double> =
            when {
                b0 > a1 -> a1 to b0
                a0 > b1 -> a0 to b1
                else -> ((max(a0, b0) + min(a1, b1)) / 2).let { it to it }
            }
    }
}

/**
 * The life of one pair's neck on the screen's clock. A change starts from the life shown, so a reversal goes on from the
 * picture (B-171), and everything after it follows from the time since: no step depends on the one before.
 */
internal class NeckLife(
    /** Whether the pair holds together, or is on its way to. */
    joined: Boolean,
) {
    var joined: Boolean = joined
        private set
    private var from = 0.0
    private var since = Double.NEGATIVE_INFINITY

    /** The progress of the last change at [now], 1 when it is done. */
    private fun progress(
        now: Double,
        steps: (elapsed: Double, duration: Double) -> Double,
    ): Double = if (since == Double.NEGATIVE_INFINITY) 1.0 else steps(now - since, if (joined) CATCH_MS else TEAR_MS)

    fun runs(
        now: Double,
        steps: (elapsed: Double, duration: Double) -> Double,
    ): Boolean = progress(now, steps) < 1

    /** 0 apart, 1 joined. */
    fun at(
        now: Double,
        steps: (elapsed: Double, duration: Double) -> Double,
    ): Double {
        val p = progress(now, steps)
        if (p >= 1) return if (joined) 1.0 else 0.0
        if (joined) return from + (1 - from) * (1 - (1 - p) * (1 - p))
        // Drawn back into the bodies, and once out again, a little.
        if (p < BACK) return from * (1 - p / BACK) * (1 - p / BACK)
        return from * REBOUND * jsSin(PI * (p - BACK) / (1 - BACK))
    }

    /** Joins or parts as [gap] says in a group of radius [k]; true if that changed anything. With [atOnce] it is done with it. */
    fun follow(
        gap: Double,
        k: Double,
        now: Double,
        atOnce: Boolean,
        steps: (elapsed: Double, duration: Double) -> Double,
    ): Boolean {
        val to = if (joined) gap < NeckPlace.TEAR * k else gap < k
        if (to == joined) {
            if (atOnce) land()
            return false
        }
        from = at(now, steps)
        joined = to
        since = if (atOnce) Double.NEGATIVE_INFINITY else now
        return true
    }

    /** Tears at [now] whatever the gap: one of the two has no slime to be joined by. */
    fun tear(
        now: Double,
        atOnce: Boolean,
        steps: (elapsed: Double, duration: Double) -> Double,
    ): Boolean = follow(Double.POSITIVE_INFINITY, 1.0, now, atOnce, steps)

    /** The two hold together, whatever held them until now. */
    fun hold() {
        joined = true
        land()
    }

    /** The last change is done with, as the pause ends every transition (D7). */
    fun land() {
        since = Double.NEGATIVE_INFINITY
    }

    companion object {
        const val CATCH_MS = 200.0

        /** The brief's longest disturbance. */
        const val TEAR_MS = 240.0

        /** The part of a tear its ends take to draw back in; the rest is the one overshoot. */
        private const val BACK = .7

        /** The overshoot, in lives. */
        private const val REBOUND = .22
    }
}
