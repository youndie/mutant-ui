---
id: B-278
title: "The venom runs down a drawer without a long frame"
status: done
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

## Found and mended, 2026-12-28

**It was the body, built again.** The window the venom lands as was in the drawer's clean zone, and the zone is part of what a body is built from (`textZone`). The window springs as
it lands, so the zone was another on every frame of the spring, and so was the drawer: 212 × 834 dp of field built whole in the frame some nine times a run, 16 to 44 ms each. The
frame in which the venom sets out had one more, as the window goes to its new row at once.

- **A drawer's zone is its rows**, whichever is chosen, and does not change at all. At rest nothing of its picture depends on the zone: the body has no flow lines, no edge mosaic and
  no dead pixels.
- **A menu and a segmented button had the same.** Their picture does depend on the chosen row's place, so the window stays in the zone, as it is laid out and not as it springs: one
  other body a pick.
- `VenomBodyStaysTest` counts the bodies built in the frame over two runs: a drawer 1, a menu 1, a segmented button 5, its boil phases among them. Without the change 32, 25 and 32, and all
  three fail.

On the M1's JVM in a window, three runs of eleven visits ([logs](../../logs/README.md)): in 33 runs of the venom down the drawer no frame has more than 12.2 ms of work. `Venom` is held,
longest 45 ms from 57 and 0.70 % missed from 2.16. The host holds 19 kinds of 20.

- [x] three runs on the M1: `Venom` held
- [x] natively on the Pixel 6a, three runs of eleven visits at `a81af59b`: `Venom` held, longest 34.5 ms from 5 T and 0.88 % missed from 4.96 (`logs/b-284/`, `-pixel-6a-main-*`)
- [x] no golden moved
