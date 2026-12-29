package io.github.youndie.mutant.surface

import io.github.youndie.mutant.gen.DistanceField
import io.github.youndie.mutant.gen.GenPath
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The highlight's iso-line, as `frame` marches it. */
internal const val HIGHLIGHT_ISO: Float = -3.4f

/**
 * B-130: [field] as the body shader reads it, an `RGB_565` texture, two bytes a node (B-134: Skiko in the browser
 * hands Skia a byte a call; its `R8G8_UNORM` makes no image): a 16-bit word, little-endian, red its top five bits, green
 * the next six, blue the low five. The word holds the value in its top 14 bits over ±32, and in the low two whether the
 * node is within reach of a crossing of the contour (1: two cells, for the outline) and of the highlight (2: one cell), so
 * a pixel far from both reads one texel.
 */
internal fun fieldTexels(field: DistanceField): ByteArray = isoTexels(field.values, field.nx, field.ny)

/**
 * [v] at [nx] × [ny] nodes as [fieldTexels] packs a field; marked round the [contour]'s line, round the [highlight]'s, or both. With
 * [past], the second mark is where the contour's line is near a node above 0 there: its ink may end (B-234).
 */
internal fun isoTexels(
    v: FloatArray,
    nx: Int,
    ny: Int,
    contour: Boolean = true,
    highlight: Boolean = true,
    past: FloatArray? = null,
): ByteArray {
    val near = IntArray(nx * ny)
    // The lines are looked for in the values as the texture holds them: a node within half a step of a line is on another side there than
    // here, and a pixel far from every mark takes its side from one node (B-234).
    val steps = IntArray(nx * ny)
    for (k in steps.indices) {
        val x = v[k]
        // Nothing here is below 0, so half more and cut is the rounding, without what `roundToInt` asks first.
        steps[k] =
            if (x <= -32f) {
                0
            } else if (x >= 32f) {
                FIELD_STEPS.toInt()
            } else {
                ((x + 32f) / 64f * FIELD_STEPS + .5f).toInt()
            }
    }

    fun mark(
        iso: Float,
        reach: Int,
        bit: Int,
        ends: FloatArray? = null,
    ) {
        // No line lies on a step: below it is up to this one.
        val under = floor((iso + 32f) / 64f * FIELD_STEPS).toInt()
        for (j in 0 until ny - 1) {
            var o = j * nx
            // The cell's left side is the right one of the cell before it.
            var above = steps[o] <= under
            var below = steps[o + nx] <= under
            for (i in 0 until nx - 1) {
                val aboveNext = steps[o + 1] <= under
                val belowNext = steps[o + nx + 1] <= under
                val same = above == below && above == aboveNext && above == belowNext
                above = aboveNext
                below = belowNext
                val o0 = o++
                if (same) continue
                if (ends != null && ends[o0] <= 0 && ends[o0 + 1] <= 0 && ends[o0 + nx] <= 0 &&
                    ends[o0 + nx + 1] <= 0
                ) {
                    continue
                }
                for (jj in max(0, j - reach)..min(ny - 1, j + 1 + reach)) {
                    for (ii in max(0, i - reach)..min(nx - 1, i + 1 + reach)) {
                        near[jj * nx + ii] =
                            near[jj * nx + ii] or bit
                    }
                }
            }
        }
    }
    if (contour) mark(0f, 2, 1)
    if (highlight) mark(HIGHLIGHT_ISO, 1, 2)
    if (past != null) mark(0f, 2, 2, past)
    val bytes = ByteArray(nx * ny * 2)
    for (k in 0 until nx * ny) {
        val u = steps[k] shl 2 or near[k]
        bytes[2 * k] = (u and 255).toByte()
        bytes[2 * k + 1] = (u shr 8).toByte()
    }
    return bytes
}

/**
 * B-131: a body's flow lines for its shader, their segments sorted into bins of [FLOW_BIN_DP] over the lines' box, so a
 * pixel reads its own bin's few. [bins], an opaque RGBA texture, a texel a bin, the data in red, green and blue (the first
 * entry in two bytes; the entry count plus 32 · (winding + 4) at the bin's centre, by the non-zero rule as the paths fill
 * the lines). B-134: [entries] and [segs] are 16-bit words in `RGB_565` texels (as the field's), [FLOW_W] a row:
 * [entries], a word an entry, the segment it names; [segs], four words a segment, each segment once (its two ends in the
 * order the path runs, [FLOW_SCALE] to the dp from the box's origin). A segment is no longer copied into every bin it
 * reaches: a card's 28 kB a tick were mostly that.
 */
