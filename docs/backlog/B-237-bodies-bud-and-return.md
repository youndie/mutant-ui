---
id: B-237
title: "A new body buds from its neighbour and returns into it"
status: open
priority: P1
size: M
stage: stage-8-morph
blocked_by: [B-232]
---

# B-237 — A new body buds from its neighbour and returns into it

What comes from nowhere today comes in mosaics (B-179). In a group it need not: a new body can leave its neighbour as a
drop leaves the slime, and a leaving one can be taken back.

- **The decision.** Inside a [`MutantMorphGroup`](B-233-mutant-morph-group.md), `MutantAppear` buds instead of tuning in
  when a member stands in reach of the place, or `from` names one: the body starts inside the neighbour, runs to its slot
  on the slide's curve joined by a neck, and the neck tears by [B-232](B-232-the-life-of-a-neck.md)'s rule, or stays if
  the slot is within the spacing. Leaving is the same backwards. Several from one start 40 ms apart, the brief's cascade.
- With no neighbour in reach it tunes in as now: the two ways in are the kit's only ones.
- The slot is laid out from the first frame, so nothing around it moves; words and icons come once the body is home, and
  the target takes presses from then, as a tuning body's does.
- A group that starts composed with its members does not bud them.

- AC:
  - one body splits into four and takes them back: strips at 60 Hz looked at, one contour until the first tear
  - ink appears only from the neighbour's edge outwards (B-228's fourth rule)
  - turned back at any moment it returns from where it is; removed from the composition outright it goes as today, and the
    KDoc says so
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt`
