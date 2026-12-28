package io.github.youndie.mutant.gen

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/*
 * The few places where JavaScript's arithmetic is not Kotlin's, ported as JavaScript defines them, so the
 * port draws what `mutant-generator.js` draws (research §1.4).
 */

/**
 * `Math.round`: the nearest integer, ties toward +∞. Not `kotlin.math.round` (ties to even), and not
 * `floor(x + 0.5)`, which is wrong for 0.49999999999999994.
 */
internal fun jsRound(x: Double): Double {
    val f = floor(x)
    return if (x - f >= 0.5) f + 1.0 else f
}

/**
 * `Math.hypot(a, b)` as V8 computes it: both values normalised by the larger one and summed with Kahan
 * compensation. The JVM's `Math.hypot` is a different algorithm and differs in the last bit.
 */
internal fun jsHypot(
    a: Double,
    b: Double,
): Double {
    if (a.isNaN() || b.isNaN()) return Double.NaN
    val x = abs(a)
    val y = abs(b)
    val max = if (y > x) y else x
    if (max == Double.POSITIVE_INFINITY) return Double.POSITIVE_INFINITY
    if (max == 0.0) return 0.0
    // The loop over the two unrolled: called for every node of a field, it made an array for them each time (B-287).
    val m = x / max
    val first = m * m - 0.0
    val sum = 0.0 + first
    val compensation = (sum - 0.0) - first
    val n = y / max
    val second = n * n - compensation
    return sqrt(sum + second) * max
}

/** `Math.max(0, Math.min(1, v))`. */
internal fun clamp01(v: Double): Double = maxOf(0.0, minOf(1.0, v))

/** `Math.max(lo, Math.min(hi, v))`. */
internal fun clamp(
    v: Double,
    lo: Double,
    hi: Double,
): Double = maxOf(lo, minOf(hi, v))

/** A value as a `Float32Array` stores it and reads it back. */
internal fun f32(v: Double): Double = v.toFloat().toDouble()

/**
 * `Number.prototype.toFixed(digits)` as a number, for the few values the JS rounds that way before they
 * reach the picture (a speckle's position, the outline's width): the magnitude rounded half up.
 */
internal fun jsToFixed(
    v: Double,
    digits: Int,
): Double {
    var scale = 1.0
    repeat(digits) { scale *= 10 }
    val t = jsRound(abs(v) * scale) / scale
    return if (v < 0) -t else t
}

/**
 * `Math.sin`. The design's generator is JavaScript, so its sines are the browser's; Kotlin's own `sin` on wasm is a port
 * of `fdlibm` in the module, which takes most of its time reducing the lattice hash's large arguments (B-152). In the
 * browser this is the browser's own; elsewhere Kotlin's, as before.
 */
internal expect fun jsSin(x: Double): Double

/** `Math.cos`, as [jsSin]. */
internal expect fun jsCos(x: Double): Double