internal class FlowBins(
    val bins: ByteArray,
    val binsW: Int,
    val binsH: Int,
    val entries: Words,
    val segs: Words,
    val originX: Float,
    val originY: Float,
)

/** 16-bit words as `RGB_565` texels, [FLOW_W] a row, a row only as wide as it needs where there is one. */
internal class Words(
    val bytes: ByteArray,
    val w: Int,
    val h: Int,
)

private fun words(values: IntArray): Words {
    val h = max(1, (values.size + FLOW_W - 1) / FLOW_W)
    val w = if (h == 1) max(1, values.size) else FLOW_W
    val bytes = ByteArray(w * h * 2)
    for (i in values.indices) {
        bytes[2 * i] = (values[i] and 255).toByte()
        bytes[2 * i + 1] = (values[i] shr 8).toByte()
    }
    return Words(bytes, w, h)
}

/** Steps of a field value over ±32: 14 bits. */
internal const val FIELD_STEPS: Float = 16383f

/** Texels a row of the flow lines' word textures, a multiple of four. */
internal const val FLOW_W: Int = 1024

/** Units of a flow coordinate a dp. */
internal const val FLOW_SCALE: Float = 64f

/** The side of a flow bin, dp. */
internal const val FLOW_BIN_DP: Float = 2f

/** The entries a flow bin holds at most: its count shares a byte with the winding. */
internal const val MAX_FLOW_ENTRIES: Int = 31

/** Segments a quadratic of a flow line is cut into: its points lie close, so two hold the curve within a few hundredths of a dp. */
private const val SEGMENTS_A_QUADRATIC: Int = 2

/**
 * [path]'s segments binned, each listed in every bin within [reach] of it; null where the path is empty, or a bin would
 * hold more than [MAX_FLOW_ENTRIES], or a centre's winding is out of −4…3.
 */
