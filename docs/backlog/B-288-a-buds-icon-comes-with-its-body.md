---
id: B-288
title: "A bud's icon never stands without its body"
status: open
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-288 — A bud's icon never stands without its body

Seen in the new demo ([B-283](B-283-the-demo-of-joining-bodies.md)) in a browser tab that drew slowly: the round button's actions were on their way, and two of the three icons stood in their places with
no body under them, the third over half of one. A moment later all three were whole.

In the browser a body is built between frames, and a bud waits for its own before it sets out (`MutantBud`). The words and the icon seem to keep to another time and to come by the clock, whether the body has set
out or not. Where builds are quick, as on the M1, the two agree; on a phone they need not.

- **To find first**: what brings the icon in, and whether a film of the continuity gate with late builds shows it: "a speed dial opens", the browser's way, builds some frames late.
- **The decision.** What stands on a body comes once that body is home, however late it was built.
- AC: with builds up to twelve frames late no icon or word of a bud is drawn before its body is home, held by a test that fails without the change; no golden moves.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantBud.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt`
