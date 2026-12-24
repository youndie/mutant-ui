---
id: B-260
title: "The desktop suite keeps nothing from one test to the next"
status: open
priority: P2
size: M
stage: stage-7-smooth
blocked_by: []
---

# B-260 — The desktop suite keeps nothing from one test to the next

Found by [B-247](B-247-the-menu-tunes-in.md), 2026-12-24: `:mutant-core:desktopTest` runs in one process with the default heap of 512 MB, and ran out of it at 583
tests, in `RightToLeftSweepTest`, which was not at fault. A new test's unclosed scenes were, and closing them made it green.

Little is left even so. By the garbage collector's log, what stays after a collection grows from 52 to about 190 MB over the run, and the peak is 475 to
498 MB. Something is kept from one test to the next; what, is not known.

- **The decision.** Find what is kept, from a heap dump at the end of the suite, and let it go. If it is the kit's (a pool, a cache, a registry), it is
  a leak on a page that lives long, and that is the more important half.
- Rejected: a larger heap, which hides both; more processes, which was tried in [B-228](B-228-the-continuity-gate.md): four at once, a slow test passed its time limit.

- AC:
  - what grows is named, with its size, and whether it is the kit's or the tests'
  - what stays after a collection at the end of the suite is within 30 MB of what stays after its first tests
- Anchors: `mutant-core/build.gradle.kts`, `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`
