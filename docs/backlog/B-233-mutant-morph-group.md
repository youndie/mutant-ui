---
id: B-233
title: "MutantMorphGroup: the bodies inside flow into each other"
status: done
priority: P1
size: L
stage: stage-8-morph
blocked_by: [B-231]
---

# B-233 — MutantMorphGroup: the bodies inside flow into each other

The public way in: a container whose bodies join when they come near.

```kotlin
MutantMorphGroup(spacing = 16.dp) {
    MutantIconButton(…)
    MutantButton(…)
}
```

- **The decision.** The group draws; its members report. Every `MutantSurface` inside gives it a slot, a frame, a look and
  coordinates, as a tuning host is told today (`LocalMutantTuneBodies`). A body with nobody in reach goes on drawing
  itself. A pair in reach is drawn by the group, behind the members' content, once, and the bodies draw nothing.
- **What does not change**: layout, the slot, the touch target, the order of focus, semantics, the clean zone. A neck takes
  no space and no press (D5). Outside a group nothing changes at all.
- **What it has to stand with**, each a test: members moved by layout, by `Modifier.offset` and by a layer; a scroll and a
  lazy list, whose items come and go; a clip between a member and the group (a clipped member does not join across the
  clip); a member off the window (B-87); the pool (B-156); the keyframe loss, which takes the group as one body (B-48);
  a held, paused or frozen clock; right to left; a group in a group (the inner one is its own).
- At rest a joined pair is a function of the tick and is built ahead and drawn as an image, as a body is (B-75, B-82).
- **From [B-231](B-231-the-joined-field.md)**: a member's `FieldCache.joinRadius` is set before its frame is built and makes
  another grid, so a body that enters a group builds its static layers again; `FieldJoin.join` answers false for a body
  nobody changes, which then draws its own frame. Draw every fill first and every outline after: a fill goes on under its
  neighbour's. One `FieldJoin` serves one group on one thread.
- Rejected: joining every body of a screen by default: cards in a list would weld; a modifier on each body, which leaves
  nobody to draw what is between two.

- AC:
  - two buttons in a row brought from 40 dp to touching become one body with one outline, and apart again
  - in the frame a pair goes over to the group and back, nothing changes but what the neck changes
  - at rest a joined pair asks for no frames beyond its ticks
  - every case of the list above has its test; the API dump and the KDoc say what a consumer keeps in the group
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantSurface.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantAppear.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/MutantKeyframeLoss.kt`

## Result, 2026-12-24

`MutantMorphGroup(modifier, spacing = 16.dp) { … }`. The bodies in it that come near grow a neck and are one body with one
outline; apart they are what they were. Side by side a neck stands from a gap of 10 to 15 dp
at a spacing of 16 dp and 18 to 24 at 32 (twelve pairs each); one over the other from 12 to 24 and 17 to 24, a drip that
reaches the lower body counted. The Components page shows a row at 4 and at 16 dp. Each case of the list above has its test in `MorphGroupTest`, the layout, semantics and presses in
`MorphGroupLayoutTest`; bringing two pairs together and apart is in the continuity gate with no `Cut`.

**The decision changed: the bodies draw, the group only tells them of each other.** Each body draws its own side of the joined
shape and goes on over its neighbour's by `k / 4 + 2` dp, outline and all, so the one drawn later covers the earlier one's end
with the same shape. A body drawn by its group would have had to give up everything that hangs on a surface's own draw: its
image of a tick, its place in a scroll without a redraw, its layer, the pool, its picture in the keyframe loss, the order
its content is drawn in. As it is, all of them hold for a joined body with no code of their own, and the loss drags a pair as
one body because each body's picture already has its side of the neck.

- **B-231's join was changed for it.** It gave each body the half up to the line between them; now the halves overlap, but for
  a neighbour's clean zone, which no fill enters. `highlightAround` went.
- **One frame for both.** A body and its neighbours take a tick's frame from the same place (`MorphMember.picked`, and
  `frameAt` for the next one), so the two sides of a neck are always the same shape, a hot body beside a resting one too.
- **At rest a joined body is an image built ahead**, on its ticks alone: two draws a tick for a pair.
- **In the browser a body in reach of another is drawn by its paths**, the shader's being
  [B-234](B-234-the-joined-body-by-the-shader.md). Apart in a group its shader's picture is nearer to the paths than outside
  one: the holes under 5 dp are shut in the field.
- **What does not join**: a body turned or scaled against the other, one parted from it by a clip, «нет сигнала» and the clean
  frame of a success, a body tuning in or out, one sliding in its own slot, a body inside another.

**Read on the M1, JVM, 320 × 240 px drawn in software and read back (about 4.8 ms of every frame is that):** a pair moved every
frame 7.8 ms at the median against 4.9 outside a group; a scroll of 24 rows 8 dp apart 5.5 against 5.3, but 19 against 13 at
the 95th percentile, where rows come into view and are joined before their first image. Rest is the same. Phones and
Chrome are [B-240](B-240-the-morph-on-every-platform.md)'s.

**Fifteen mutants made by hand, all killed**: the neighbour not told of a move, a leaving or a change, a clip, a turn, a mosaic, a
slide or a clean frame that does not part, a neck over the words, an image too small or of another join. Three more survived at
first and were code nothing needed; it went.

**Not measured**: whether Chrome links a GPU program inside a join (B-227). No gesture of the motion bench has a group yet;
[B-240](B-240-the-morph-on-every-platform.md) adds them and reads it.

**Since [B-232](B-232-the-life-of-a-neck.md)** a pair joins at the spacing itself and holds to 1.6 of it, so the gaps above are history. The owner
kept both numbers, 16 dp and 1.6, on 2026-12-24 ([B-239](B-239-the-morph-in-the-sample.md)).

**Left to the items after it**: a neck stands at up to 8 dp wide in one frame ([B-232](B-232-the-life-of-a-neck.md)); two
fills meet where the later body's side ends, by the drawing's order, and each keeps its own highlight and shadow
([B-235](B-235-two-looks-in-one-body.md)).
