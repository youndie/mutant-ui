package io.github.youndie.mutant.sample.motion

import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

/** Lets the script take one step after each frame, where a system's own events come: between two frames. */
internal class AfterFrames {
    private var waiting: Continuation<Unit>? = null

    suspend fun next() = suspendCancellableCoroutine { waiting = it }

    fun step() {
        val w = waiting ?: return
        waiting = null
        w.resume(Unit)
    }
}

/** One finger, and the app behind it. Distances are in dp from the target's own corner. */
internal class Hand(
    private val host: MotionHost,
    private val frames: AfterFrames,
    private val density: () -> Float,
) {
    var firstNs = MotionHost.UNKNOWN
        private set
    var lastNs = MotionHost.UNKNOWN
        private set

    private var pressed: Pair<MotionTarget, Offset>? = null

    fun begin() {
        firstNs = MotionHost.UNKNOWN
        lastNs = MotionHost.UNKNOWN
    }

    suspend fun wait(ms: Int) {
        val until = host.nowNs() + ms * 1_000_000L
        while (host.nowNs() < until) frames.next()
    }

    /** What the app does by itself, such as a refresh that ends: an event as a touch is. */
    fun app(change: () -> Unit) {
        stamp()
        change()
    }

    suspend fun tap(
        target: MotionTarget,
        x: Float? = null,
        y: Float? = null,
        heldMs: Int = TAP_MS,
    ) {
        press(target, x, y)
        wait(heldMs)
        release()
    }

    /** A finger down and left there, until [release]. */
    fun press(
        target: MotionTarget,
        x: Float? = null,
        y: Float? = null,
    ) {
        val at = place(target, x, y)
        pressed = target to at
        send(target, Touch.Down, at)
    }

    fun release() {
        val (target, at) = checkNotNull(pressed) { "a release with no finger down" }
        pressed = null
        send(target, Touch.Up, at)
    }

    /** A finger down at ([x], [y]) and led by ([dx], [dy]) at an even pace over [ms], then let go. */
    suspend fun drag(
        target: MotionTarget,
        dx: Float,
        dy: Float,
        ms: Int,
        x: Float? = null,
        y: Float? = null,
    ) {
        // Taken once: what is dragged moves with the finger, and its corner with it.
        val from = place(target, x, y)
        val by = Offset(dx, dy) * density()
        val start = host.nowNs()
        send(target, Touch.Down, from)
        while (true) {
            frames.next()
            val share = ((host.nowNs() - start) / 1e6f / ms).coerceAtMost(1f)
            send(target, Touch.Move, from + by * share)
            if (share == 1f) break
        }
        send(target, Touch.Up, from + by)
    }

    private fun place(
        target: MotionTarget,
        x: Float?,
        y: Float?,
    ): Offset {
        val at = target.at?.takeIf { it.isAttached } ?: error("a touch aimed at nothing on the screen")
        val d = density()
        val own = Offset(x?.let { it * d } ?: (at.size.width / 2f), y?.let { it * d } ?: (at.size.height / 2f))
        return at.localToRoot(own)
    }

    private fun send(
        target: MotionTarget,
        touch: Touch,
        at: Offset,
    ) {
        stamp()
        host.touch(target, touch, at, lastNs / 1_000_000)
    }

    private fun stamp() {
        lastNs = host.nowNs()
        if (firstNs == MotionHost.UNKNOWN) firstNs = lastNs
    }

    private companion object {
        /** B-151's tap. */
        const val TAP_MS = 40
    }
}
