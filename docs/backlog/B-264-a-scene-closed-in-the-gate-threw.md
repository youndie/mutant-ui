---
id: B-264
title: "Closing a filmed scene threw once from inside Compose"
status: done
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-264 — Closing a filmed scene threw once from inside Compose

In one full run of [B-256](B-256-a-body-keeps-its-necks-as-it-changes.md)'s branch (2026-12-24, `6867c979`) `Continuity1Test` failed with
`IllegalArgumentException: LayoutNode 2149 not found in RectList`, thrown by `RectManager.remove` from `LayoutNode.detach` as `film` closed its
scene. No picture was wrong. An application that takes a screen away would crash where the test did.

- **What is known.** It was one run. That commit had a group that placed itself again without end while a body was on its way, which is mended
  since; whether the two are one fault is not shown. Afterwards the gate passed four times, and the 13 movements of that test, filmed
  at random in four processes for a minute each way, did not throw once: 647 films with the fault put back, 631 without it. The full run
  had the browser's tests beside it, these had not.
- **What is not known.** Which movement it was: the test does not say.
- **The decision.** The gate names the movement and the take when a film throws, whatever it throws. Then the films are run beside a load
  until it comes, or for an hour; if it comes, a node that is placed or moved during the close is looked for on our side first.
- Rejected: catching it in `film`, which would hide a crash an application would have; running a failed gate again until it passes.

- AC:
  - a film that throws names its movement and its take
  - the cause is found, and mended here or written up as Compose's; or an hour of films under a load has none, and the item says so
- Anchors: `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/ContinuityTest.kt`,
  `mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/Film.kt`

## Result (2026-12-25)

The cause is a race inside Compose, and only a test can lose it. Compose 1.12.1 tidies the list of a scene's rectangles 16 ms after a layout, and it does that
on the UI's thread, whatever thread the scene is drawn on. The gate drew and closed its scenes on the test's thread. A scene closed while the tidying
ran found the list being moved under it. An application's scene is composed, drawn and closed by the UI's thread, so there the two cannot meet: no application would have crashed by this.

- **Seen without the kit.** A scene of plain boxes, 4 000 of them on screen, closed by the test's thread as the UI's thread is let go on to the tidying,
  threw the same `LayoutNode … not found in RectList` from the same `RectManager.remove` in 23 of 206 closings. With nothing arranged it is rare: once in some
  240 closings of a scene of 8 000 boxes. That fits one failure in a full run, and none in 1 278 films without a load. Which movement it was does not matter.
- **Mended**: a film, a `MorphStage` and every other scene a test makes by hand live on the UI's thread (`onUiThread`), and a test holds
  new ones to it. It is not caught anywhere, nor tried again.
- **A film that throws names its movement and its take**, whatever it throws.
- **Found on the way: a crash could pass the gate.** What a component throws when it is composed again, or in an effect, Compose prints, and the scene goes on
  showing its last picture. The film saw a picture that stands still and passed. Now it throws. The gate and the morph's tests were run with that:
  nothing of the kit's was hidden there.
- The hour of films under a load was not run: it was for the case that no cause is found.
- Not reported to Compose. Its image scene is meant to be used off the UI's thread, so it may be worth a report; that is the owner's to say.

Tests: `ThrownFilmTest`. Five faults put in by hand, all caught. No golden moved, and nothing of the kit's own code changed.
