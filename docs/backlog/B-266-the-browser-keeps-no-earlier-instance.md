---
id: B-266
title: "In the browser a body takes back an instance it had before"
status: done
priority: P2
size: S
stage: stage-7-smooth
blocked_by: [B-251]
---

# B-266 — In the browser a body takes back an instance it had before

Read in the code while doing [B-251](B-251-a-new-instance-does-not-step-back.md), not measured. [B-162](B-162-a-surface-keeps-its-recent-instances.md) has a
surface keep the last three instances it held, so that a navigation bar's three clean zones are built once. They are put by in `BodyKeep.of`. In
the browser an instance of another signature is not taken through it: `HeldInstance.buildOffFrame` ends in `HeldInstance.of`, which lets the
one before go. So there nothing is ever put by, and a body given focus and rid of it, or a bar whose pill goes to an end and back, is built whole
each time, some milliseconds of the one thread.

- **The decision.** What `buildOffFrame` takes replaces the held one through `BodyKeep`, which puts that by. One taken back comes with a frame of
  some time ago: it goes through B-251's `inTime`, for the frame of the present tick, and the body it replaces stands for it until then.
- Rejected: taking it back at once with a frame built in the frame, which is what B-162 is against.

- AC:
  - a test that counts the instances built as the browser draws: focus given, taken and given again builds two; fails on the code before
  - the drawn time never goes back, by `LateInstanceTest`; nothing is built in the frame
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`

## Done, 2026-12-25

In the browser too a surface keeps the last three instances it held besides the one it has. `BodyKeep.buildOffFrame` is the one way there: the instance for a
signature is a kept one, or a new one, and it takes the held one's place between frames, with a frame that goes through B-251's `inTime`. The
one it replaces is put by, and stands for it until then.

- A build whose signature is no longer wanted as it ends is let go: before, words that widened and narrowed again within a build brought the
  wider body for some frames, and then another build of the narrow one.
- A size that comes back is stretched to until its body is there, as a new size is. Where the frame waits for the build a kept one is still taken at
  once.

**Checked** by `LateInstanceTest`, as the browser draws. Focus, a zone and a size, each changed four times, with builds on time and eight frames late: two bodies built,
five on the code before; nothing built in a frame, the drawn time never goes back. Four zones, gone to and fro, build four. Words back before their body is built bring no other. A size that comes back has no leap in its edge.
Nine faults put in by hand, all caught, three of them only after the tests were added to, beside a control with nothing broken.

**Not measured**: what it saves in a browser, and what it holds there. A body is some 0.3 to 1 MB of field and frame (B-156), and a surface now keeps up to three
more, as it does everywhere else since B-162. Not looked at in a browser.
