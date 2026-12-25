---
id: B-274
title: "A button becomes the dialog it opens"
status: done
priority: P2
size: L
stage: stage-8-morph
---

# B-274 — A button becomes the dialog it opens

From [B-238](B-238-components-that-morph.md). A dialog tunes in at the middle of the screen, wherever it was asked for.

- **The decision.** A dialog may be given the `MutantMorphKey` of the body it comes out of. That body runs into the dialog's
  window over 330 ms, and back as it closes. By default it tunes in as now.
- **The trap.** The dialog is in the page's root, but has a clock of its own while the page's is held, and stands outside of the
  page's group. What the first body showed has to be handed over the two clocks, with its place on the screen.
- Rejected: the page's clock running under a dialog, which D7 and the design's own hold are against.

- AC:
  - strips there, back and turned back half-way, looked at in both themes
  - in the continuity gate with no cut but B-236's
  - without the key no golden and no parity cell moves
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantDialog.kt`, `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantMorphKey.kt`

## Result, 2026-12-25

`MutantDialog(…, from = key)`. The window runs out of that body's place and shape over 330 ms and its words come with it whole; set
false, it runs back over the scrim, which lightens in its 200 ms.

- **Both stay laid out, one shows.** The button keeps its place, its semantics and its focus; it is only not drawn while the dialog
  stands for it. So nothing under it moves, and focus goes back as before.
- **Two clocks.** What the one shows is told by the other's time and place: the way it has gone, its pour, its heat. The screen is held
  while the dialog is open, and goes on as it begins to close, for the button is on the screen's clock.
- **Over the scrim.** On its way home the button is recorded into a layer, which the dialog draws between the scrim and the window.
- **A clean frame had no shape to run by.** Its plain rounded rectangle is one, made only for a dialog given a `from`. Every other
  clean frame stands as it did.
- **The pour ends with the way.** A pour over a body of the window's height takes up to 620 ms, so the words came over a fill still
  running down. In such a window it takes the way's 330 ms at the most. The number is ours.
- **Where it tunes as before**: no body with the key, one that is disabled, a frozen clock. Where the body goes away meanwhile, the
  window steps out by itself. Under reduce motion the one stands for the other at once.

Faults of the first version, found on the strip and by the tests: the window's own mosaic, which it does not draw at rest, showed as it
left; under reduce motion the button never came back; opened again after the button had gone, the window was not drawn; with the
button gone it was cut in one frame instead of stepping out.

Tests: `DialogFromBodyTest`; "a button becomes a dialog" in the continuity gate with B-236's cut alone, and with cassettes 1, 2 and 3;
`MoveCompositionsTest`. Looked at frame by frame in both themes: there, back, turned back half-way each way. Not looked at in a browser's
window or on a phone. Eleven mutants by hand, each killed.
