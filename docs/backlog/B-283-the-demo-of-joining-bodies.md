---
id: B-283
title: "The demo shows bodies that join, wherever it is shown"
status: wip
priority: P2
size: L
stage: stage-8-morph
blocked_by: []
---

# B-283 — The demo shows bodies that join, wherever it is shown

The owner, in chat on 2026-12-28: «переделать дэмо со слипающимися компонентами (везде, на gh, на kotlin.website)». Bodies that flow into each other, bud and
become one another are what this kit has and no other does, and the demo has none of it: no `Demo*.kt` uses `MutantMorphGroup` or `MutantMorphKey`. Whoever wants to see it
has to find its section on the Components page or know of `?scene=Morph`. The README's pictures and kotlin.website show the design's screens from before the morph.

- **The decision.** The demo app itself is rebuilt around joining, each case where a user of such an app would meet it, with what the kit already has:
  - the library's FAB is a `MutantSpeedDial`, its actions budding out of it (B-271), and lifts and joins the snackbar (B-272);
  - its search opens out of an icon button (B-273);
  - the erase dialog comes out of the button that asks for it (B-274);
  - neighbours that belong together stand in one group: the chips of the filter, a recording's transport buttons;
  - a card of the library becomes the recording it opens, if one body can go over to another screen's: to be read first, and left out if it cannot.
- **Everywhere it is shown**, one app and not a copy for each:
  - GitHub Pages: the demo's three phones and `?scene=app`; the README's two pictures, and one that moves, as a join is not seen in a still;
  - kotlin.website: the live demo is an iframe of `?scene=app` and follows by itself; its stills, its recording and its words are the site's own files and are made anew, by a
    pull request there after the Pages are deployed.
- **What stays**: the design's screens as references. The fixtures that hold the kit to them draw their own scenes; where the demo and the design part, that is a departure (D20),
  recorded.
- Rejected: a page of its own for the morph in the embed: it exists as `?scene=Morph`, and shows bodies, not an app; joining on every body: clean text stands between them, and
  what always joins says nothing.
- **Pace.** In the browser a joined body is drawn by paths, on the page's one thread, until [B-234](B-234-the-joined-body-by-the-shader.md). It does not block this item, but the
  site is opened on phones: each case is read on the Pixel in Chrome, and one that stutters waits for B-234.

- AC:
  - the owner opens the demo in the window, on Pages and on kotlin.website, and says that it is what was asked for
  - from the first screen, with no instructions, a tap shows bodies joining or budding
  - `?scene=app` fills 390 × 844 as before, and B-213's test is green; every screen is reached and works under reduce motion and right to left
  - the README's pictures and the site's stills and recording are of the new demo
  - each new motion is in the continuity gate, if it is not there already
- Anchors: `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoApp.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoLibrary.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoRecording.kt`,
  `sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/DemoAppScene.kt`, `README.md`

## Iteration 1, 2026-12-28: the demo itself

| Where | What joins |
|---|---|
| Library, the round button | `MutantSpeedDial` in a `MutantSnackbarDock`: a new recording, the next tape into the queue, a copy. What it did is said by a snackbar, which lifts it, for four seconds and with a way back; the bar's badge counts the queue |
| Library, the search | An icon at the end of the shelf's line that becomes the search bar, and before it the arrow that closes it, which buds out of the bar once that is there. Escape closes it too |
| Library, the filter | One piece: the chips stand 2 dp apart in a group |
| Queue, the round button | It puts the next tape in, and grows together with the message that lifts it |
| Search, the erase | The dialog comes out of «Erase n» and, cancelled, goes back into it |
| Recording, the controls | Listen, queue and share are one piece, 3 dp apart |

- **On the library the button and its message do not grow together**, on the queue they do: a dial is a group of its own, and a group inside a group joins its own bodies alone (B-271, B-272). So each screen shows one of the two.
- **A card does not become its recording.** A body goes over to another in one change of the composition and in one group; a screen of the demo waits for the one before it to leave through its mosaic (B-242), so the
  card is gone when the recording comes. It would take another way for screens to change, and is left out as the item allows.
- **Settings keeps its dialog as it was**: it stands open as the screen opens, as the design draws it, and no button asked for it.
- **A departure from the design's screens (D20)**: the library had a search field where the icon's line is now, a plain button, and chips 6 dp apart; the recording's controls stood 12 apart. The references are for the
  eye alone (B-37), and no check moved. In Russian «Слушать» was cut before, at 12 dp; at 3 it stands whole.
- `DemoJoinsTest`: each of these does what it says, by touch and by key, right to left, and under reduce motion; and no word of the chips and the controls is cut.
- **The pictures** are the demo's now, by `./gradlew :sample:demoPictures`: four screens and a film of eight seconds for the README.

**Seen in the browser**: pressed during a keyframe loss, two of the dial's actions were icons with no body, the third had half of one: the kit's, [B-288](B-288-what-comes-during-a-keyframe-loss.md).

**Left**: the site's stills, recording and words, once this is on Pages; the pace in the Pixel's Chrome; the owner's word.

- [x] from the first screen a tap on the round button shows bodies budding
- [x] `?scene=app` fills 390 × 844 (B-213's test); every screen is reached, under reduce motion and right to left
- [x] the README's pictures are of the new demo
- [x] no new motion: each is in the continuity gate already
- [x] the site's stills, recording and words: out on 2026-12-28 ([vedutsya-raboty/kotlin-website#33](https://github.com/vedutsya-raboty/kotlin-website/pull/33))
- [x] the Pixel in Chrome: read below, and every case but the dialog waits for [B-234](B-234-the-joined-body-by-the-shader.md)
- [ ] the owner's word

## The pace on the Pixel 6a, 2026-12-28

`?scene=app` in Chrome, each case twelve times by a touch from DevTools, one page load a group of them (`logs/b-283/`). Every case does what it should. The bar for a gesture is 2 % of intervals missed.

| | missed | the longest interval of a touch, at the median |
|---|---|---|
| the round button's actions, out and in | 17 % and 10 % | 87 and 80 ms |
| the search, out of its icon and back | 29 % and 27 % | 73 and 92 ms |
| the queue's button and its message, joining and undone | 10 % and 5 % | 70 and 73 ms |
| the erase dialog, out of its button and back | 2.8 % and 2.2 % | 86 and 33 ms |

- **They stutter, the search most.** A joined body is built by the page's own thread on every frame of its way. The keyframe loss that crosses this screen every nine seconds is in these numbers too, and so is DevTools: they are no cells of
  D27's matrix, and tell which case waits, not by how much it will miss the bar.
