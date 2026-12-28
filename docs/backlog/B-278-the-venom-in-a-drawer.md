---
id: B-278
title: "The venom runs down a drawer without a long frame"
status: open
priority: P0
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-278 — The venom runs down a drawer without a long frame

On the JVM the venom going to another row of a drawer takes a frame of 42 to 54 ms, 40 of them in 33 visits of
[B-219](B-219-the-baseline-on-every-platform.md)'s round, all of it the event thread's own work. A segmented button has three such
frames of its own work and a menu none. So it is likely the drawer's body or its rows, not the venom.

**On the Pixel 6a it is the largest single cause of red** (round two): 98 of its 331 long frames, one in nearly every gesture, 81 to 87 ms at worst; on the JVM 34 of 79.

- **To find first**: a profile of the frame, beside the same of a menu.
- AC: `:sample:motionBench` on the M1, three runs, and natively on the Pixel 6a: `Venom` held; no golden moves.
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/components/MutantNavigationDrawer.kt`
