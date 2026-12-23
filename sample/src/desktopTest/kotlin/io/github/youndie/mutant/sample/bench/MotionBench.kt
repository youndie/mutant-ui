package io.github.youndie.mutant.sample.bench

import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.geometry.Offset
import io.github.youndie.mutant.sample.SkikoTouches
import io.github.youndie.mutant.sample.motion.MotionHost
import io.github.youndie.mutant.sample.motion.MotionScene
import io.github.youndie.mutant.sample.motion.MotionTarget
import io.github.youndie.mutant.sample.motion.Touch
import io.github.youndie.mutant.sample.motion.VISITS
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.io.File
import java.lang.management.ManagementFactory
import java.util.concurrent.CountDownLatch
import javax.swing.SwingUtilities
import javax.swing.WindowConstants
import kotlin.system.exitProcess

/**
 * B-216: the motion bench on the JVM, in a real window on top of this Mac's screen.
 *
 * `./gradlew :sample:motionBench --args="<commit> <frames.csv> [visits]"`, then `python3 scripts/motion-summary.py <frames.csv>`.
 */
fun main(args: Array<String>) {
    val out = File(args[1]).absoluteFile.apply { parentFile.mkdirs() }
    val visits = args.getOrNull(2)?.toInt() ?: VISITS
    val done = CountDownLatch(1)
    SwingUtilities.invokeAndWait {
        ComposeWindow().apply {
            defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
            title = "mutant-ui B-216"
            isAlwaysOnTop = true
            setSize(1280, 900)
            setLocation(40, 40)
            val host = JvmMotionHost(args[0], this, out, done)
            setContent { MotionScene(host, visits) }
            isVisible = true
        }
    }
    done.await()
    exitProcess(0)
}

private class JvmMotionHost(
    private val commit: String,
    private val window: ComposeWindow,
    private val out: File,
    private val done: CountDownLatch,
) : MotionHost {
    private val collectors = ManagementFactory.getGarbageCollectorMXBeans()

    override val about: List<String>
        get() {
            val display =
                GraphicsEnvironment
                    .getLocalGraphicsEnvironment()
                    .defaultScreenDevice.displayMode
            return listOf(
                "host jvm",
                "commit $commit",
                "machine ${System.getProperty("os.name")} ${System.getProperty("os.version")} " +
                    "${System.getProperty("os.arch")}, ${Runtime.getRuntime().availableProcessors()} cores",
                "jvm ${System.getProperty("java.vm.name")} ${System.getProperty("java.runtime.version")}",
                "display ${display.width}x${display.height} at ${display.refreshRate} Hz, " +
                    "window ${window.width}x${window.height}, render ${window.renderApi}",
                "interval from one frame callback to the next, on the event thread; a frame handed to Skia's render " +
                    "thread in time and shown late is not seen",
                "collector the collectors' own count of stopped time, whole milliseconds",
            )
        }

    override fun nowNs() = System.nanoTime()

    override fun afterFrame(block: () -> Unit) = EventQueue.invokeLater(block)

    override fun collectorNs() = collectors.sumOf { it.collectionTime.coerceAtLeast(0) } * 1_000_000

    override fun pin(target: MotionTarget): Modifier = SkikoTouches.pin(target)

    override fun touch(
        target: MotionTarget,
        touch: Touch,
        at: Offset,
        ms: Long,
    ) = SkikoTouches.touch(target, touch, at, ms)

    override fun say(line: String) = println(line)

    override fun finished(frames: String) {
        out.writeText(frames)
        println("frames: $out")
        done.countDown()
    }
}
