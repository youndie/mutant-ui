---
id: B-293
title: "A page that changes its scale or its size does not disturb its bodies"
status: done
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

## Iteration 1, 2026-12-29: what each of the two was

**The scale.** Compose multiplies the page's density by the pinch's scale (`visualViewport.scale`), so a pinch is a new density, a new canvas and a new layout, once when two fingers let go on a phone and several times on the way back. A body took all of it for its own:

- its size was compared in pixels, so at 1.8 it had grown by 80 %, and it ran from the one size to the other for 330 ms, by paths, with every other body of the page;
- its size in dp is rounded to whole pixels of the new density, 300 dp to 300.2, and a body made for another size is another one: a new instance, its drips elsewhere, some ticks later. That is the late and strange rebuilding.

Now what a body remembers in pixels is carried over to the new density, and a length within a pixel of what it was is what it was (`SteadyDp`). Its brush is drawn larger or smaller until the next tick makes a sharp one: made at once for every body of a page
they stopped it.

| A pinch out to 1.8 and back, the demo's library | frames of over 16.7 ms | the longest work of a frame |
|---|---|---|
| Pixel 6a, Chrome, before | 44 of 118 | 304 ms |
| now | 16 of 184 | 109 ms |
| M1, headless, before | 40 of 146 | 126 ms |
| now | 13 of 209 | 74 ms |

What is left of the longest is Compose's own: the canvas made anew, and every word of the page set again.

**The keyboard.** On Android nothing was found: the canvas is not touched, and in the frames of a real keyboard over the demo's search no body blinks. Safari tells of a keyboard by a series of resizes of the visual viewport, and on each Compose gives the canvas its
size again, the one it has: twenty such events, twenty wipes, counted in Chrome with the events sent by hand. A canvas given a size is empty until the next frame. `steady-canvas.js` in the sample's page lets a size through only if it is another: twenty events, none.
**That this is the blink the owner saw is not shown yet**: the simulator's tools want somebody at the Mac.

- Rejected: keeping the old picture under the canvas: it hides the wipe and doubles the page's memory.
- It is Compose's to mend. Whether it is reported there is the owner's word.
- `PageScaledTest`: over six scales and back no body is another, in the browser's way of drawing and where a frame may wait, and in the very frame of a new scale each is drawn as it stands. It fails without either half.

- [x] in Chrome on the Pixel: a change of scale there and back
- [ ] in Safari in the simulator: not tried, its tools want somebody at the Mac; the owner's iPhone stands for it
- [x] in Chrome on the Pixel: the keyboard over the demo's search; from a field of its settings not tried
- [x] a test on the desktop that changes the density under standing bodies and counts the bodies built; the window's size alone was tried in Chrome by hand, and no body changes
- [x] the owner looks at it on their iPhone: the keyboard is well, the scale is not (iteration 2)

## Iteration 2, 2026-12-29: the owner's iPhone

Two recordings from an iPhone 17, Chrome over WebKit. **The keyboard: no blink.** The scale still showed two things, both seen in Chrome on the Mac as well once the Components page was tried in place of the demo's phone:

- **The drips of some bodies were drawn in and grew again**, for about half a second after each pinch. Iteration 1 let a body be a pixel off the size it had. A label was off by up to 3 dp of 174: in the browser Compose hints its glyphs, and a hinted glyph is a whole number
  of pixels wide, so its words have another width at every density. For iOS and macOS Compose asks for hinting with the note that it is ignored there; in the browser the text is FreeType's, and it is not. The desktop does ignore it, which is why `PageScaledTest` saw nothing.
  The kit's text in the browser now asks for no hinting ([`platformTextRaster`](../../mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/type/MutantLine.kt)), as the references are drawn. B-52's rule, that the kit leaves the
  platform's text settings alone, stands everywhere else.
- **The page jumped** when the new density came: a scroll is kept in pixels, so 200 dp down at 3 pixels a dp are 111 at 5.4. The sample's scrolls keep their place in dp (`steadyVerticalScroll`), in the frame of the change.

And Safari tells of every step of a pinch, where Chrome on Android tells once at its end: each made the canvas anew and laid the page out again. `steady-canvas.js` now holds these back until the scale has stood for 150 ms, and the browser scales the picture there is meanwhile.

| The Components page, a pinch out to 1.8 and back, M1, headless | before | now |
|---|---|---|
| bodies built for a scale | 63 | 0 |
| frames of over 16.7 ms | 64 of 185 | 4 of 229 |

`scripts/page-scaled.mjs` holds it, by the size and the place of every element Compose tells a screen reader of, in CSS pixels at six scales:

| | wider or narrower, at most | moved, at most | the canvas made in a pinch of 20 steps |
|---|---|---|---|
| before | 3.08 | 103 | 20 times |
| with the hinted text alone | 3.08 | 3.06 | once |
| now | 0.67 | 1.11 | once |

- Rejected: a wider allowance for a label's width: a body kept at 174 dp in a layout of 171 lies nearer its neighbour than the page puts it, and no number tells a hinted label from a changed one.
- Rejected: drawing the kept body narrower: its still layers are an image on whole pixels.
- Not done: the kit's own scrolls (a long menu, a dialog's text, tabs past the edge) still jump at another scale.
- The words in the browser lie a part of a pixel elsewhere than they did, everywhere on the page: nearer the design.

- [x] in Chrome on the Mac as an iPhone, the Components page and the demo: a change of scale there and back, no body another
- [x] the keyboard on the owner's iPhone
- [x] the scale on the owner's iPhone, after this: 2026-12-29, the pinch is even and the drips stay
