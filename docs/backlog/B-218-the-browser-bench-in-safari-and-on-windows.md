---
id: B-218
title: "The browser bench in Safari and in Chrome on Windows"
status: done
priority: P0
size: M
stage: stage-7-smooth
blocked_by: [B-216]
---

# B-218 — The browser bench in Safari and in Chrome on Windows

Both browser scripts speak CDP, so they measure Chrome alone, on this Mac or on a phone over `adb`. Safari has been
opened once, when its white page was worked around (`webkit-tail-call-fix.js`). Chrome on Windows is where the owner saw
the freeze of [B-214](B-214-the-first-loss-compiles-ahead.md); it compiles through ANGLE's Direct3D back end, and nothing
here has measured it.

- **The decision.** The page carries its own recorder and posts its frames back to the script's server, so a browser is
  only asked to open an address: `open -a Safari` on the Mac, an address on the local network typed on the iPhone,
  Chrome over SSH on Windows. The CDP scripts stay for profiles.
- **There already**, from [B-216](B-216-one-motion-bench-for-every-host.md): the page records and posts its frames by itself, and
  `scripts/motion-browser.mjs` serves it, opens Chrome or Safari on this Mac or Chrome on a phone over `adb`, or prints
  the address for any other browser on the network (`open`). Only headless Chrome has been run. The log has no GPU string and
  no visibility yet.
- **What the kit's browser code assumes of Chrome**, to be read in Safari first: `scheduler.postTask` at `background`
  priority, with a `MessageChannel` where there is none (`AheadDispatcher`), so there a body's builds may compete with the
  frame; long-animation-frame entries in the recorder; `RGB_565` textures of the body's shader.
- A page in a hidden window or on a locked phone gets no frames: the log records visibility, and such a run is void.

- AC:
  - one round of the motion scene in each of the four new places, each with its floor and its control read
  - the log names the browser, its version, the GPU string and the display's interval
  - a screenshot from each, looked at: the outlines there (B-167's failure on a phone's GPU) and the fonts
- Anchors: `scripts/frame-bench-browser.mjs`, `sample/src/wasmJsMain/resources/index.html`,
  `mutant-core/src/wasmJsMain/kotlin/io/github/youndie/mutant/surface/AheadDispatcher.wasmJs.kt`,
  `scripts/motion-browser.mjs`, `sample/src/wasmJsMain/kotlin/io/github/youndie/mutant/sample/BrowserMotionHost.kt`

## Result, 2026-12-23

`scripts/motion-browser.mjs <frames.csv> [visits] <where>` opens every browser of the matrix by itself, two of them new: `windows`,
Chrome on the Windows machine's own desktop over SSH, and `iphone`, Safari on the phone connected to this Mac. The log now has
the GPU, the clock's step, the way builds ahead go, and for how long the page was hidden: `motion-summary.py` calls such a run void,
tried on a made-up one. The page keeps a phone's screen lit where it may ask, and leaves for a blank one when done.

Three visits each, the bench alone on its machine but for Windows ([`logs/b-218/`](../../logs/README.md)). One process, so no cell of
D27's matrix; the late frame was called missed in every run.

| Where | GPU | T | Blank page | Held, of 20 |
|---|---|---|---|---|
| Safari 27.0, M1 | Apple GPU | 16.66 ms | holds | 17; not pull to refresh, sheet, sheet dragged |
| Safari 27.2, iPhone 17 | Apple GPU | 17 ms, by a clock of 1 ms | holds | void: by plain `http`, so without the JIT ([B-252](B-252-safari-on-an-iphone-draws-eighteen-frames-a-second.md)) |
| Chrome 159, Windows 11 | Intel Graphics, Direct3D 11 | 4.17 ms, 240 Hz | **does not hold** | void |
| Chrome 159, Pixel 6a | Mali-G78, OpenGL ES | 16.60 ms | holds | 15; not press, venom, sheet dragged, drawer, drawer dragged |
| Chrome 159, M1, a window | M1 by Metal | 16.66 ms | holds | 20 |

- **Windows is not measured yet.** The owner was at work on it, builds running, and the blank page itself missed frames; one interval
  was 39 s. The bench works there; [B-219](B-219-the-baseline-on-every-platform.md) needs the machine free. Its panel runs at 240 Hz, where
  2 T is 8.3 ms, a bar no other host has.
- **What was assumed of Chrome.** `scheduler.postTask`: neither Safari has it, builds ahead go through a `MessageChannel`. Long animation
  frames: the motion bench does not use them. The body shader's textures: the outlines are right in every browser.
- **Looked at**, two or three screenshots from each of Safari on both, Windows and the Pixel: outlines and both fonts are there. On the
  iPhone a card stood in its plain first shape among finished ones.
- **An accident.** The first version of `windows` joined the profile's path with a backslash that a JavaScript template literal swallows,
  so its clean-up ran over the Windows user's `%TEMP%` and deleted other programs' files there until it was stopped. The path is now joined
  by PowerShell, and the clean-up refuses any folder that does not carry the run's own name. It was then run dry, and with the
  folder listed before and after.
