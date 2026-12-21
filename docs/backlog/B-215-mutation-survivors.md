---
id: B-215
title: "What kaputt's mutants say about four recent fixes"
status: open
priority: P3
size: S
stage: stage-6-later
blocked_by: []
---

# B-215 — What kaputt's mutants say about four recent fixes

`mutant-core` mutates through sborka's `io.github.youndie.sborka.mutation` convention (kaputt, youndie/kaputt#5). To see
what it finds, the lines of four recent fixes were replayed on `desktop` on 2026-12-21:

```bash
./gradlew --no-configuration-cache :mutant-core:mutationTest -Pmutation.since=fa8fa959~1 \
  "-Pmutation.target=*MutantButton.kt,*MutantNavigationBar.kt,*MutantNavigationDrawer.kt,*MutantSnackbar.kt,*ClipWarmUp.kt,*MutantKeyframeLoss.kt"
```

397 mutants on lines changed since `fa8fa959~1` in those files: 50 killed, 12 timed out, 335 survived (316 never
executed by any test), on an M1, in about 2 h 40 min (the instrumented baseline alone took 587 s). Counted on the lines
each fix wrote (`git blame`):

| fix | killed | timed out | survived |
|---|---|---|---|
| `fa8fa959` button keeps its widest state (B-203) | 8 | 2 | 4 |
| `3524cfd7` badge grows right, caps at 99+ (B-204) | 26 | 4 | 3 |
| `fe19d17b` focus back after the snackbar | 6 | 1 | 5 |
| `3b9f0b2c` clip programs compile ahead (B-214) | 2 | 2 | 321 |

## Holes — a behaviour no test pins

1. **The snackbar hands focus on while it appears.** `MutantSnackbar.kt:297`, `if (visible) armed = false` → `true`:
   the effect that runs on `visible = true` takes the flag and moves focus to `returnFocusTo` as the snackbar shows.
   `SnackbarFocusBackTest` checks where focus goes after it hides, not that it stays put when it appears.
2. **A snackbar without an action hands focus on when it hides.** `MutantSnackbar.kt:290`, `action = false` → `true`:
   with `actionLabel = null` the action's `onFocusChanged` is never composed, so the initial value is the only one, and
   hiding moves focus to `returnFocusTo` although the snackbar never held it. No test hides an actionless snackbar with
   `returnFocusTo` set.
3. **The bar's default geometry.** `MutantNavigationBar.kt:464`, `staticCompositionLocalOf { false }` → `true`: a bar with
   no `LocalMutantNavigationBarAsDesigned` provided draws the designer's corner, and no test reads a bar that does not
   provide it.

## Equivalent — the mutant cannot change what the code does

- `MutantButton.kt:331`, `room <= 0.dp` (`<`, `0` → `1`, `0` → `-1`, four mutants): a room of 0 through the `layout`
  branch measures the content at its widest intrinsic width, which is the width it takes anyway; a room between 0 and
  1 dp does not occur — the room is an icon and its gap.
- `MutantNavigationBar.kt:474`, `99` → `98`: both have two digits.
- `MutantNavigationBar.kt:475`, `99` → `100`: `digits.toInt() > NAVIGATION_BADGE_MAX` is reached only with at most two
  digits, where neither bound can be exceeded; the clause is redundant while the cap has two digits.
- `MutantSnackbar.kt:296` (`&&` → `||`) and `:301` (`take` does not clear the flag): `follow` runs in the composition and
  `take` in the effect of the same `visible`, so a re-armed or uncleared flag is cleared by `follow(true)` before the next
  `take` reads it.
- `MutantKeyframeLoss.kt:232`, the `NEVER` sentinel `Long.MIN_VALUE` → `±Long.MAX_VALUE`: no loss window takes either.

## What the JVM cannot see

`3b9f0b2c` is a browser fix: `warmsClipPrograms` is `false` on desktop, so 316 of its mutants (`ClipWarmUp.kt` 190,
`MutantKeyframeLoss.kt` 126) are never run, and three that are run — `ClipWarmUp.kt:47` (`||` → `&&`),
`MutantKeyframeLoss.kt:170` (the call to `warmClipPrograms` removed) and `:330` (`&&` → `||`) — change only what the
browser does. kaputt mutates JVM targets only; this fix stays checked by B-214's own measurement.

## Done when

Holes 1–3 each have a test that kills its mutant (rerun the command above with `-Pmutation.target` on the file), or the
behaviour is declared as intended here with the reason.
