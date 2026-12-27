package io.github.youndie.mutant.sample.motion

/** One gesture as it was played: when its first and last event went in, and what is known of its effect. In order: the
 * first of a kind in a log is that kind's first in the process, which research D27 reads apart. Not the [MotionPart] itself:
 * its script holds what it aims at, and through that a page's whole layout, for as long as the log is kept (B-276). */
internal class Played(
    val kind: MotionKind,
    val name: String,
    val startNs: Long,
    val lastNs: Long,
    /** Whether what it was to change has changed; null where the part cannot tell. */
    val landed: Boolean?,
)

/** Every frame of the run and every gesture, kept in memory until the end: writing would cost the frames measured. */
internal class MotionLog {
    private var frames = LongArray(COLUMNS * 60_000)
    var count = 0
        private set
    val played = ArrayList<Played>()

    /** A frame has begun; its index, for [ended]. */
    fun began(
        beganNs: Long,
        vsyncNs: Long,
    ): Int {
        if ((count + 1) * COLUMNS > frames.size) frames = frames.copyOf(frames.size * 2)
        val at = count * COLUMNS
        frames[at] = beganNs
        frames[at + 1] = vsyncNs
        frames[at + 2] = MotionHost.UNKNOWN
        frames[at + 3] = MotionHost.UNKNOWN
        return count++
    }

    fun ended(
        frame: Int,
        endedNs: Long,
        collectorNs: Long,
    ) {
        frames[frame * COLUMNS + 2] = endedNs
        frames[frame * COLUMNS + 3] = collectorNs
    }

    /** The median interval between the frames from [from] on. */
    fun medianIntervalNs(from: Int): Long {
        val intervals = (maxOf(from, 1) until count).map { frames[it * COLUMNS] - frames[(it - 1) * COLUMNS] }.sorted()
        return if (intervals.isEmpty()) MotionHost.UNKNOWN else intervals[intervals.size / 2]
    }

    /**
     * `frames.csv`: `g` rows are the gestures, `f` rows the frames in order, each with the gesture it falls in and the phase:
     * `input` while events go in, `after` to the end of the window, empty between gestures.
     */
    fun csv(about: List<String>): String =
        buildString {
            about.forEach { appendLine("# $it") }
            appendLine("g,id,kind,part,landed,start_ns,last_ns")
            appendLine("f,gesture,phase,began_ns,vsync_ns,ended_ns,collector_ns")
            played.forEachIndexed { i, g ->
                val landed = g.landed?.let { if (it) "yes" else "no" } ?: "unknown"
                appendLine("g,$i,${g.kind},${g.name},$landed,${g.startNs},${g.lastNs}")
            }
            var g = 0
            for (i in 0 until count) {
                val began = frames[i * COLUMNS]
                while (g < played.size && began > played[g].lastNs + WINDOW_NS) g++
                val inside = g < played.size && began > played[g].startNs
                append("f,")
                if (inside) append(g)
                append(',')
                if (inside) append(if (began <= played[g].lastNs) "input" else "after")
                for (c in 0 until COLUMNS) append(',').append(frames[i * COLUMNS + c])
                append('\n')
            }
        }

    companion object {
        /** A gesture's window runs this far past its last event (research D27). */
        const val WINDOW_NS = 1_000_000_000L
        private const val COLUMNS = 4
    }
}
