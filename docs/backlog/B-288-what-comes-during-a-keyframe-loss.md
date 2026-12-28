---
id: B-288
title: "What comes or moves during a keyframe loss keeps its body"
status: done
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-288 — What comes or moves during a keyframe loss keeps its body

Seen in the new demo ([B-283](B-283-the-demo-of-joining-bodies.md)) in a browser: the round button was pressed while a keyframe loss ran, and two of its three actions stood as bare icons, the third over the
lower half of its body, cut along the edge of the band.

While a loss runs, the bodies under its band are cut out of the screen and the band shows them from a snapshot taken as it began (`moshBehind`, `MoshScene.cutPath`); the words and icons stay live. A body that
was not there then is in no snapshot, so its icon stands alone until the band has recovered, up to 1.4 s, once in nine. One that has moved since, as a button a message lifts, leaves its body behind.
[B-198](B-198-the-keyframe-loss-ends-on-a-screen-change.md) ended the loss for a change of the whole screen and for nothing smaller.

- **The decision.** A body the snapshot does not have where it now stands is not cut by the band: it draws whole, over it. The rest of the band goes on.
- Rejected: ending the loss at each such change: a list row, a tooltip or a badge would end it as well, and it would hardly ever be seen.

- AC:
  - a body that comes during a loss, by a bud, by tuning in or in one frame, and one that moves, are drawn whole at each of its steps, held by a test that fails without the change
  - a loss over a page where nothing comes or moves is as it was: no golden moves
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt`

## Done, 2026-12-28

- As a loss begins it notes where each body stands. One it did not note, or that has gone more than a pixel from there, is not cut by the band and draws whole over it (`MoshScene.holds`).
- **A scroll is left as it was**: a body inside a container that scrolls keeps the band's picture wherever it is carried, as B-198 and the KDoc have it. A row that a list brings in meanwhile is new, and draws whole.
- **The band keeps its ghost**: where a moved body stood, its broken picture stays until the band recovers, as everything there does.
- `KeyframeLossComersTest`: a body that comes in one frame, tunes in, buds, or is moved by the layout or a layer, at five steps of a loss. Before, all but four of 5 520 px inside one that had come were wrong.

- [x] what comes or moves is whole at each step
- [x] no golden moved, and a body that stays is broken as before
