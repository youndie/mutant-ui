package io.github.youndie.mutant.surface

import io.github.youndie.mutant.gen.JoinedValues
import kotlin.math.min

/**
 * B-234: a joined body's values ([JoinedValues]) as the shader reads them, `RGB_565` textures on the grid of the body's own field. The
 * join itself stays the generator's, so a body is one shape by the shader and by paths.
 */
internal class JoinTexels(
    val nx: Int,
    val ny: Int,
    /** The fill, as [fieldTexels] packs a field, marked round its own line and where that line's ink may end. */
    val fill: ByteArray,
    /** The joined shape, marked round the highlight's. */
    val deep: ByteArray,
    /** Red and green: how far past the fill's end a node is, over ±[PAST_REACH] dp. Blue: the outline's width in quarters of a dp. */
    val edge: ByteArray,
    /** What the shadow does not fall on, marked round its line; null where the body casts none. */
    val shape: ByteArray?,
    /** How far past what the body draws alone it may go, dp ([MorphGroup.spill]). */
    val spill: Float,
)

internal fun joinTexels(
    v: JoinedValues,
    nx: Int,
    ny: Int,
    casts: Boolean,
    spill: Float,
): JoinTexels {
    val edge = ByteArray(nx * ny * 2)
    for (o in 0 until nx * ny) {
        val x = v.past[o]
        val past =
            if (x <= -PAST_REACH) {
                0
            } else if (x >= PAST_REACH) {
                PAST_STEPS.toInt()
            } else {
                ((x + PAST_REACH) / (2 * PAST_REACH) * PAST_STEPS + .5f).toInt()
            }
        val u = past shl 5 or min(31, (v.ink[o] * 4 + .5f).toInt())
        edge[2 * o] = (u and 255).toByte()
        edge[2 * o + 1] = (u shr 8).toByte()
    }
    return JoinTexels(
        nx,
        ny,
        isoTexels(v.fill, nx, ny, highlight = false, past = v.past),
        isoTexels(v.deep, nx, ny, contour = false),
        edge,
        if (casts) isoTexels(v.shape, nx, ny, highlight = false) else null,
        spill,
    )
}

/** How far to either side of a fill's end it is told, dp: a cell and more. */
private const val PAST_REACH = 4f

/** Steps of it: 11 bits. */
private const val PAST_STEPS = 2047f

/** The functions of [BODY_SKSL] that read a field, once more for each of a joined body's others. */
private fun reading(name: String): String {
    val all = BODY_SKSL.substringAfter("reads its other fields too.\n").substringBefore("// B-234: the end.")
    val fns = "half4 node" + BODY_SKSL.substringAfter("half4 node").substringBefore("\n") + "\n" + all
    return Regex("\\b(node|texel|sdist|field)\\b").replace(fns) { it.value + name }
}

/**
 * B-234: [BODY_SKSL] for a joined body, as [drawBody] draws one by paths: the outline ends where the fill does inside the joined shape,
 * round, and thins to a neighbour's; the highlight keeps to the body's side; the shadow falls on no neighbour.
 */
