---
id: B-242
title: "The old screen leaves through a mosaic"
status: done
priority: P1
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-242 — The old screen leaves through a mosaic

The owner, 2026-12-23, on [B-229](B-229-which-steps-of-the-design-stay.md): the old screen goes through the 8 dp mosaic for 80 ms, as any body leaves, not in one
frame ([B-180](B-180-a-screen-tunes-in.md), the designer's answer 2).

- **The decision.** `MutantScreen` keeps the slots and paints its bodies registered for their tune-in, takes the old
  content out of the composition at once as now, and draws those slots' 8 dp mosaic for 80 ms. Words and icons go in the
  first frame. Nothing old stays composed, so nothing of it takes a press or is read out.
- **The new screen's steps start when the mosaic ends**, so no frame mixes the two screens (B-180's rule stays). The whole
  change is then 400 ms where it was 320, and the new words come about 80 ms later. That is designed here (D15) and shown
  to the owner before it merges. The pill, the bar and the chip start in the pick's frame as now.
- The new content is composed in the pick's frame, under the mosaic, so its bodies are built by the time they show.
- A pick during a change: the mosaic is of what is drawn at that moment; a screen still at its own mosaic hands over to
  the next with no second leaving.
- Under reduce motion and on a standing clock the new screen stands at once.
- Rejected: both mosaics together, two patterns over each other in one place; keeping the old content composed for 80 ms
  (`MutantAppear`'s way), which doubles what is composed in the dearest frame.

- AC:
  - for the navigation bar, the tabs and a chip: the 8 dp mosaic of the old slots from the pick's frame to 80 ms, then the
    new screen's own steps; no frame with both, and none empty
  - three picks within 200 ms leave no old slot behind and end on the last
  - the pick's frame costs no more than before, within the bench's noise
  - `ScreenTunesInTest` and the demo's test are rewritten to the new times, with this item named
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantScreen.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyTransitions.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/ScreenTunesInTest.kt`

## Result (2026-12-24)

- **`MutantScreen` remembers what it showed** (`MutantOldScreen` in `MutantScreen.kt`): in the composition that sees the new screen it
  reads where the old one's bodies are drawn, what of each is to be seen, and their paints. It keeps nothing else, so the old
  content is let go of at once. The new content is composed in that frame and drawn into an empty clip while it waits.
- **The times**, from the pick's composition: the old mosaic to 80 ms, the new screen's 16 dp mosaic to 186.7, its 8 dp one to 293.3,
  then the screen with its words. In 16 ms frames its words come at 304 ms, where they came at 224.
- **A pick while the old screen leaves** changes only who comes after it. A pick while the new one is a mosaic gives the next one's 16 dp
  mosaic in the same frame. A screen with no body in it has nothing to leave, and the next begins at once.
- **A body scrolled out of sight, or in a `MutantAppear` that has already stepped out**, leaves no mosaic; one cut by its scroll leaves
  one cut the same way.
- **One host for one place.** `MutantScreen` cannot know what another one showed. The demo had one in each tab, so its tabs went on
  cutting; it has one now that moves from tab to tab, as its navigation bar does (`DemoStage` in `DemoApp.kt`), and a second over the
  bar for the library's button and the recording's message. The message came before the recording it speaks of; it comes with it now.
  The KDoc says it for a consumer.
- **A body without a key inside a `MutantScreen` has another seed**, so another shape, than before this change: its place in the
  composition moved.

Designed here (D15): nothing beyond the decision's 80 ms and 400 ms.

**The pick's frame costs about 1.5 % more**, a little outside the bench's noise. Ten bodies, off screen, the old and new hosts in turn in
one process, 60 picks each: 24.33 ms before, 24.68 after, 24.18 for the old host measured a second time (medians; p90 29.2, 29.8 and 29.0).
The next frame went from 0.71 to 0.99 ms. An 8 dp mosaic has four times the blocks of a 16 dp one; the old screen's own cost is
the reading of its slots.

**The owner has seen it**, 2026-12-24, the bar and the tabs beside the old way at full speed and at a quarter, and with the cost above
said to merge it at 400 ms.

Looked at: every step of the bar, the tabs, a chip and a recording opening, in both palettes, and three picks in 176 ms. No phone and
no browser has shown it.

**Tests.** `ScreenTunesInTest` reads whose mosaic stands by the cards' widths, frame by frame, for the bar, the tabs and a chip at two
densities; and has the three picks, a new screen laid out elsewhere, a cut and a stepped out body, a screen with no body, and a
change under reduce motion that must not play later. `DemoScreenTunesInTest` reads the same in the phone. The continuity gate's cut
for this movement names the four steps, its allowance as it was. Twelve mutants by hand, all killed; one lived at first, reduce motion
kept from the host, and has a test of its own.

**Not covered:** the demo's navigation bar still goes in one frame as a recording opens: it is not a screen's content.
