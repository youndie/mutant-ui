@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.youndie.mutant.sample

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import io.github.youndie.mutant.sample.motion.MotionHost
import io.github.youndie.mutant.sample.motion.MotionTarget
import io.github.youndie.mutant.sample.motion.Touch

@JsFun("() => performance.now()")
private external fun performanceNow(): Double

/** A task of its own right after the frame's callbacks, as B-73's recorder closes a frame: a timer would be clamped. */
@JsFun(
    """(() => {
      const channel = new MessageChannel(); const due = [];
      channel.port1.onmessage = () => { const run = due.shift(); if (run) run(); };
      return (block) => { due.push(block); channel.port2.postMessage(0); };
    })()""",
)
private external fun afterTask(block: () -> Unit)

@JsFun("() => `${'$'}{innerWidth}x${'$'}{innerHeight} at ${'$'}{devicePixelRatio}x, ${'$'}{navigator.userAgent}`")
private external fun browser(): String

@JsFun("(line) => { console.log(line); fetch('say', { method: 'POST', body: line }).catch(() => {}); }")
private external fun tell(line: String)

@JsFun(
    """(frames) => { window.__motion = frames;
      fetch('frames', { method: 'POST', body: frames }).then(r => console.log('frames: ' + r.status), () => {}); }""",
)
private external fun hand(frames: String)

/**
 * B-216: the motion bench in a browser. It needs no driver, so any browser that opens the page runs it, Safari on an
 * iPhone among them; the page posts its frames to the server it came from (`scripts/motion-browser.mjs`), and leaves them
 * in `window.__motion` for one that does not take them.
 */
internal object BrowserMotionHost : MotionHost {
    override val about: List<String>
        get() =
            listOf(
                "host browser",
                "page ${browser()}",
                "interval from one requestAnimationFrame callback to the next, by performance.now(); a frame the " +
                    "compositor shows late is not seen",
                "collector the browser does not say",
            )

    override fun nowNs() = (performanceNow() * 1e6).toLong()

    override fun afterFrame(block: () -> Unit) = afterTask(block)

    override fun collectorNs() = MotionHost.UNKNOWN

    override fun pin(target: MotionTarget): Modifier = SkikoTouches.pin(target)

    override fun touch(
        target: MotionTarget,
        touch: Touch,
        at: Offset,
        ms: Long,
    ) = SkikoTouches.touch(target, touch, at, ms)

    override fun say(line: String) = tell(line)

    override fun finished(frames: String) = hand(frames)
}
