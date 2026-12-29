---
id: B-211
title: "Two levels of frame work in the phone's Chrome"
status: done
priority: P2
size: S
stage: stage-6-later
blocked_by: []
---

# B-211 — Two levels of frame work in the phone's Chrome

Found by [B-197](B-197-the-tape-over-every-layer.md)'s Chrome run on the Pixel 6a
(`logs/b-197/2026-11-25-pixel-ab.log`, `frames.csv` beside it): every held scene of both builds sits, for whole
seconds, at one of two levels of work a frame, about 5.5 or about 9.5 ms. The upper level fell on `main`'s resting
Components page, unchanged by B-197, in three of five counted rounds (5.4, 9.2, 8.9, 6.3, 9.9 ms) and on the branch's
menu page in one. The control (10 ms busy-waited over `ComponentsReduce`) read 8.2–8.6 ms throughout, so the recorder
was not what moved. With it, an A/B of two builds in the phone's Chrome cannot resolve 1–2 ms at five counted rounds:
B-197's thresholds of 1 and 2 ms came out red on either side.

- **The hypotheses**, none tested: Chrome's renderer main thread moving between the phone's mid and big cores (per
  scene, or by the heat: the phone ran 34.7 → 39.0 °C, charging); ADPF hints in Chrome's compositor; B-140's "levels and
  steps" seen once on a 60 s load.
- AC:
  - which of the hypotheses moves the level, by one variable changed on our side (the renderer's core read per second
    beside the work; the phone cool and not charging against warm and charging), with a log per arm in `logs/b-211/`
  - the bench's A/B either resolves 2 ms on the resting page against itself (`ComponentsRest` against `ComponentsRest~b`
    from the same build, every counted round within 1 ms), or its header says what it cannot resolve
- Anchors: `scripts/frame-bench-browser.mjs`

## Done, 2026-12-29: it is the heat

The same three builds of the demo in the same Chrome, each run of 75 s, the phone's clocks and its own word on its heat (`dumpsys thermalservice`) written down every second or so beside the frames
(`logs/b-211/`, and the frames in [B-234](B-234-the-joined-body-by-the-shader.md)'s `logs/b-234/2026-12-29-pixel-6a-demo-cool.log` and `-warm.log`). One thing differs between the two series: a run of the first begins once the phone's status is 0, one of the second straight after the last.

| | begun cool, six runs | begun at a case of 43.5 to 44.3 °C, seven |
|---|---|---|
| the GPU, median | 510 to 572 MHz | 202 MHz |
| the big cores' top | 2 802 MHz, 1 582 at the end | 984 to 1 277 MHz |
| frames a second | 54 to 59 | 26 to 33 |
| two runs of one build, apart at most | 0.4 | 1.8 |

- **The phone holds itself back by steps**, by its case and not its battery: status 1 from 39 °C, 2 from 43. The battery read 37 °C at the two levels alike, and the benches wrote down the battery.
- **One run of the demo takes a cool phone from status 0 to 2**, in five of the six, so a run after a run is on another level. That is what came and went for whole runs. Whether B-197's levels of November, which changed within a run, were this too cannot be told: its log has the battery alone.
- Of the hypotheses: the clocks are lowered for all the cores and the GPU, so neither the core the thread is on nor a hint of Chrome's is needed. Neither was tried.
- **`scripts/phone-heat.mjs`** says the status, the case and the top clock, and exits 1 past status 0. The motion bench prints it before a run, and in Chrome after it; the frame bench beside every scene, and its header says that past status 0 two builds do not compare.
- [B-290](B-290-a-pressed-card-in-the-phones-chrome.md), [B-291](B-291-the-carousels-next-card-in-the-phones-chrome.md) and [B-292](B-292-a-panel-under-a-finger-in-the-phones-chrome.md) waited for the slower level: a phone at a third of its clocks holds no bar of 60 frames a second, and none is asked of it.

- [x] which hypothesis moves the level, a log per arm: the heat
- [x] the bench's header says what it cannot resolve
