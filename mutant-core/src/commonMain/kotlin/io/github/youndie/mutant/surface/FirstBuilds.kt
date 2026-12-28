package io.github.youndie.mutant.surface

import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.Priming
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * B-149: the first builds of the bodies a frame shows, started together. A body with no instance yet asks at layout
 * ([ask]); the first body drawn in the frame starts every build asked for ([start]), by then every clean zone of the
 * frame registered, so the builds run side by side on the platform's threads while each body's draw waits for its own.
 * Read and written on the frame's thread alone.
 */
internal object FirstBuilds {
    private val asked = ArrayList<(first: Boolean) -> Unit>()

    /** [start] is told whether its body is the first of those asked for, the next one the frame draws (B-284). */
    fun ask(start: (first: Boolean) -> Unit) {
        asked += start
    }

    fun start() {
        if (asked.isEmpty()) return
        val now = asked.toList()
        asked.clear()
        now.forEachIndexed { i, s -> s(i == 0) }
    }
}

/**
 * Whether a draw may wait for a build on another thread: true where the platform has threads to build on (desktop,
 * Android, iOS), false in the browser, whose one thread is the frame's own.
 */
internal expect val firstFrameWaits: Boolean

/** Waits on this thread for [this]; only where [firstFrameWaits]. */
internal expect fun <T> Deferred<T>.awaitHere(): T

/**
 * B-284: what a first build takes from its body's size alone, filled at the first measure by whoever comes to it: threads of
 * [aheadDispatcher] from then on, and the frame's own once it would only wait for them.
 */
internal class SharedFill(
    make: () -> Priming,
) {
    private val priming by lazy(LazyThreadSafetyMode.SYNCHRONIZED, make)
    private val filled = CompletableDeferred<FieldCache>()

    fun help() {
        try {
            if (priming.help()) filled.complete(priming.cache)
        } catch (e: Throwable) {
            filled.completeExceptionally(e)
        }
    }

    /** The cache, whole: this thread takes what rows are left, then waits for the few others have in hand. */
    fun whole(): FieldCache {
        help()
        return filled.awaitHere()
    }
}

/**
 * B-284: a body's first build, made once by whoever comes to it first: a thread of [aheadDispatcher] or the frame that draws
 * the body. A phone's background threads often run on its slow cores, and a frame that waits for one does nothing the while.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class SharedBuild<T>(
    private val fill: SharedFill?,
    private val make: (FieldCache?) -> T,
) {
    private val taken = AtomicBoolean(false)
    private val made = CompletableDeferred<T>()

    val isDone: Boolean get() = made.isCompleted

    /** Makes it on this thread, unless another has it. */
    fun run() {
        if (!taken.compareAndSet(expectedValue = false, newValue = true)) return
        try {
            made.complete(make(fill?.whole()))
        } catch (e: Throwable) {
            made.completeExceptionally(e)
        }
    }

    /** What it made: this thread helps or makes it first. */
    fun here(): T {
        fill?.help()
        run()
        return made.awaitHere()
    }

    /** Nobody wants it any more: it is not begun. */
    fun drop() {
        taken.store(true)
    }
}
