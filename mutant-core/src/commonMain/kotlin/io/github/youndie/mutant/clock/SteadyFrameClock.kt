package io.github.youndie.mutant.clock

import androidx.compose.runtime.MonotonicFrameClock
import kotlin.math.min

/**
 * Compose's frames with [MutantClock]'s cap on a step (B-221), for the one movement of the kit that runs on Compose's own
 * animation, the carousel's glide: after a long frame it goes on from where it was, as every movement on the kit's clock.
 */
internal class SteadyFrameClock(
    private val frames: MonotonicFrameClock,
) : MonotonicFrameClock {
    private var last = NONE
    private var at = 0L

    override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R =
        frames.withFrameNanos { now ->
            at = if (last == NONE) now else at + min(now - last, MAX_STEP_NANOS)
            last = now
            onFrame(at)
        }

    private companion object {
        const val NONE: Long = Long.MIN_VALUE
        const val MAX_STEP_NANOS: Long = (MutantClock.MAX_STEP_MS * 1_000_000).toLong()
    }
}
