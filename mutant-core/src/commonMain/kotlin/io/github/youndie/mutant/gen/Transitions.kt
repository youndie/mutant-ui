package io.github.youndie.mutant.gen

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/*
 * The geometry drawn outside the resting frame (B-04): the corruption blocks of an error (`errBlocks`),
 * the front of a new colour pouring down (`pourPath`) and the venom that moves a selection
 * (`venomShapes`). Ported 1:1 like the rest of the generator; the JS returns SVG fragments, the port the
 * shapes in them.
 */

/** The colours of a corruption block, by the theme's role. */
internal enum class ErrorBlockColor { Danger, Ink, Background }

/** One corruption block of an error, in scene coordinates. */
internal class ErrorBlock(
    val x: Double,
    val y: Double,
    val size: Double,
    val color: ErrorBlockColor,
)

/** `errBlocks`: fourteen 4 or 8 dp blocks along the body's perimeter. */
internal fun MutantGenerator.errorBlocks(g: Instance): List<ErrorBlock> = errorBlocks(g.slot, g.seed)

/** [errorBlocks] from the slot and the instance's seed alone, which is all they read: B-177's stand-in draws them. */
internal fun MutantGenerator.errorBlocks(
    el: Slot,
    seed: String,
): List<ErrorBlock> {
    val w = el.w
    val h = el.h
    val rnd = Mulberry32(seed, "err")
    val out = ArrayList<ErrorBlock>()
    for (i in 0 until 14) {
        val bs = if (rnd.next() < .4) 8.0 else 4.0
        val side = floor(rnd.next() * 4).toInt()
        val u = rnd.next()
        val x =
            if (side < 2) {
                jsRound(u * (w - bs) / 4) * 4
            } else if (side == 2) {
                0.0
            } else {
                w - bs
            }
        val y =
            if (side == 0) {
                0.0
            } else if (side == 1) {
                h - bs
            } else {
                jsRound(u * (h - bs) / 4) * 4
            }
        val c = rnd.next()
        val color =
            when {
                c < .45 -> ErrorBlockColor.Danger
                c < .75 -> ErrorBlockColor.Ink
                else -> ErrorBlockColor.Background
            }
        out += ErrorBlock(el.ox + x, el.oy + y, bs, color)
    }
    return out
}

/**
 * The front of a pour at progress p: a polyline from left to right, in tenths of a dp as the JS rounds
 * it, then down to [bottom] and back to [left]. The JS writes [bottom] and [left] unrounded.
 */
internal class PourFront(
    /** `x, y` pairs in tenths. */
    val points: IntArray,
    val rightTenths: Int,
    val bottom: Double,
    val left: Double,
)

/** `pourPath`: the front of a new colour running down from the top at p = 0…1, its drips running ahead. */
internal fun MutantGenerator.pourFront(
    g: Instance,
    p: Double,
): PourFront {
    val el = g.slot
    val ox = el.ox
    val oy = el.oy
    val w = el.w
    val h = el.h
    val rnd = Mulberry32(g.seed, "pour")
    val n = max(2.0, jsRound(w / 13)).toInt()
    val f =
        Array(n) {
            doubleArrayOf(
                rnd.next() * w,
                1.6 + 3.2 * rnd.next(),
                (5 + 16 * rnd.next()) * max(.5, min(1.0, h / 40)),
                .6 + .8 * rnd.next(),
            )
        }
    val bot = oy + h + el.over + 34
    val base = oy - 10 + p * (bot - oy + 12)
    val st = if (w > 120) 2.0 else 1.0
    val pts = ArrayList<Int>()
    var x = -12.0
    while (x <= w + 12) {
        var y = base + 1.6 * jsSin(x * .21 + p * 9)
        for (q in f) {
            val u = (x - q[0]) / q[1]
            if (u > -3 && u < 3) y += q[2] * min(1.0, p * 2.4 * q[3]) * exp(-u * u)
        }
        pts += GenPath.toTenths(ox + x)
        pts += GenPath.toTenths(min(bot, y))
        x += st
    }
    return PourFront(pts.toIntArray(), GenPath.toTenths(ox + w + 12), bot, ox - 12)
}

/** Where a selection came from and where it was clicked, relative to the new slot (`fx`). */
internal class VenomFrom(
    /** The old position minus the new one. */
    val dx: Double,
    val dy: Double,
    /** The click point from the centre of the new slot. */
    val px: Double = 0.0,
    val py: Double = 0.0,
)

/** One fat shape of the venom: the fat tentacle, its tail, or one of the two masses. */
internal sealed class VenomPart {
    internal class Stroke(
        val path: GenPath,
    ) : VenomPart()

    internal class Circle(
        val cx: Double,
        val cy: Double,
        val r: Double,
    ) : VenomPart()

