package io.github.youndie.mutant.sample.motion

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * B-216: what the motion bench needs of the host it runs on. This directory is compiled twice, by the sample for the JVM,
 * iOS and the browser and by `bench-android` for the phone, so it knows the kit's public API and Compose's common one alone.
 */
internal interface MotionHost {
    /** The log's header: the build, the device, the display, and what an interval is taken from here. */
    val about: List<String>

    /** A monotonic clock. */
    fun nowNs(): Long

    /** Runs [block] on the main thread as soon as the frame being drawn has left it. */
    fun afterFrame(block: () -> Unit)

    /** What the collector has stopped the program for so far, ns; [UNKNOWN] where the host does not say. */
    fun collectorNs(): Long

    /** Keeps in [MotionTarget.root] whatever takes the touches of the window [target] stands in. */
    fun pin(target: MotionTarget): Modifier

    /** Puts one finger's [touch] into [target]'s own root at [at], in the root's pixels, bypassing the system's delivery. */
    fun touch(
        target: MotionTarget,
        touch: Touch,
        at: Offset,
        ms: Long,
    )

    /** A line for whoever watches the run. */
    fun say(line: String)

    /** The run is over; [frames] is the whole log. */
    fun finished(frames: String)

    companion object {
        const val UNKNOWN = -1L
    }
}

internal enum class Touch { Down, Move, Up }

/** Something a finger is aimed at: where it stands and the root that takes its touches. A popup has a root of its own. */
internal class MotionTarget {
    var root: Any? = null
    var at: LayoutCoordinates? = null
}
