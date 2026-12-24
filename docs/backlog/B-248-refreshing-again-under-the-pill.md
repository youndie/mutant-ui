---
id: B-248
title: "Refreshing again while the pill stands grows the tongue out of it"
status: done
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

## Done, 2026-12-24

What hangs from the line is one value, `Hung`: how far it is the pill, which tongue, at how much of its size, how much of the tongue's word.
`PullGlide.hung` gives it for any moment, and every turn, there or back, starts from the one on the screen. The body, its place, its corners, its
drips and both words read it.

- **Refreshing again** turns the pill into the long tongue, its word with it, while the gap opens to 74; also as the pill goes back up into the
  line. **A finger** turns it into the tongue of the gap it pulls.
- The times are the ones there were: 300 ms on the eased-out cubic, the word over the half of the move that is nearer the tongue.
- **Numbers the design does not state** (D15). Growing back, the pill's body is built at no less than half its size: built in the line at 4 dp and
  drawn at 60, it was a black blot for up to four frames. Under a hundredth of its size there is no pill to turn, and the tongue grows from the
  line as ever.

**Checked.** The gate's `B-248` cut is gone. The gate turns a movement back in its first 17 frames only, so `PullTurnsTest` turns this one at every
sixth frame of the pill's second and at every frame of its way out; all 81 turns from frame 0 to 80 were filmed once and none leaps. The pull is a
movement of its own, `pulled from the pill`. Its first script never pressed, by a rounding, and passed: a film whose hand presses nothing now fails.
Not looked at in a browser or on a phone.

Ten hand mutants, nine killed, beside a control with nothing broken. The one alive: the pill keeps its own corners while the tongue over it fades,
which nothing held in B-105 either.

**Found on the way:** the tongue's word appears in one frame when refreshing starts with no pill there, as it did before:
[B-265](B-265-the-tongues-word-comes-in.md).
