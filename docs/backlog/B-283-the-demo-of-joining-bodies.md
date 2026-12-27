---
id: B-283
title: "The demo shows bodies that join, wherever it is shown"
status: open
priority: P2
size: L
stage: stage-8-morph
blocked_by: []
---

# B-283 — The demo shows bodies that join, wherever it is shown

The owner, in chat on 2026-12-28: «переделать дэмо со слипающимися компонентами (везде, на gh, на kotlin.website)». Bodies that flow into each other, bud and
become one another are what this kit has and no other does, and the demo has none of it: no `Demo*.kt` uses `MutantMorphGroup` or `MutantMorphKey`. Whoever wants to see it
has to find its section on the Components page or know of `?scene=Morph`. The README's pictures and kotlin.website show the design's screens from before the morph.

- **The decision.** The demo app itself is rebuilt around joining, each case where a user of such an app would meet it, with what the kit already has:
  - the library's FAB is a `MutantSpeedDial`, its actions budding out of it (B-271), and lifts and joins the snackbar (B-272);
  - its search opens out of an icon button (B-273);
  - the erase dialog comes out of the button that asks for it (B-274);
  - neighbours that belong together stand in one group: the chips of the filter, a recording's transport buttons;
  - a card of the library becomes the recording it opens, if one body can go over to another screen's: to be read first, and left out if it cannot.
- **Everywhere it is shown**, one app and not a copy for each:
  - GitHub Pages: the demo's three phones and `?scene=app`; the README's two pictures, and one that moves, as a join is not seen in a still;
  - kotlin.website: the live demo is an iframe of `?scene=app` and follows by itself; its stills, its recording and its words are the site's own files and are made anew, by a
    pull request there after the Pages are deployed.
- **What stays**: the design's screens as references. The fixtures that hold the kit to them draw their own scenes; where the demo and the design part, that is a departure (D20),
  recorded.
- Rejected: a page of its own for the morph in the embed: it exists as `?scene=Morph`, and shows bodies, not an app; joining on every body: clean text stands between them, and
  what always joins says nothing.
- **Pace.** In the browser a joined body is drawn by paths, on the page's one thread, until [B-234](B-234-the-joined-body-by-the-shader.md). It does not block this item, but the
  site is opened on phones: each case is read on the Pixel in Chrome, and one that stutters waits for B-234.

- AC:
  - the owner opens the demo in the window, on Pages and on kotlin.website, and says that it is what was asked for
  - from the first screen, with no instructions, a tap shows bodies joining or budding
  - `?scene=app` fills 390 × 844 as before, and B-213's test is green; every screen is reached and works under reduce motion and right to left
  - the README's pictures and the site's stills and recording are of the new demo
  - each new motion is in the continuity gate, if it is not there already
- Anchors: `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoApp.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoLibrary.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoRecording.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoAppScene.kt`, `README.md`
