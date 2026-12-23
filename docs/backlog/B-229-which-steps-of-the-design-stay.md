---
id: B-229
title: "Which of the design's own steps and cuts stay"
status: done
priority: P1
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-229 — Which of the design's own steps and cuts stay

The owner's word of 2026-12-23 is that nothing jerks or comes from nowhere. The designer's answers of 2026-11-23
([B-168](B-168-look-and-motion-pass.md), research D24) make some changes step or cut on purpose: no smooth opacity,
appearing and changing by ticks. Both cannot hold for all of these. The owner decides; the recommendation is beside each.

**The owner took every recommendation, 2026-12-23** («Принимаю целиком»), research D25. The last column is the decision.

| What | How it changes now | Whose word | Recommended, and taken |
|---|---|---|---|
| A body appears, leaves | mosaics of 16 and 8 dp, then whole: 107 ms a step; leaving 80 | answer 1 | keep: it is the kit's own way in; inside a morph group a body grows out of its neighbour instead ([B-237](B-237-bodies-bud-and-return.md)) |
| A pressed body's colour | the hot tick: a card's whole fill changes 5 times while it cools, 80–96 ms apart; the first colour comes about 110 ms after the finger | the engine, D6 | **on every frame**: the colour alone, the shape keeps its tick: [B-241](B-241-a-pressed-colour-on-every-frame.md) |
| A body loses its signal | 3 steps of 100 ms | answer 3 | keep |
| The old screen | gone in one frame as the new one tunes in | answer 2 | **the 8 dp mosaic, 80 ms**, as any body leaves: [B-242](B-242-the-old-screen-leaves-by-a-mosaic.md) |
| Focus in and out | one frame; the drips shorten at once | answer 3 | **brackets at once, the drips over 330 ms**: [B-243](B-243-focus-calms-over-a-slide.md) |
| The slider's step by a key | one frame, a heat impulse | answer 4 | **the 330 ms glide** of its other moves: [B-244](B-244-a-key-glides-the-slider.md) |
| A badge | on in one frame | answer 1 | keep: it is a caption |
| A cocoon gives way | gone in one frame as its card tunes in | answer 2's rule | keep: the card's first mosaic takes its place |
| The boil and the drips | 8 ticks a second, 12 hot | the engine, D6 | keep: it is the material |

The colour's timings are read from [the press's run](../../logs/b-220/2026-12-23-press-release.log).

- AC: the owner's answer to each row, written here and in the research document; an item for each row that changes; the
  rows that stay are the first entries of [B-228](B-228-the-continuity-gate.md)'s list.
- Anchors: `docs/research/research-architecture.md`
