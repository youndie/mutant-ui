---
id: B-230
title: "Two bodies as one field: how surfaces join and part, a spike"
status: wip
priority: P0
size: M
stage: stage-8-morph
blocked_by: []
---

# B-230 — Two bodies as one field: how surfaces join and part, a spike

The owner, 2026-12-23: surfaces are to morph, different things growing together and tearing apart as liquid glass does in
iOS. What is taken from there is the behaviour: glass shapes in one container flow into each other when nearer than its
spacing, part again as they move away, and a new one comes out of its neighbour. The look is not: no refraction, no
blurred background. This kit's slime is flat, inked and dripping, and stays so.

The kit has half of it. A body is a distance field; its drips and bubbles join it by a smooth minimum (`smoothMin`), and
one contour is marched from the sum. The venom moves a selection by tentacles that catch, flow and let go. But each body
has a field, an outline and a layer of its own, so two that touch today overlap as two stickers.

- **The direction**: d = smoothMin(a, b, k) over the two bodies' own fields, each taken at its place, and one contour from
  it. A field is built once per tick as now; while the bodies move only the join is computed again.
- **A first probe, 2026-12-23** (the M1, JVM; [the run](../../logs/b-230/2026-12-23-field-join.log),
  [its source](../../logs/b-230/ScratchMorphProbeTest.kt.txt)), 120 × 48 and 56 × 48 dp side by side:
  - they become one between 12 and 10 dp apart at k = 16, and between 16 and 14 at k = 24; bodies apart by k or more are
    as they were;
  - the area inside grows by at most 1.8 % (k = 16) and 3.6 % (k = 24), with no step at the join;
  - a joined frame (both fields resampled on one grid, marched, smoothed) takes 0.30–0.34 ms, against 0.75–0.78 for the
    two bodies' own frames. At B-49's factor of 2.7 that is about 0.9 ms on the Pixel 6a, an estimate.
- **Questions, with their thresholds, before the spike's first number:**
  1. **Does anything show as a join begins?** A body joined to one out of reach against the body alone: no pixel more than
     32 levels apart on the JVM. The probe's shared grid does not promise it (its reading of this was no measure); a join
     on one body's own grid, or in the shader with each field on its own, may.
  2. **What stands past a field's edge?** A grid ends 7 dp past the slot's sides, so bodies 14 dp apart do not meet. The
     rounded box's distance continues it, or the grid grows (`FieldCache.pad`, B-97): green if the contour is the same to
     0.1 dp and a resting body pays nothing.
  3. **What does it cost?** A pair moving on every frame: at most 2 ms of the main thread a frame on the Pixel 6a natively
     and in its Chrome, and on the iPhone at 120 Hz; a group of five, at most 4.
  4. **What does it allocate?** The probe makes new arrays every frame: none after the first in the built form.
  5. **Paths or the shader**, per host. Each smooth host needs one that is green in 1 and 3.
- **Kill.** If 1 is red both ways, a group draws its members jointly from the start, joined or not, and takes the
  difference as a recorded departure. If 3 is red on a host, that host joins at the hot tick, 12 a second, and the owner
  sees it before it ships.
- Rejected:
  - **a blur and a threshold over the bodies** (the venom's goo): it rounds away the wobble, the drips and the mosaic of
    both bodies whole, needs a layer the size of the group on every frame, and Android has it from 12 only;
  - **interpolating one outline into another**: two outlines cannot become one without a cut.

- **How it is asked, written 2026-12-23 before the built form's first number.** Two routes, side by side:
  - **Paths, each body on its own grid.** Where another body is in reach, a body's nodes take smoothMin(a, b), b read
    between its own nodes; out of reach they are the body's own, to the bit. Each body draws its side of the line a = b: its
    fill reaches k/4 + 2 dp into the other's, its outline ends at the line.
  - **The shader**, both fields as textures and the join worked out in the pixel, its distance divided by its slope.
  - Eight pairs of bodies (cards, buttons, chips, with their mosaics), on four sides and a corner, at fractional places, k =
    16 and 24, at 1 and 2.625 pixels a dp. Fill, highlight and outline are drawn; the flow lines and the still layers
    belong to each body and do not take part.
  - Question 1 also over an approach in 0.25 dp steps, from out of reach until the loops meet: what a step changes in the
    standing body. **The control** is the first probe's shared grid, which must come out red.
  - Question 3 on this Mac's JVM, in its Chrome and on the iOS simulator. No phone is connected, so for a phone the answer
    is grey, whatever the estimate.

- AC: a verdict a question, green, grey or red, with logs; a decision in the research document naming the route a host.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Random.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyShader.kt`
