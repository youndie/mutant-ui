---
id: B-270
title: "A test runs past its minute on the runner and holds up publishing"
status: done
priority: infra
size: S
stage: stage-7-smooth
blocked_by: [B-251]
---

# B-270 — A test runs past its minute on the runner and holds up publishing

`publish` failed at `ce1fa447`, `f9b6e456`, `4e0cb658` and `de2d607c`, each time by one test: `DrawnTimeTest`'s `a body that has just cooled is built anew and never steps back` ([B-251](B-251-a-new-instance-does-not-step-back.md))
ran past the minute `runTest` gives a test body. It asserts nothing about time and passes on a developer's Mac, where the longer of its two bodies takes 35 s. The macOS job of a pull request is
paused, so nothing showed it before the merge. The last snapshot is of `a3a67201`, 2026-12-24. Runs at `44e74432` and `f64fb42b` failed for another reason, a server that gave no JDK.

- **The decision.** A scene for every four presses in place of one for all sixteen, so each has a minute of its own.
- Rejected: a longer limit, which hides the next slow test; fewer presses, which checks less.

- AC:
  - the same sixteen presses are made in both ways of drawing, with the same waits and the same rule
  - the faults the test caught before it still catches
  - `publish` passes on `main`
- Anchors: `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/surface/DrawnTimeTest.kt`

## Result (2026-12-25)

Four scenes of four presses in each way of drawing, eight test bodies in place of two. Each scene stands, before its first press, for as long as the presses before it took, less whole turns of
2 000 ms, in which frames of 16 ms and both ticks come round together: so every press falls at the phase it had.

- **That was needed.** Without it the split test passed with a fault the whole one catches, a body that asks the time of the instance alone (B-251's own): it shows at the press at 7 152 ms, and scenes that
  start at nought never came to that phase. With it the fault shows at the same press, at 5 152 ms. The other fault tried, a drawn time that is forgotten, is caught by both.
- The longest body, as the browser draws, took 35.4 s on the Mac in one run and the longest of its four takes 15.8: 60 s are nearly four times that. All of them together take 67 s for 43.
- The last criterion can be seen only after the merge: `publish` runs on `main` alone.
