---
id: B-231
title: "The generator joins fields"
status: open
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-230]
---

# B-231 — The generator joins fields

The geometry of [B-230](B-230-two-bodies-as-one-field.md)'s route, Compose-free, in `gen/`: several fields at their places
in, one field and its contour out.

- **The decision.** The join is by the distance between bodies, not by their drips. A drip that reaches the body below
  runs into it with the small blend the generator gives a drip; the wide neck grows only where the slots themselves are
  near. Without that a column of bodies would weld and tear at every drip, 8 times a second, B-84's webs at full size.
- The neck never enters a clean zone (D5): where a zone lies in its reach, the blend falls to nothing at the zone's edge.
- Three bodies in reach join pairwise in an order that does not depend on the order they are given in.
- A body with nobody in reach is not joined at all: its frame is the generator's, to the bit, so no golden moves.
- The buffers belong to the group and are reused.

- AC, by property tests in `commonTest`, on every target:
  - over gaps from 40 to −10 dp in 0.25 dp steps and over all four sides and corners, the contour moves at most 1 dp a step,
    the join itself aside, where a neck starts at no more than the width B-230 chose
  - swapping the bodies gives the same contour; far from the neck each contour is its body's own
  - no point of the neck in a clean zone; no open loop (B-97)
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Frame.kt`
