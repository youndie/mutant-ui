---
id: B-225
title: "A body whose size changes on every frame keeps its shape"
status: open
priority: P1
size: M
stage: stage-7-smooth
blocked_by: [B-236]
---

# B-225 — A body whose size changes on every frame keeps its shape

Research D17 rests on a size change being a discrete event: a new label, a new value. A window dragged by its corner, a
consumer's `animateContentSize`, an expanding card and an on-screen keyboard change it on every frame. Then each frame is
a new instance with a cold field: every flow line moves (§1.10), and a first frame costs ten times a warm one, 5.8 ms for
a card on the M1 (B-06). In the browser the body draws its old size until the new one is built (B-162). The kit's own
pulled tongue avoids it by building once a hot tick and stretching between.

- **The decision.** While a size is moving, the body keeps the instance it has and its field is stretched to the slot,
  corners kept, as [B-236](B-236-one-body-becomes-another.md) draws a body on its way to another; when the size has stood
  for a tick it goes over to its own instance by the same move. A single change stays D17's: the instance is new, and the
  way to it is B-236's instead of a cut.
- Since [B-236](B-236-one-body-becomes-another.md) a single change goes over only for a body under a `MutantMorphKey`, in a group: the
  layers it needs are kept only there. This item takes it to every body. Under a key a size that moves every frame
  starts the way anew each frame, and the body lags behind its slot.
- Rejected: generating on a coarse grid of sizes, which D17 rejected and which still jumps at each step.

- AC:
  - a card dragged from 200 to 400 dp over 60 frames builds at most 2 instances, and no flow line or drip moves further in
    one frame than the edge does
  - the drips keep their length and the outline its width at every size
  - at rest at the final size the body is the generator's own, to the bit
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`
