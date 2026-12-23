---
id: B-248
title: "Refreshing again while the pill stands grows the tongue out of it"
status: open
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-228]
---

# B-248 — Refreshing again while the pill stands grows the tongue out of it

[B-228](B-228-the-continuity-gate.md)'s gate found it: the pull-to-refresh turned back. When refreshing ends the tongue becomes the
«ОБНОВЛЕНО» pill over frames ([B-105](B-105-tongue-becomes-the-pill.md)); when it starts again within the pill's second, or a finger pulls again,
the pill is replaced by the tongue in one frame (up to 41 px of ink), its words with it.

- **The decision.** The same morph run back: from the picture shown, the pill grows into the tongue as the gap glides open, its
  label giving way to the other. One value goes between the two, so a turn at any frame goes on from there (B-171).

- AC:
  - refreshing ended and started again at every frame of the pill's second, and a pull begun in it: no frame leaps further than
    the glide allows; the gate's `B-248` line is gone
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantPullToRefresh.kt`
