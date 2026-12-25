---
id: B-274
title: "A button becomes the dialog it opens"
status: open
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
