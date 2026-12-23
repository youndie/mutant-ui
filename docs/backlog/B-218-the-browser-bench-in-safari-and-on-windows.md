---
id: B-218
title: "The browser bench in Safari and in Chrome on Windows"
status: open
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
  `mutant-core/src/wasmJsMain/kotlin/io/github/youndie/mutant/surface/AheadDispatcher.wasmJs.kt`
