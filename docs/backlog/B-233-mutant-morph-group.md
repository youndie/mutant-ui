---
id: B-233
title: "MutantMorphGroup: the bodies inside flow into each other"
status: open
priority: P1
size: L
stage: stage-8-morph
blocked_by: [B-231]
---

# B-233 — MutantMorphGroup: the bodies inside flow into each other

The public way in: a container whose bodies join when they come near.

```kotlin
MutantMorphGroup(spacing = 16.dp) {
    MutantIconButton(…)
    MutantButton(…)
}
```

- **The decision.** The group draws; its members report. Every `MutantSurface` inside gives it a slot, a frame, a look and
  coordinates, as a tuning host is told today (`LocalMutantTuneBodies`). A body with nobody in reach goes on drawing
  itself. A pair in reach is drawn by the group, behind the members' content, once, and the bodies draw nothing.
- **What does not change**: layout, the slot, the touch target, the order of focus, semantics, the clean zone. A neck takes
  no space and no press (D5). Outside a group nothing changes at all.
- **What it has to stand with**, each a test: members moved by layout, by `Modifier.offset` and by a layer; a scroll and a
  lazy list, whose items come and go; a clip between a member and the group (a clipped member does not join across the
  clip); a member off the window (B-87); the pool (B-156); the keyframe loss, which takes the group as one body (B-48);
  a held, paused or frozen clock; right to left; a group in a group (the inner one is its own).
- At rest a joined pair is a function of the tick and is built ahead and drawn as an image, as a body is (B-75, B-82).
- **From [B-231](B-231-the-joined-field.md)**: a member's `FieldCache.joinRadius` is set before its frame is built and makes
  another grid, so a body that enters a group builds its static layers again; `FieldJoin.join` answers false for a body
  nobody changes, which then draws its own frame. Draw every fill first and every outline after: a fill goes on under its
  neighbour's. One `FieldJoin` serves one group on one thread.
- Rejected: joining every body of a screen by default: cards in a list would weld; a modifier on each body, which leaves
  nobody to draw what is between two.

- AC:
  - two buttons in a row brought from 40 dp to touching become one body with one outline, and apart again
  - in the frame a pair goes over to the group and back, nothing changes but what the neck changes
  - at rest a joined pair asks for no frames beyond its ticks
  - every case of the list above has its test; the API dump and the KDoc say what a consumer keeps in the group
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt`