internal fun flowBins(
    path: GenPath,
    reach: Float,
): FlowBins? {
    if (path.isEmpty) return null
    var n = 0
    val parts = path.loops.map { flattenLoop(it) }
    for (p in parts) n += p.size / 4
    val s = FloatArray(4 * n)
    var at = 0
    for (p in parts) {
        p.copyInto(s, at)
        at += p.size
    }
    var x0 = Float.MAX_VALUE
    var y0 = Float.MAX_VALUE
    var x1 = -Float.MAX_VALUE
    var y1 = -Float.MAX_VALUE
    for (k in 0 until n) {
        x0 = min(x0, min(s[4 * k], s[4 * k + 2]))
        y0 = min(y0, min(s[4 * k + 1], s[4 * k + 3]))
        x1 = max(x1, max(s[4 * k], s[4 * k + 2]))
        y1 = max(y1, max(s[4 * k + 1], s[4 * k + 3]))
    }
    val ox = x0 - reach - 1
    val oy = y0 - reach - 1
    val bw = max(1, ((x1 + reach + 1 - ox) / FLOW_BIN_DP).toInt() + 1)
    val bh = max(1, ((y1 + reach + 1 - oy) / FLOW_BIN_DP).toInt() + 1)

    fun range(
        lo: Float,
        hi: Float,
        o: Float,
        count: Int,
    ): IntRange {
        val first = max(0, kotlin.math.floor((lo - reach - o) / FLOW_BIN_DP).toInt())
        val last = min(count - 1, kotlin.math.floor((hi + reach - o) / FLOW_BIN_DP).toInt())
        return first..last
    }

    val counts = IntArray(bw * bh)
    for (k in 0 until n) {
        for (j in range(min(s[4 * k + 1], s[4 * k + 3]), max(s[4 * k + 1], s[4 * k + 3]), oy, bh)) {
            for (i in range(min(s[4 * k], s[4 * k + 2]), max(s[4 * k], s[4 * k + 2]), ox, bw)) counts[j * bw + i]++
        }
    }
    if ((counts.maxOrNull() ?: 0) > MAX_FLOW_ENTRIES) return null
    val start = IntArray(bw * bh + 1)
    for (b in 0 until bw * bh) start[b + 1] = start[b] + counts[b]
    val total = start[bw * bh]
    if (total > 65535) return null
    val entries = IntArray(total)
    val fill = start.copyOf()
    for (k in 0 until n) {
        for (j in range(min(s[4 * k + 1], s[4 * k + 3]), max(s[4 * k + 1], s[4 * k + 3]), oy, bh)) {
            for (i in range(min(s[4 * k], s[4 * k + 2]), max(s[4 * k], s[4 * k + 2]), ox, bw)) {
                entries[fill[j * bw + i]++] =
                    k
            }
        }
    }
    // The winding at each bin's centre, by a ray to the right (up through it +1, down −1): each row's crossings found
    // once, sorted, and summed from the right.
    val bins = ByteArray(bw * bh * 4)
    val xs = FloatArray(n)
    val ds = IntArray(n)
    val order = IntArray(n)
    for (j in 0 until bh) {
        val y = oy + (j + .5f) * FLOW_BIN_DP
        var m = 0
        for (k in 0 until n) {
            val ay = s[4 * k + 1]
            val by = s[4 * k + 3]
            if ((ay > y) == (by > y)) continue
            val ax = s[4 * k]
            val bx = s[4 * k + 2]
            xs[m] = ax + (y - ay) / (by - ay) * (bx - ax)
            ds[m] = if (by > ay) 1 else -1
            order[m] = m
            m++
        }
        // Insertion sort: a row crosses a few lines.
        for (a in 1 until m) {
            val v = order[a]
            var b = a - 1
            while (b >= 0 && xs[order[b]] > xs[v]) {
                order[b + 1] = order[b]
                b--
            }
            order[b + 1] = v
        }
        var w = 0
        for (q in 0 until m) w += ds[q]
        var q = 0
        for (i in 0 until bw) {
            val x = ox + (i + .5f) * FLOW_BIN_DP
            while (q < m && xs[order[q]] <= x) {
                w -= ds[order[q]]
                q++
            }
            if (w < -4 || w > 3) return null
            val b = j * bw + i
            bins[4 * b] = (start[b] shr 8).toByte()
            bins[4 * b + 1] = (start[b] and 255).toByte()
            bins[4 * b + 2] = (counts[b] + 32 * (w + 4)).toByte()
            bins[4 * b + 3] = 255.toByte()
        }
    }
    if (n > 65535) return null
    val seg = IntArray(4 * n)
    for (k in 0 until n) {
        for (c in 0 until 4) {
            seg[4 * k + c] =
                ((s[4 * k + c] - (if (c % 2 == 0) ox else oy)) * FLOW_SCALE).roundToInt().coerceIn(0, 65535)
        }
    }
    return FlowBins(bins, bw, bh, words(entries), words(seg), ox, oy)
}

/** One loop of a [GenPath] as segments x0, y0, x1, y1 in its order, closed back to its start. */
private fun flattenLoop(loop: IntArray): FloatArray {
    val quads = (loop.size - 2) / 4
    val out = FloatArray(4 * (quads * SEGMENTS_A_QUADRATIC + 1))
    var o = 0
    var px = loop[0] / 10f
    var py = loop[1] / 10f
    val sx = px
    val sy = py
    var i = 2
    while (i < loop.size) {
        val cx = loop[i] / 10f
        val cy = loop[i + 1] / 10f
        val ex = loop[i + 2] / 10f
        val ey = loop[i + 3] / 10f
        var lx = px
        var ly = py
        for (k in 1..SEGMENTS_A_QUADRATIC) {
            val t = k.toFloat() / SEGMENTS_A_QUADRATIC
            val u = 1 - t
            val qx = u * u * px + 2 * u * t * cx + t * t * ex
            val qy = u * u * py + 2 * u * t * cy + t * t * ey
            out[o++] = lx
            out[o++] = ly
            out[o++] = qx
            out[o++] = qy
            lx = qx
            ly = qy
        }
        px = ex
        py = ey
        i += 4
    }
    if (px != sx || py != sy) {
        out[o++] = px
        out[o++] = py
        out[o++] = sx
        out[o++] = sy
    }
    return out.copyOf(o)
}
