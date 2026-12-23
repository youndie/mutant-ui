package io.github.youndie.mutant.sample

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import io.github.youndie.mutant.sample.motion.MotionHost
import io.github.youndie.mutant.sample.motion.MotionTarget
import io.github.youndie.mutant.sample.motion.Touch
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSHomeDirectory
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fputs
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.time.TimeSource

/** B-216: the motion bench on iOS, launched with `-motion YES [-visits N]`; its frames go to `Documents/frames.csv`. */
internal object IosMotionHost : MotionHost {
    private val origin = TimeSource.Monotonic.markNow()
    private var stoppedNs = 0L
    private var epoch = -1L

    override val about: List<String>
        get() =
            listOf(
                "host ios",
                host(),
                "interval from one display link callback to the next, on the main thread; a frame the GPU or the " +
                    "render server shows late is not seen",
                "collector the pauses of Kotlin/Native's own, as it reports them",
            )

    override fun nowNs() = origin.elapsedNow().inWholeNanoseconds

    override fun afterFrame(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)

    @OptIn(NativeRuntimeApi::class, ExperimentalStdlibApi::class)
    override fun collectorNs(): Long {
        val last = GC.lastGCInfo ?: return stoppedNs
        if (last.epoch != epoch) {
            epoch = last.epoch
            stoppedNs += last.firstPauseEndTimeNs - last.firstPauseStartTimeNs
            val again = last.secondPauseStartTimeNs
            val until = last.secondPauseEndTimeNs
            if (again != null && until != null) stoppedNs += until - again
        }
        return stoppedNs
    }

    override fun pin(target: MotionTarget): Modifier = SkikoTouches.pin(target)

    override fun touch(
        target: MotionTarget,
        touch: Touch,
        at: Offset,
        ms: Long,
    ) = SkikoTouches.touch(target, touch, at, ms)

    override fun say(line: String) = println(line)

    @OptIn(ExperimentalForeignApi::class)
    override fun finished(frames: String) {
        val path = NSHomeDirectory() + "/Documents/frames.csv"
        val file = fopen(path, "w") ?: error("no file at $path")
        fputs(frames, file)
        fclose(file)
        println("DONE")
    }
}
