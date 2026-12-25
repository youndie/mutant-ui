package io.github.youndie.mutant.surface

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize

/**
 * Where a body stands against the screen (B-87): [SHOWN] when its box, [OFF_SCREEN_REACH] wider all round, meets every
 * box it is laid out in — each layout and layout modifier up to the window; [OFF_WINDOW] when it misses the window
 * itself; [OFF_BOX] when it misses only a box inside it and that box clips it away. A box that clips nothing hides
 * nothing: an `offset` lays its content out past itself (B-237, B-255). [flips] counts the changes [place] saw, and
 * invalidates the body's drawing. [window] is the window's own size (B-262), or zero where only its root is known.
 */
@androidx.compose.runtime.Stable
internal class BodyView(
    private val window: () -> IntSize = { IntSize.Zero },
) {
    var flips by mutableIntStateOf(0)
        private set
    private var where = SHOWN

    /** After a layout: a change of where the body stands asks for its drawing again. */
    fun place(
        at: androidx.compose.ui.layout.LayoutCoordinates,
        reach: Float,
    ) {
        val now = at.standing(reach, window)
        // B-86: scrolled past the part of a tall body its image covers, the body draws again, as vectors until the next
        // tick's image covers where it now stands.
        val uncovered = drawn?.let { !it.covers(shownOf(at)) } ?: false
        if (now != where || uncovered) {
            where = now
            drawn = null
            flips++
        }
    }

    /** The image the body last drew, or null when it drew vectors (B-86). */
    var drawn: RasterisedBody? = null

    /** At a draw: where the body stands now, read from where it was last laid out. */
    fun whereNow(
        at: androidx.compose.ui.layout.LayoutCoordinates?,
        reach: Float,
    ): Int = (if (at == null || !at.isAttached) SHOWN else at.standing(reach, window)).also { where = it }

    /**
     * [windowIn], for the image of a tall body. A draw that asks is not drawn again as the window's size changes: the next
     * tick's image goes by the new one.
     */
    fun shownOf(at: LayoutCoordinates): Rect? = windowIn(at, Snapshot.withoutReadObservation { window() })
}

/**
 * The window's bounds in [at]'s own pixels (B-86): what of a box can show, whatever the boxes between clip. Null when
 * the box is no longer attached.
 */
internal fun windowIn(
    at: LayoutCoordinates,
    window: IntSize = IntSize.Zero,
): Rect? {
    if (!at.isAttached) return null
    var root = at
    while (true) root = root.parentCoordinates ?: break
    val all = root.windowRound(window)
    val corners =
        listOf(all.topLeft, all.topRight, all.bottomLeft, all.bottomRight).map { at.localPositionOf(root, it) }
    return Rect(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y })
}

/**
 * This root and the window round it, in the root's pixels. A root is as large as what is laid out in it, so one with a
 * small body alone in it is smaller than its window (B-262).
 */
private fun LayoutCoordinates.windowRound(window: IntSize): Rect {
    val at = localToWindow(Offset.Zero)
    return Rect(
        minOf(0f, -at.x),
        minOf(0f, -at.y),
        maxOf(size.width.toFloat(), window.width - at.x),
        maxOf(size.height.toFloat(), window.height - at.y),
    )
}

/**
 * What a tall body rasterises ahead (B-86): the window, half its height and half its width more on each side, in the
 * surface's pixels, so a tick's image still covers the screen after a scroll of half a window.
 */
internal fun bandAround(window: Rect): Rect =
    Rect(
        window.left - window.width * BAND_SPARE,
        window.top - window.height * BAND_SPARE,
        window.right + window.width * BAND_SPARE,
        window.bottom + window.height * BAND_SPARE,
    )

/** How much of the window, on each side, a tall body's image covers past it (B-86). */
private const val BAND_SPARE = .5f

internal const val SHOWN = 0
internal const val OFF_BOX = 1
internal const val OFF_WINDOW = 2

/**
 * Where this box, [reach] wider all round, stands against each box it is laid out in, up to the window. The [window] is asked
 * its size only by a box that misses the root.
 */
internal fun LayoutCoordinates.standing(
    reach: Float,
    window: () -> IntSize = { IntSize.Zero },
): Int {
    var c = this
    var a = Offset(-reach, -reach)
    var b = Offset(size.width + reach, size.height + reach)
    var away = false
    while (true) {
        val p = c.parentCoordinates ?: return if (away) OFF_BOX else SHOWN
        a = p.localPositionOf(c, a)
        b = p.localPositionOf(c, b)
        val w = p.size.width + reach
        val h = p.size.height + reach
        val outside =
            maxOf(a.x, b.x) < -reach || maxOf(a.y, b.y) < -reach || minOf(a.x, b.x) > w || minOf(a.y, b.y) > h
        if (outside && p.parentCoordinates == null &&
            !p.windowRound(window()).meets(a, b)
        ) {
            return OFF_WINDOW
        }
        away = away || (outside && p.clipsAway(this))
        c = p
    }
}

/** Whether the box between the corners [a] and [b], in any order, has something in this one. */
private fun Rect.meets(
    a: Offset,
    b: Offset,
): Boolean = maxOf(a.x, b.x) >= left && maxOf(a.y, b.y) >= top && minOf(a.x, b.x) <= right && minOf(a.y, b.y) <= bottom

/**
 * Whether it is this box that clips all of [body] away: something of it is left inside the box and nothing past it. A box
 * the body only stands near, its drips in reach, may hide it too, and is not the one it missed (B-255).
 */
private fun LayoutCoordinates.clipsAway(body: LayoutCoordinates): Boolean {
    val around = parentCoordinates ?: return false
    return around.localBoundingBoxOf(body).isEmpty && !localBoundingBoxOf(body).isEmpty
}
