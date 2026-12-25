---
id: B-267
title: "A running body shows its small holes on every platform"
status: done
priority: P2
size: S
stage: stage-7-smooth
blocked_by: []
---

# B-267 — A running body shows its small holes on every platform

Found in [B-257](B-257-a-moving-size-under-the-pause.md). The engine does not draw a hole in a body narrower than 5 dp (`MIN_HOLE`), and a body drawn by paths does
not either. The shader, which draws the bodies in the browser and nowhere else by default, draws from the field, where such a hole is still open. A lime card of 180 × 56 dp at 5 000 ms shows two of them between its drips
by the shader, 29 dark pixels, and none by paths.

It is also a cut. [B-231](B-231-the-joined-field.md) shuts these holes in the field itself, but only in one that keeps its layers, which a body has while it is
joined or on its way. So a hole goes in the frame a way begins and is back in the frame it ends.

- **The decision.** The holes are shut in the field of every body the shader draws, as B-231 does it. First what it costs: finding them takes the field's
  lines, which a frame for the shader does without today, and that saving is a part of what the shader is for.
- Rejected: leaving them open in a joined body too, as B-231 found that a neighbour that comes near opens such a hole with a jump.

- AC:
  - a body at rest has no hole narrower than 5 dp by the shader, over 24 cassettes
  - a body that starts on its way and ends it changes no hole in either frame
  - the cost of a tick's frame before and after is measured, in the browser and on the JVM
- Anchors: `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Frame.kt`,
  `mutant-core/src/commonMain/kotlin/io/github/youndie/mutant/gen/Field.kt`

## Findings (2026-12-25)

Built as decided on `spike/b-267-shut-holes` (not to be merged as it is): every frame takes its field's lines and shuts the holes in it. The first two criteria
hold there in part: no hole under 5 dp over 24 cassettes and three sizes, and none in the frames before and after a way begins. The end of a way is not shown by
its test, which passes without the change too. The field then has the outline the paths draw, to the digit.

**`SteadyWebsTest` went red, and it is right.** It reads how deep the web between two still drips is, in the field, and nobody had read what the paths make of
that field. Where a small hole is left out and the sliver under it breaks, a filled web becomes a gap in one tick. So the drawn web jumps more often than
[B-84](B-84-drip-webs-flip-every-tick.md) says, on every platform that draws by paths, and the shader would take that over:

| Jumps of 3 dp and more between still drips, a minute at rest | Holes open (the shader today) | Holes left out (the paths today) |
|---|---|---|
| `SteadyWebsTest`, 18 golden bodies, of 61 963 pair-ticks | 444 | 1 151 |
| 180 × 56 dp, 24 cassettes, a body | 32 | 62 |
| 328 × 80 dp, 24 cassettes, a body | 116 | 164 |
| 120 × 48 dp, 24 cassettes, a body | 18 | 39 |

A hole under 5 dp stands in a running body on 52 %, 75 % and 38 % of the ticks of those three sizes: it is a common sight, not a rare one.

**What shutting costs a tick's frame of one body**, the means of 30 rounds of ten:

| | JVM, µs | Browser (headless Chrome on the Mac), µs |
|---|---|---|
| card 328 × 80 | 337 + 60 | 1 765 + 165 |
| button 200 × 48 | 442 + 72 | 2 099 + 207 |
| bar 328 × 56 | 124 + 38 | 455 + 57 |
| field 260 × 52 | 300 + 48 | 1 299 + 81 |
| chip 84 × 32 | 167 + 29 | 754 + 41 |

Nearly all of it is finding the lines; the shutting itself is 1–3 µs. A frame drawn by paths takes its lines anyway.

## The question (for the owner)

The decision above makes the shader like the paths and makes its webs jump more, and the paths already jump so. Which look do running bodies have?

1. **The small holes are drawn everywhere, by paths too (recommended).** The jumps in the table's right column become those of the left on phones and the desktop,
   nothing is added to a tick, and a way no longer takes the holes away as it begins. It changes what the design draws: small gaps between drips on phones, as the
   browser shows them now. So it is a departure (D20). A frozen clock and the goldens keep the engine's rule. Bodies that may be joined keep their holes shut (B-231).
2. **They are left out everywhere**, as the item says and the spike does. All platforms look as the design draws; the browser's webs jump as often as the phones' do
   now, for 5–13 % more of a tick's frame there. `SteadyWebsTest` would need another measure or another bound, which is the owner's word too.
3. **It stays as it is**: open in the browser, left out elsewhere, and a cut in the browser where a way begins.

**The owner's answer, 2026-12-25: 1, the small holes are drawn everywhere.** The decision at the top of this item and its first criterion are replaced by it.

## Result (2026-12-25)

A body on a running clock draws every hole of its field, by paths as by the shader. A still, and so every golden and parity cell, keeps the engine's rule, and so does
a body in a `MutantMorphGroup`, at rest and on its way (B-231). It is a departure from the design (D20) that moves no golden, so it has no entry in the registry of departures.

- **The drawn web is calmer.** `SteadyWebsTest` now reads the outline as well as the field: between still drips it jumps on 503 of 61 963 ticks, 1 134 before; the field
  itself on 510. The two numbers in the findings above, 1 151 and 444, were read another way.
- **No cut where a way begins**: a body outside a group no longer has its holes shut while its size runs. The same card shows its gap in the last frame of the rest
  and in the first of the way, and as many by paths as by the shader: `SmallHolesTest`.
- **Found on the way**: a hole narrower than the ink's line came out as a ring by paths, as the stroke of so small a loop leaves its own middle out. A dot in its middle
  fills it: `InkedHoleTest`, 443 of the sizes tried without it.
- **What a tick costs**, medians of 300 frames on the JVM: the outline of a card of 328 × 80 dp takes 6.3 µs, 7.4 by the engine's rule, of a frame of some 410. In the browser
  a body at rest is drawn as before, and one that runs its size has nothing to shut.
- A number the design does not state: 3 dp, the widest ink line of the tokens, under which a hole is all ink (`INK_LINE`).
- **A group now shows**: a body in a `MutantMorphGroup` with no neighbour in reach has its small holes shut, and the same body outside one has not. `MorphGroupTest` compared
  the two to the pixel in two of its tests; there the lone body now stands in a group of its own.
- **Left**: the shader inks a web a pixel thick where a line leaves it whole, so for a few frames the two can differ by one spot.

Sixteen faults put in by hand: ten were caught at once, three led to simpler code, two to tests that catch them, and one changes nothing that shows, as it only takes lines
nobody uses. No golden moved. Not looked at in a real browser or on a phone.
