---
id: B-260
title: "The desktop suite keeps nothing from one test to the next"
status: done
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

## Result (2026-12-25)

**It was the kit's.** `MutantText` shares one `TextMeasurer`, with up to 512 layouts, among the labels of one font resolver, density, direction and
locale ([B-164](B-164-the-kits-text-layouts-kept.md)), and the map of them only grew. Every scene has a font resolver of its own, so each test left its
labels' layouts behind. An application leaves them for each window it closes, and for each density a window goes through.

| At the end of the suite, by a histogram of the live heap | Before | After |
|---|---|---|
| measurers kept, one for each scene there was | 3 889 | 1 |
| text layouts, each with a Skia paragraph outside the heap | 36 257 | 2 |
| left after a full collection, the first and the last of 13, a minute apart | 48 and 157 MB | 26 and 43 MB |
| the most left after one from the third on | 172 MB | 61 MB |

- **A measurer is kept while a label uses it, and of those that none does, the last one alone.** A screen that gives way to one with no label finds its
  layouts when it comes back, which B-164 is for; a closed window leaves one window's worth at most.
- Rejected: the few last used, whoever uses them, as a page with more windows than that would lay its labels out anew at each composition; and a map of
  weak references, which common code does not have.
- **What is left** is the JVM's own (classes, method handles) and the pictures of the test that runs at that moment, which come and go. Nothing else of the
  kit's grows. The browser's pool of bodies (B-156) is not used on the desktop; it holds 48 at most.
- The heap still fills to its 512 MB before a collection, as the collector lets it; what counts against the limit is what stays after one.

Tests: seven in `SharedMeasurersTest`, on windows opened and closed, zoomed, and left without a label. Seven mutants by hand beside a green control, all killed,
two of them by a test and an assertion added for them. What a label's use costs in composition, one more remembered object, is not measured, nor is the memory of
a page in a browser.
