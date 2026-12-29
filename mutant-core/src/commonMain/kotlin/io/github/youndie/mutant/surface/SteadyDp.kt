package io.github.youndie.mutant.surface

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs

/**
 * B-293: lengths in dp that stay what they were while the page is scaled. A browser gives a page that is pinched or zoomed another density
 * and lays it out again, every length rounded to a whole pixel of it: a card of 300 dp is 300.2 there. Nothing was asked to change, and a
 * body made for another size is another body, its drips elsewhere. So under another density a length within a pixel of the one it had is
 * that one still.
 */
internal class SteadyDp {
    private var density = Float.NaN
    private var had = DoubleArray(0)

    /** [px] at [now] pixels a dp, in dp: kept from the density it was last measured anew at, where only that changed. */
    fun of(
        now: Float,
        vararg px: Float,
    ): DoubleArray {
        val dp = DoubleArray(px.size) { px[it] / now.toDouble() }
        if (now != density && sameButRounded(had, density, dp, now)) return had
        density = now
        had = dp
        return dp
    }
}

/** Whether [b], measured at [atB] pixels a dp, is [a] of [atA] but for the rounding of both to whole pixels. */
internal fun sameButRounded(
    a: DoubleArray,
    atA: Float,
    b: DoubleArray,
    atB: Float,
    more: Double = 0.0,
): Boolean {
    if (a.size != b.size || atA.isNaN()) return false
    val most = 1.0 / atA + 1.0 / atB + more
    return a.indices.all { abs(a[it] - b[it]) <= most }
}

/** [size] of a layout at [was] pixels a dp, or [now]'s if that is the same at [to] but for its rounding. */
internal fun rescaled(
    size: IntSize,
    was: Float,
    now: IntSize,
    to: Float,
): IntSize {
    val w = size.width / was * to
    val h = size.height / was * to
    val most = 1 + to / was
    return if (abs(w - now.width) <= most && abs(h - now.height) <= most) now else IntSize(w.toInt(), h.toInt())
}

/** As [rescaled], a place. */
internal fun rescaled(
    place: Offset,
    was: Float,
    now: Offset,
    to: Float,
): Offset {
    val there = place * (to / was)
    val most = 1 + to / was
    return if (abs(there.x - now.x) <= most && abs(there.y - now.y) <= most) now else there
}
