---
id: B-293
title: "A page that changes its scale or its size does not disturb its bodies"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-293 — A page that changes its scale or its size does not disturb its bodies

Seen by the owner on the published site, 2026-12-28, on an iPhone in Safari and in Chrome, and perhaps on Android too:

1. **The page's scale is changed**: the bodies take their new shape late, in a strange way, and the page stutters meanwhile.
2. **The keyboard comes up**: the bodies blink.

Both are a page whose canvas is given another size or another density while everything on it stands. Nobody asked a body to change.

- **What is expected.** While the scale is on the move a body keeps the shape it has, drawn larger or smaller; once the scale stands it is sharp, and it is the same body: neither its outline nor its drips are another's. A keyboard changes what
  is seen of the page, and no body in it is built again, tuned in again or left out for a frame.
- **To find first**, each by a recording of the frames and of what is built in them:
  - which scale it is that shows it: two fingers, the browser's own page zoom, or both;
  - what a body is told: a size in dp that is not quite the one it had (a pixel of a new density is another fraction of a dp), a new density for its still layers and its brush, or a surface off whole pixels, which goes back to paths;
  - for the keyboard: whether the canvas is made anew and shown empty for a frame, which is the page's and not a body's, or a body is taken for one that is off the window and comes back ([B-87](B-87-ticks-on-the-one-thread.md),
    [B-262](B-262-a-small-root-moved-in-its-window.md)).
- **Where it is looked for**: Safari in the iOS simulator, Chrome on the Pixel 6a, and Chrome on the Mac by its device emulation. The simulator tells the picture, not the pace.
- Rejected: forbidding the page to be scaled (`user-scalable=no`): people who see badly need it, and Safari does not obey it.

- AC:
  - in Safari in the simulator and in Chrome on the Pixel, a change of scale there and back: on no frame a body is missing or has another's outline, and after it the picture is the one a page opened at that scale draws
  - the same with the keyboard brought up and sent away from the demo's search and from a field of its settings
  - a test on the desktop that changes the density and the window's size under standing bodies, in the browser's way of drawing, and counts the bodies built
  - the owner looks at it on their iPhone
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyView.kt`,
  `sample/src/wasmJsMain/kotlin/io/github/youndie/mutant/sample/Main.kt`
