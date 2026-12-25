package io.github.youndie.mutant.continuity

import kotlin.math.ceil

/** What was wrong in one take of a movement, and how much it moved at most. */
internal class Watched(
    val wrong: List<String>,
    val frames: Int,
    val moving: Int,
    val summary: String,
)

/**
 * Films [m] and holds every frame to B-228's rules: a body's time only goes on; no frame stands out from two that are
 * alike; no edge moves, and no ink comes or goes, further than the movement's own pace carries it.
 */
internal fun watch(
    m: Movement,
    take: Take,
): Watched {
    val eye = Eye(m.tall)
    val wrong = ArrayList<String>()
    var before: Shot? = null
    var last: Shot? = null
    var moving = 0
    var between = 0
    var going = 0
    var frames = 0
    var most = 0
    val turnMs = if (take.turnAt >= 0) take.turnAt * 1000.0 / take.hz else null
    film(m, take) { now ->
        frames++
        if (!now.ticked) between++
        for (b in now.back) wrong += "${at(now)}: goes back, $b"
        val a = last
        if (a != null && !now.px.contentEquals(a.px)) {
            moving++
            if (!now.ticked) going++
            // A window of its own draws a tick a frame after the clock has it.
            val ticked = now.ticked || a.ticked
            val allowed = m.allowed(now.moved, ticked)
            val cuts = m.cuts.filter { it.covers(a.ms, now.ms, turnMs) }
            val cut = cuts.maxOfOrNull { it.upTo } ?: 0
            eye.look(a.px, now.px)
            val leap = eye.leap(a.px, now.px, m.heat, allowed, drops = m.drops && ticked)
            if (leap.side > maxOf(allowed, cut)) wrong += "${at(now)}: leaps $leap, $allowed allowed"
            if (cut == 0) most = maxOf(most, leap.side - ceil(m.pace * now.moved).toInt())
            val stray = maxOf(allowed, cut, STRAY)
            val came = eye.nowhere(a.px, now.px, stray)
            if (came.side > stray) wrong += "${at(now)}: ink from nowhere, $came from any"
            val went = eye.nowhere(now.px, a.px, stray)
            if (went.side > stray) wrong += "${at(now)}: ink gone at once, $went from any"
            before?.let {
                val flick = eye.flick(it.px, a.px, now.px)
                val may = maxOf(allowed, cuts.filter { c -> c.flicks }.maxOfOrNull { c -> c.upTo } ?: 0)
                if (flick.side > may) wrong += "${at(a)}: flicks for a frame, $flick"
            }
        }
        before = a
        last = now
    }
    // A movement that goes on along a curve is seen going: a press that missed its target would hold every rule.
    // A turn may come before anything shows, and a long frame may end what a finger does.
    val goes = m.pace > 0 && take.longAt < 0 && take.turnAt < 0
    if (goes &&
        going < between * MOVING_LEAST * m.goes / m.ms
    ) {
        wrong += "only $going of $between frames between ticks changed"
    }
    if (take.turnAt < 0 && moving == 0) wrong += "nothing changed"
    return Watched(wrong, frames, moving, "$moving of $frames frames changed, past its pace by $most at most")
}

/** How far off a body the boil sets ink by itself, px: a drop fallen from its drip, a dead pixel, a bar's echo. */
private const val STRAY = 28

/**
 * The least share of the frames that change while a movement on a curve goes on; it rests a while at its end. A frame with a
 * tick in it is not counted: the boil changes it, moving or not (B-253).
 */
private const val MOVING_LEAST = .3

private fun at(s: Shot) = "${s.ms.toInt()} ms"
