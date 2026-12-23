---
id: B-236
title: "One body becomes another"
status: open
priority: P1
size: L
stage: stage-8-morph
blocked_by: [B-231]
---

# B-236 — One body becomes another

A button that opens a sheet, a chip that grows into a card, a tongue that becomes a pill: today one leaves and the other
tunes in, or the component hand-crafts it (B-105, two bodies under each other and a fade). Liquid glass gives both shapes
one identity and moves the material between them.

- **The decision.** `morphKey`: when a body with a key leaves and one with the same key comes in the same group, or a
  surface is given another slot, the shape goes from the one to the other over 330 ms on the slide's curve. The field is
  between the two fields, a to b, each stretched to the slot of the moment with its corners kept, so the outline is one
  at every moment, whatever the two shapes. The drips of the first are drawn up in the first half and the second's grow
  in the second; mosaic, speckle and dead pixels change over at the middle on a tick; the fill pours if it differs.
- **Words do not morph** (they are never scaled or damaged): the old leave at once, the new come with the body whole.
- It answers a size change too ([B-225](B-225-a-body-whose-size-moves.md)).
- Reversed half-way it goes back from where it stands. Under reduce motion the second body stands at once.
- Rejected: scaling a picture of the first body: its outline, drips and speckle would stretch; Compose's shared element
  transition, which moves and fades two layers and knows nothing of a shape between.

- AC:
  - FAB to card, chip to card, button to sheet window and back: the contour is one closed loop at every frame and moves at
    most as far as the curve allows (B-228)
  - a mid-way reversal at any frame does not jump; at the end the body is the generator's own, to the bit
  - a pair of keys that differ in everything (round to square, 48 to 360 dp, lime to dark) looked at frame by frame
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyTransitions.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`
