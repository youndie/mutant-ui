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

/** The GPU by its driver's name, as WebGL gives it: Chrome on Windows draws through ANGLE's Direct3D, Safari says little. */
@JsFun(
    """() => {
      const gl = document.createElement('canvas').getContext('webgl2');
      if (!gl) return 'no WebGL 2';
      const more = gl.getExtension('WEBGL_debug_renderer_info');
      return String(gl.getParameter(more ? more.UNMASKED_RENDERER_WEBGL : gl.RENDERER));
    }""",
)
private external fun gpu(): String

/** For how long the page was hidden since its first frame, ms. A hidden page gets no frames, so its run is void. */
@JsFun(
    """(() => {
      let hidden = 0, since = null;
      const turn = () => {
        if (document.hidden) since = since ?? performance.now();
        else if (since !== null) { hidden += performance.now() - since; since = null; }
      };
      requestAnimationFrame(() => { turn(); hidden = 0; document.addEventListener('visibilitychange', turn); });
      return () => { turn(); return Math.round(hidden + (since === null ? 0 : performance.now() - since)); };
    })()""",
)
private external fun hiddenMs(): Int

/** The step of performance.now(), and which way the kit's builds ahead go (`AheadDispatcher`). */
@JsFun(
    """() => {
      let step = Infinity, last = performance.now();
      for (const end = last + 20; last < end;) {
        const now = performance.now();
        if (now > last) { step = Math.min(step, now - last); last = now; }
      }
      const builds = globalThis.scheduler && scheduler.postTask ? 'scheduler.postTask' : 'a MessageChannel';
      return `clock steps by ${'$'}{Math.round(step * 1000)} us, builds ahead through ${'$'}{builds}`;
    }""",
)
private external fun means(): String

/** Keeps a phone's screen lit: nobody touches it during a run. Only a page of 127.0.0.1 or of https may ask. */
@JsFun("() => { navigator.wakeLock?.request('screen').catch(() => {}); }")
private external fun stayLit()

@JsFun("(line) => { console.log(line); fetch('say', { method: 'POST', body: line }).catch(() => {}); }")
private external fun tell(line: String)

@JsFun(
    """(frames) => { window.__motion = frames;
      const back = new URLSearchParams(location.hash.slice(1)).get('back');
      if (back === null) {
        fetch('frames', { method: 'POST', body: frames }).then(r => { if (r.ok) location.replace('about:blank'); }, () => {});
        return;
      }
      if (!/^[a-z0-9-]+\.local:\d+${'$'}/.test(back)) return;
      const packed = new Blob([frames]).stream().pipeThrough(new CompressionStream('gzip'));
      new Response(packed).blob().then(b => {
        const read = new FileReader();
        read.onload = () => location.replace(`http://${'$'}{back}/back#${'$'}{read.result.split(',')[1]}`);
        read.readAsDataURL(b);
      }); }""",
)
private external fun hand(frames: String)

/** Safari runs a page of plain http without its JIT, some twenty times slower, unless the page is its own machine's (B-252). */
@JsFun("() => window.isSecureContext")
private external fun secure(): Boolean

/**
 * B-216: the motion bench in a browser. It needs no driver, so any browser that opens the page runs it, Safari on an
 * iPhone among them; the page posts its frames to the server it came from (`scripts/motion-browser.mjs`) and then leaves for a
 * blank one, so no tab goes on drawing; a server that does not take them finds them in `window.__motion`. A page of the
 * published site cannot post to the Mac, which has no https: opened with `#back=<name>.local:<port>`, a name of the network
 * it is on, it goes there at the end with the frames, packed, after the `#`. A name and not an address, as a phone that has
 * an HTTP proxy asks it for every address but `.local`, and hands it the frames too, which it choked on (B-252).
 */
internal object BrowserMotionHost : MotionHost {
    init {
        stayLit()
    }

    override val about: List<String>
        get() =
            listOf(
                "host browser",
                "page ${browser()}",
                "gpu ${gpu()}",
                "hidden ${hiddenMs()} ms of the run",
                if (secure()) "a secure page" else "not a secure page",
                means(),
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