internal val JOINED_SKSL: String =
    BODY_SKSL.substringBefore("half4 main(") + """
uniform shader fieldDeep;
uniform shader fieldShape;
uniform shader edge;
uniform float inkScale;
""" + reading("Deep") + reading("Shape") + """
half4 edgeAt(float2 ij) { return edge.eval(clamp(ij, float2(0.0), dims - 1.0) + 0.5); }

float past(float2 ij) {
    half4 t = edgeAt(ij);
    float r = c5(t.r);
    float g = c6(t.g);
    return (r * 64.0 + g) / $PAST_STEPS * ${2 * PAST_REACH} - $PAST_REACH;
}

// The outline's width at p, dp, between the nodes.
float inkAt(float2 p) {
    float2 g = (p - origin) / stepDp;
    float2 i0 = floor(g);
    float2 f = g - i0;
    float a = c5(edgeAt(i0).b);
    float b = c5(edgeAt(i0 + float2(1.0, 0.0)).b);
    float c = c5(edgeAt(i0 + float2(0.0, 1.0)).b);
    float d = c5(edgeAt(i0 + float2(1.0, 1.0)).b);
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y) * 0.25;
}

// The distance to what is left of a to b where the fill has not ended: sa and sb are how far past its end they are.
float segC(float2 p, float2 a, float2 b, float sa, float sb) {
    if (sa > 0.0 && sb > 0.0) return 1000.0;
    if (sa > 0.0) a = mix(a, b, sa / (sa - sb));
    else if (sb > 0.0) b = mix(a, b, sa / (sa - sb));
    return segD(p, a, b);
}

// As cellD, of the outline: pa to pd are how far past the fill's end the corners are.
float cellInk(float2 p, float2 A, float a, float b, float c, float d, float pa, float pb, float pc, float pd) {
    float cs = (a < 0.0 ? 8.0 : 0.0) + (b < 0.0 ? 4.0 : 0.0) + (c < 0.0 ? 2.0 : 0.0) + (d < 0.0 ? 1.0 : 0.0);
    if (cs == 0.0 || cs == 15.0) return 1000.0;
    float2 B = A + float2(stepDp, 0.0);
    float2 C = A + float2(stepDp, stepDp);
    float2 D = A + float2(0.0, stepDp);
    float t = a / (a - b + 1e-12);
    float2 top = mix(A, B, t);
    float st = mix(pa, pb, t);
    t = b / (b - c + 1e-12);
    float2 right = mix(B, C, t);
    float sr = mix(pb, pc, t);
    t = d / (d - c + 1e-12);
    float2 bottom = mix(D, C, t);
    float sb = mix(pd, pc, t);
    t = a / (a - d + 1e-12);
    float2 left = mix(A, D, t);
    float sl = mix(pa, pd, t);
    bool low = (a + b + c + d) * 0.25 < 0.0;
    if (cs == 1.0 || cs == 14.0) return segC(p, left, bottom, sl, sb);
    if (cs == 2.0 || cs == 13.0) return segC(p, bottom, right, sb, sr);
    if (cs == 3.0 || cs == 12.0) return segC(p, left, right, sl, sr);
    if (cs == 4.0 || cs == 11.0) return segC(p, top, right, st, sr);
    if (cs == 6.0 || cs == 9.0) return segC(p, top, bottom, st, sb);
    if (cs == 7.0 || cs == 8.0) return segC(p, left, top, sl, st);
    if ((cs == 5.0) == low) return min(segC(p, left, top, sl, st), segC(p, bottom, right, sb, sr));
    return min(segC(p, top, right, st, sr), segC(p, left, bottom, sl, sb));
}

// The distance to the outline where it may end, round, before the fill's line does; the loop is sdist's.
float inkD(float2 p, float r) {
    float2 c0 = floor((p - origin) / stepDp);
    float best = 1000.0;
    float n[$NODES_ACROSS];
    float e[$NODES_ACROSS];
    for (int dj = 0; dj < $NODES_ACROSS; dj++) {
        float y = float(dj) - 2.0;
        if (y < -r || y > r + 1.0) continue;
        float before = 0.0;
        float lastUp = 0.0;
        float pBefore = 0.0;
        float pLastUp = 0.0;
        for (int di = 0; di < $NODES_ACROSS; di++) {
            float x = float(di) - 2.0;
            if (x < -r || x > r + 1.0) continue;
            float d = texel(c0 + float2(x, y));
            float pd = past(c0 + float2(x, y));
            float up = n[di];
            float pUp = e[di];
            n[di] = d;
            e[di] = pd;
            if (x > -r && y > -r) {
                float2 A = origin + (c0 + float2(x, y) - 1.0) * stepDp;
                best = min(best, cellInk(p, A, lastUp, up, d, before, pLastUp, pUp, pd, pBefore));
            }
            lastUp = up;
            before = d;
            pLastUp = pUp;
            pBefore = pd;
        }
    }
    return best;
}

half4 main(float2 p) {
    half4 col = half4(0.0);
    float dFill = sdist(p, 0.0, rOutline, 1.0);
    half clip = half(cov(slip == 0.0 ? dFill : sdist(p - slip, 0.0, 1.0, 1.0)));
    // Under a whole fill no shadow shows.
    if (shadowC.a > 0.0 && clip < 1.0) {
        half thrown = half(cov(sdist(p - 4.0, 0.0, 1.0, 1.0)));
        if (thrown > 0.0) col = shadowC * thrown * (1.0 - half(cov(sdistShape(p, 0.0, 1.0, 1.0))));
    }
    col = over(fillC * clip, col);
    if (clip > 0.0) {
        if (hasStill > 0.5) col = over(still.eval((p - stillGrid) * dens - stillAt) * clip, col);
        if (hasFlow > 0.5) col = over(inkC * half(cov(flowSd(p - slip))) * clip, col);
    }
    if (inRect(p, clipA) || inRect(p, clipB)) {
        half within = half(cov(dFill));
        if (within > 0.0) {
            half inner = half(cov(sdistDeep(p - 1.5, ${HIGHLIGHT_ISO}, 1.0, 2.0)));
            col = over(fillC * inner * within, col);
            col = over(hlC * half(cov(sdistDeep(p, ${HIGHLIGHT_ISO}, 1.0, 2.0))) * (1.0 - inner) * within, col);
        }
    }
    if (abs(dFill) > 900.0) return col;
    float ink = abs(dFill);
    if (flagsOf(node(floor((p - origin) / stepDp))) >= 2.0) ink = inkD(p, rOutline);
    return over(inkC * half(cov(ink - inkAt(p) * inkScale * 0.5)), col);
}
"""
