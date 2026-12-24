---
id: B-236
title: "One body becomes another"
status: done
priority: P1
size: L
stage: stage-8-morph
blocked_by: [B-231]
---

# B-236 — One body becomes another

A button that opens a sheet, a chip that grows into a card, a tongue that becomes a pill: today one leaves and the other
tunes in, or the component hand-crafts it (B-105, two bodies under each other and a fade). Liquid glass gives both shapes
one identity and moves the material between them.

- **The decision.** `morphKey`: when a body with a key leaves and one with the same key comes in the same group, or a
  surface is given another slot, the shape goes from the one to the other over 330 ms on the slide's curve. The field is
  between the two fields, a to b, each stretched to the slot of the moment with its corners kept, so the outline is one
  at every moment, whatever the two shapes. The drips of the first are drawn up in the first half and the second's grow
  in the second; mosaic, speckle and dead pixels change over at the middle on a tick; the fill pours if it differs.
- **Words do not morph** (they are never scaled or damaged): the old leave at once, the new come with the body whole.
- It answers a size change too ([B-225](B-225-a-body-whose-size-moves.md)).
- Reversed half-way it goes back from where it stands. Under reduce motion the second body stands at once.
- Rejected: scaling a picture of the first body: its outline, drips and speckle would stretch; Compose's shared element
  transition, which moves and fades two layers and knows nothing of a shape between.

- AC:
  - [x] FAB to card, chip to card, button to sheet window and back: the contour is one closed loop at every frame and moves at
    most as far as the curve allows (B-228)
  - [x] a mid-way reversal at any frame does not jump; at the end the body is the generator's own, to the bit
  - [x] a pair of keys that differ in everything (round to square, 48 to 360 dp, lime to dark) looked at frame by frame
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyTransitions.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/surface/BodyAhead.kt`

## Result, 2026-12-24

`MutantMorphKey(key) { … }` round a body inside a `MutantMorphGroup`. The first body inside takes the key; what is inside that
body does not. The geometry is `gen/Morph.kt` (`FieldMorph`), Compose-free; the hand-over is `surface/MutantMorphKey.kt`.

The numbers and choices the design does not state (D15):

| What | Choice | Why this one |
|---|---|---|
| The way | 330 ms, `1 − (1 − p)²` | the slide's, as decided |
| A corner kept | as wide as the body's own, and smaller only where two have no room | a 96 dp chip has no room for a sheet's |
| The first's drips | drawn up by `(1 − 2p)²`, gone by the middle; the second's let down by the same curve | nothing hangs at the middle |
| Flow lines | shrink where they stand, and grow | they have no way to run from one body's to the other's |
| Mosaic, dead pixels | change over at the middle on a tick, whole, each with its side or corner | never stretched |
| The outline under a mosaic | squared off little by little | below |
| Error blocks, brackets, bands | come with the body whole | they are placed by its slot |
| Words | hidden for the 330 ms; touch targets and semantics are the new body's from the first frame | as decided |

- **A fill that differs pours over whatever the first showed**, a pour half-way included, and takes its own 620 ms or so: it
  ends after the shape does. Heat goes over too: a pressed button's body cools in what it becomes.
- **Turned back**, the new way starts from the picture shown, so there is no case for it. Tested at every second step of the
  geometry and at seven frames of the surface.
- **One loop.** The body without drips is one loop at every step of the eight pairs and three seeds. With them there are, as
  in a body at rest, a drop let go and a hole between two drips, 15.5 dp across at most; now and then such a hole
  shows only on the way. "One closed loop" is read so.
- **No further than the curve**: without drips within 0.8 dp of it. With them a web between two drips opens or shuts whole, up to
  the 5 dp at which the generator shuts a hole; it does so at rest too.
- **A fault found by that test.** With the mosaic's share of the field raised evenly, the outline went nearly all its way in the
  last frame, up to 3.5 dp, and a block whose middle crossed the outline popped in or out whole. The line now goes evenly, and a
  block's middle is the resting body's.
- **At the end** the body is to the pixel the one that takes the place without a key.
- **It costs** 0.25 to 0.44 ms a frame on the M1's JVM for the shape alone. On a phone it is not measured.
- **In the browser** the first body stands as it was until the second is built, and the way starts then.

What it leaves:

- A size that changes goes over only under a key. Without one it is D17's cut until [B-225](B-225-a-body-whose-size-moves.md).
- A body joined to a neighbour dropped its neck as it started and took one up when it was home, until
  [B-256](B-256-a-body-keeps-its-necks-as-it-changes.md).
- A sheet's or a dialog's window is another root, and a group does not reach into it. "Button to sheet" is held for the
  shapes, 120 by 48 to 390 by 420 dp; the window is [B-238](B-238-components-that-morph.md)'s sixth.
- On a phone and in a real browser it is not looked at ([B-240](B-240-the-morph-on-every-platform.md)).

Fixed on the way, for without it a chip could not be tried: a chip in a `MutantMorphGroup` threw, asked for its intrinsic size.

In the sample, the Components page's Morph section has a button that becomes a card and goes back at a press.

Tests: `FieldMorphTest`, `MorphKeyTest`, and "a button becomes a card" and "a keyed button takes a longer word" in the continuity
gate, with no cut. Looked at frame by frame: FAB to card, turned back at the ninth frame, and the browser's way; chip to card;
a round 48 dp to a square card of 360, lime to dark, and back; a button with a longer word.