    internal class Rect(
        val x: Double,
        val y: Double,
        val width: Double,
        val height: Double,
        val radius: Double,
    ) : VenomPart()
}

/**
 * The venom at one moment: [fat] — the fat tentacle and both masses, whose joins are softened by a blur
 * and an alpha threshold (`SF`); [thin] — the thin tentacles and spikes, left sharp (`S`); [full] — the new
 * pill is whole; [vertical] — the move is vertical.
 */
internal class VenomShapes(
    val fat: List<VenomPart>,
    val thin: List<GenPath>,
    val full: Boolean,
    val vertical: Boolean,
)

/**
 * `venomShapes`: the selection's move at p = 0…1 for the new slot [ox], [oy], [w], [h], [r] and [key].
 * Tentacles shoot from the old pill (one fat one to the click), the mass flows along them, the old pill
 * shrinks and the new one grows from where the fat one caught; at the end they let go and retract.
 *
 * [over] is a departure (B-246): the share of the run over which a lash that has caught swells into its neck and the new
 * mass, over which what is left of the old pill is drawn into the tail that leaves it, and over which the neck's flare at
 * the new pill goes once that is full. At 0, the engine's own, each is done at once. Outside these the shapes are the
 * engine's whatever it is.
 */
internal fun MutantGenerator.venomShapes(
    ox: Double,
    oy: Double,
    w: Double,
    h: Double,
    r: Double,
    key: String,
    from: VenomFrom,
    p: Double,
    over: Double = 0.0,
): VenomShapes {
    val cx = ox + w / 2
    val cy = oy + h / 2
    val eo = { v: Double -> 1 - (1 - clamp01(v)).pow(2) }
    val ei = { v: Double -> clamp01(v) * clamp01(v) }
    val mx = -from.dx
    val my = -from.dy
    val vert = abs(my) >= abs(mx)
    val sg = if ((if (vert) my else mx) < 0) -1.0 else 1.0
    val ax = if (vert) 0.0 else sg
    val ay = if (vert) sg else 0.0
    val ha = (if (vert) h else w) / 2
    val hp = (if (vert) w else h) / 2
    val d0 = abs(if (vert) my else mx).let { if (it == 0.0) 1.0 else it }
    val ex = cx + from.dx + ax * ha
    val ey = cy + from.dy + ay * ha
    val pt = { s: Double, c: Double -> doubleArrayOf(ex + ax * s + abs(ay) * c, ey + ay * s + abs(ax) * c) }
    val rnd = Mulberry32("$cassette/$key", "venom")
    val gap = max(0.0, d0 - 2 * ha)
    val lerp = { a: Double, b: Double, t: Double -> a + (b - a) * t }
    val kd = 1 - max(5.0, ha * (if (vert) .24 else .5)) / (2 * ha)
    var pd = .8
    var lo = .15
    for (i in 0 until 12) {
        val mid = (lo + pd) / 2
        if (smoothstep(.15, .8, mid) < kd) lo = mid else pd = mid
    }
    val k = smoothstep(.15, .8, p)
    val full = p >= .8
    val n = if (vert) max(3.0, min(6.0, jsRound(hp / 18))).toInt() else 3
    val lead = floor(rnd.next() * n).toInt()
    val rr = min(r, hp)
    val hs = 1 - (if (vert) .8 else .45) * k * k
    // How much of a change that began at [since] is done.
    val done = { since: Double -> if (over > 0 && p < since + over) smoothstep(0.0, 1.0, (p - since) / over) else 1.0 }
    val gone = if (p < pd) 0.0 else done(pd)
    val filled = if (full) done(.8) else 0.0
    // The tail's round end, which the old mass is drawn into: where it begins, its middle across the move, its radius.
    var tail: DoubleArray? = null
    val fat = ArrayList<VenomPart>()
    val thin = ArrayList<GenPath>()
    val km = if (vert) min(hp * .6, 30.0) else 8.0
    val kc = max(-hp + km, min(hp - km, if (vert) from.px else from.py))
    val ks = max(gap + ha * .5, min(gap + 1.5 * ha, gap + ha + sg * (if (vert) from.py else from.px)))
    for (i in 0 until n + 3) {
        val jit = rnd.next()
        val q = rnd.next()
        val r1 = rnd.next()
        val r2 = rnd.next()
        val r3 = rnd.next()
        val r4 = rnd.next()
        val isFat = i == lead
        val spike = i >= n
        val straight = vert && !isFat && !spike && (i == (lead + 1) % n || i == (lead + 2) % n)
        val b =
            if (isFat) {
                min(if (vert) 11 + 5 * q else hp * .45, ha * .8)
            } else if (spike) {
                1.6 + 1.2 * q
            } else {
                1.8 +
                    2.2 * q * q
            }
        val slot = if (spike) -1 + 2 * jit else -1 + 2 * (i + .5 + (jit - .5) * .7) / n
        val cr0 = slot * max(0.0, hp - rr - b)
        val cr = if (isFat) lerp(cr0, kc, .6) else cr0
        val ct =
            if (isFat) {
                kc
            } else if (straight || spike) {
                cr * .92
            } else {
                max(-hp + 8, min(hp - 8, lerp(cr, kc, .45) + (r1 - .5) * hp * .7))
            }
        val st = if (isFat) ks else gap + ha * (.7 + .6 * r2)
        val dl = if (isFat) 0.0 else .03 + .14 * r3
        val pa = if (spike) 9.0 else dl + (if (isFat) .2 else .16 + .1 * r4)
        if (p <= dl) continue
        val sw =
            if (straight) {
                0.0
            } else {
                (if (r1 < .5) -1.0 else 1.0) * (if (spike) 3.0 else 5 + 10 * r4) *
                    (if (vert) 1.0 else .5)
            }
        val ph = r2 * 6.28
        val on = p >= pa
        val caught = if (on) done(pa) else 0.0
        val hu =
            if (spike) {
                (.3 + .3 * r4) * eo((p - dl) / .12) * (1 - ei((p - dl - .16) / .22))
            } else if (on) {
                1.0
            } else {
                eo((p - dl) / (pa - dl))
            }
        val tu = if (spike) 0.0 else clamp01((p - pd) / ((if (isFat) .96 else min(.96, pd + .12)) - pd))
        var mass: DoubleArray? = null // e, ah, ch, sc, cc
        if (isFat && on && !full) {
            val e = smoothstep(0.0, 1.0, (p - pa) / (.8 - pa))
            val ah = lerp(min(ha, b * .9), ha, e)
            val ch = lerp(min(hp, b * 1.3), hp, e)
            mass =
                doubleArrayOf(
                    e,
                    ah,
                    ch,
                    max(gap + ah, min(gap + 2 * ha - ah, lerp(st, gap + ha, e))),
                    max(-hp + ch, min(hp - ch, lerp(ct, 0.0, smoothstep(.35, 1.0, e)))),
                )
        }
        // The full pill's edge, which the neck's flare narrows from.
        val met = if (isFat && on && full && filled < 1) doubleArrayOf(1.0, ha, hp, gap + ha, 0.0) else mass
        if (hu - tu > .04) {
            val th = if (on) 1 + (if (isFat) .3 else .9) * jsSin(PI * clamp01((p - pa) / max(.05, pd - pa))) else 1.0
            val count = if (isFat) 32 else 8
            val nEdge = if (met != null) met[3] - met[1] else st
            val rf = if (isFat && on) min(26.0, min(ha * 1.3, nEdge * .6)) else 0.0
            val arc = {
                d: Double,
                rad: Double,
                ->
                rad - sqrt(max(0.0, rad * rad - (rad - max(0.0, min(rad, d))).pow(2)))
            }
            val extO = 2 * ha * (1 - k)
            val rfO = min(rf, extO * .8)
            var cA = 0.0
            var cZ = 0.0
            val rT = if (isFat && tu > 0) b * th * (.94 - .35 * tu) / 2 else 0.0
            val tq = min(hu, tu + rT / (st + 3))
            val starts = lerp(-TAIL_IN, st, tq) - rT
            val c = ArrayList<DoubleArray>()
            val wd = ArrayList<Double>()
            for (j in 0..count) {
                val v = j.toDouble() / count
                val u = tq + (hu - tq) * v
                val sj = lerp(-TAIL_IN, st, u)
                val cj =
                    lerp(cr * hs, ct, if (isFat) smoothstep(0.0, 1.0, u) else u) +
                        sw * jsSin(PI * u).pow(2) * (1 + .5 * jsSin(2 * PI * u + ph))
                val lash = { .1 + 1.9 * (1 - v).pow(2) }
                val neck = {
                    if (isFat) {
                        .75 + 1.6 * (1 - k) * (1 - v).pow(1.5) + 1.6 * v.pow(1.5)
                    } else {
                        .4 + 1.8 * abs(2 * v - 1).pow(3)
                    }
                }
                val torn = {
                    (if (isFat) .75 - .35 * tu + .19 * (1 - v) else .4 + 1.2 * (1 - tu) * (1 - v)) + 1.6 * v.pow(1.5)
                }
                val within = { width: Double ->
                    val w1 = min(width, max(.6, gap + 2 * ha - 1 - sj))
                    if (isFat) min(w1, max(b * .5, 2 * (hp - abs(cj) - 1))) else w1
                }
                var wj =
                    within(
                        b * th *
                            (
                                if (!on) {
                                    lash()
                                } else if (tu == 0.0) {
                                    neck()
                                } else if (gone < 1) {
                                    lerp(neck(), torn(), gone)
                                } else {
                                    torn()
                                }
                            ),
                    )
                if (rf > 1.5) {
                    if (met != null) {
                        val flare = min(wj + 2 * arc(nEdge - sj, rf), max(wj, 2 * (met[2] - abs(cj - met[4]) - .5)))
                        wj = if (full) lerp(flare, wj, filled) else flare
                    }
                    if (tu == 0.0 && p < pd) {
                        wj = min(wj + 2 * arc(sj, rfO), max(wj, 2 * (hp * hs - abs(cj) - .5)))
                    } else if (gone < 1) {
                        val foot = min(wj + 2 * arc(sj - starts - TAIL_IN, rfO), max(wj, 2 * (hp * hs - abs(cj) - .5)))
                        wj = lerp(foot, wj, gone)
                    }
                    if (sj > nEdge) wj = min(wj, max(.6, gap + 2 * ha - 1 - sj))
                }
                if (on && caught < 1) wj = lerp(within(b * th * lash()), wj, caught)
                if (j == 0) cA = cj
                cZ = cj
                c += pt(sj, cj)
                wd += wj
            }
            if (tu == 0.0) {
                c.add(0, pt(-max(1.0, min(12.0, extO - 1)), cA))
                wd.add(0, wd[0])
            }
            if (isFat && on) {
                val end = min(gap + 2 * ha - 3, max(st + min(8.0, ha * .5), nEdge + 4))
                c += pt(if (caught < 1) lerp(st, end, caught) else end, cZ)
                wd += wd[wd.size - 1]
            }
            val stroke = taperPath(c, wd)
            if (isFat) fat += VenomPart.Stroke(stroke) else thin += stroke
            if (rT > 1) fat += VenomPart.Circle(c[0][0], c[0][1], min(rT, wd[1] / 2))
            if (isFat) tail = doubleArrayOf(starts, cA, rT)
        }
        if (mass != null && caught < 1) {
            // It swells from the lash's tip.
            mass[1] *= caught
            mass[2] *= caught
            mass[3] = lerp(st, mass[3], caught)
            mass[4] = lerp(ct, mass[4], caught)
        }
        if (mass != null && caught > 0) {
            val a = pt(mass[3] - mass[1], mass[4] - mass[2])
            val bq = pt(mass[3] + mass[1], mass[4] + mass[2])
            val w0 = abs(a[0] - bq[0])
            val h0 = abs(a[1] - bq[1])
            val rx =
                min(
                    lerp(min(mass[1], mass[2]), min(r, min(ha, hp)), smoothstep(.65, 1.0, mass[0])),
                    min(
                        w0 / 2,
                        h0 / 2,
                    ),
                )
            fat += VenomPart.Rect(min(a[0], bq[0]), min(a[1], bq[1]), w0, h0, rx)
        }
    }
    val ext = 2 * ha * (1 - k)
    if (p < pd) {
        val a = pt(-ext, -hp * hs)
        val bq = pt(0.0, hp * hs)
        val w0 = abs(a[0] - bq[0])
        val h0 = abs(a[1] - bq[1])
        fat += VenomPart.Rect(min(a[0], bq[0]), min(a[1], bq[1]), w0, h0, min(r, min(w0 / 2, h0 / 2)))
    } else if (gone < 1) {
        // What is left of the old pill goes with the tail, which began [TAIL_IN] inside it, and into its round end.
        val (s, c, round) = tail ?: doubleArrayOf(-TAIL_IN, 0.0, 0.0)
        val edge = s + lerp(TAIL_IN, 2 * round, gone)
        val a = pt(edge - lerp(ext, 2 * round, gone), lerp(-hp * hs, c - round, gone))
        val bq = pt(edge, lerp(hp * hs, c + round, gone))
        val w0 = abs(a[0] - bq[0])
        val h0 = abs(a[1] - bq[1])
        fat += VenomPart.Rect(min(a[0], bq[0]), min(a[1], bq[1]), w0, h0, min(r, min(w0 / 2, h0 / 2)))
    }
    return VenomShapes(fat, thin, full, vert)
}

/** How far inside the old pill a tentacle begins, dp (`venomShapes`). */
private const val TAIL_IN = 3.0

/** `taper` over a list of axis points, as one [GenPath]. */
internal fun taperPath(
    points: List<DoubleArray>,
    widths: List<Double>,
): GenPath {
    val builder = GenPathBuilder()
    taperInto(
        builder,
        DoubleArray(points.size) { points[it][0] },
        DoubleArray(points.size) { points[it][1] },
        widths.toDoubleArray(),
    )
    return builder.build()
}
