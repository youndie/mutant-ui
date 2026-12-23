package io.github.youndie.mutant.bench.android

import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireView
import io.github.youndie.mutant.sample.motion.MotionHost
import io.github.youndie.mutant.sample.motion.MotionTarget
import io.github.youndie.mutant.sample.motion.Touch
import java.io.File

/** B-216: the motion bench on the phone (`scripts/device-bench.sh motion`): the sample's own scene, compiled here a second time. */
internal class AndroidMotionHost(
    private val activity: ComponentActivity,
    private val commit: String,
    private val out: File,
) : MotionHost {
    // Asynchronous: a traversal asked for after the frame holds the main queue's ordinary messages back until the next one.
    private val main = Handler.createAsync(Looper.getMainLooper())
    private var downMs = 0L

    override val about: List<String>
        get() {
            val shown = activity.display
            return listOf(
                "host android",
                "commit $commit",
                "device ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT}, " +
                    "build ${Build.ID}",
                "display ${shown?.mode?.physicalWidth}x${shown?.mode?.physicalHeight} at ${shown?.refreshRate} Hz, " +
                    "density ${activity.resources.displayMetrics.density}",
                "interval from one Choreographer callback to the next, on the main thread; a frame RenderThread or the GPU " +
                    "shows late is not seen",
                "collector the runtime's blocking collections, whole milliseconds",
            )
        }

    override fun nowNs() = System.nanoTime()

    override fun afterFrame(block: () -> Unit) {
        main.post(block)
    }

    override fun collectorNs(): Long {
        val ms = Debug.getRuntimeStat("art.gc.blocking-gc-time")?.toLongOrNull()
        return if (ms == null) MotionHost.UNKNOWN else ms * 1_000_000
    }

    override fun pin(target: MotionTarget): Modifier = ViewOf(target)

    override fun touch(
        target: MotionTarget,
        touch: Touch,
        at: Offset,
        ms: Long,
    ) {
        val view = target.root as? View ?: error("a target with no view")
        val action =
            when (touch) {
                Touch.Down -> MotionEvent.ACTION_DOWN.also { downMs = ms }
                Touch.Move -> MotionEvent.ACTION_MOVE
                Touch.Up -> MotionEvent.ACTION_UP
            }
        val event = MotionEvent.obtain(downMs, ms, action, at.x, at.y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    override fun say(line: String) {
        Log.i("MutantBench", line)
    }

    override fun finished(frames: String) {
        out.writeText(frames)
        Log.i("MutantBench", "DONE")
        activity.finish()
    }
}

/** The view that holds what it stands on: a popup's own, where that is in a popup. */
private data class ViewOf(
    val target: MotionTarget,
) : ModifierNodeElement<ViewNode>() {
    override fun create() = ViewNode(target)

    override fun update(node: ViewNode) {
        node.target = target
        node.fill()
    }
}

private class ViewNode(
    var target: MotionTarget,
) : Modifier.Node() {
    override fun onAttach() = fill()

    fun fill() {
        target.root = requireView()
    }
}
