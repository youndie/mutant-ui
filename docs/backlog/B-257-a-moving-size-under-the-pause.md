---
id: B-257
title: "Under reduce motion a moving size does not redraw the body anew"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-225]
---

# B-257 — Under reduce motion a moving size does not redraw the body anew

[B-225](B-225-a-body-whose-size-moves.md) stretches a body while its size is on the move and gives it an instance of its own once
the size has stood for a tick. Under reduce motion, and wherever the clock stands, it does neither: each size is a new
instance in its own frame, as [D17](../research/research-architecture.md) had it. For one change that is right. For a window
dragged by its corner it is a new set of flow lines and drips on every frame, which is the most motion the kit can make, shown to
the one who asked for none, and a cold build each time.

- **The decision.** Under the pause the body keeps its instance, stretched to the slot, while the size moves, and takes its own
  in one frame when the size has stood. Nothing runs. How long it has stood cannot come from the kit's clock, which stands:
  count the frames of the draw that find the size unchanged, asked for only while it is unsettled.
- Rejected: reading the system's time (D6).

- AC:
  - under reduce motion a card dragged from 200 to 400 dp over 60 frames is drawn from at most 2 instances
  - a single change still shows its own instance at once
  - at rest nothing asks for a frame
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MorphTurn.kt`
