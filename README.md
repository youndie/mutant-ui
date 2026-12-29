# mutant-ui

A Compose Multiplatform UI kit in the look of a damaged copy: grime, glitch and VHS. Every component stands on a
generated slime body, with drips, compression mosaic and flow lines under clean text, icons and touch targets, and tape
noise runs over the screen. A body given its own key is damaged the same way on every launch and every platform; an
unkeyed one takes its place in the composition for a key ([B-206](docs/backlog/B-206-default-keys-by-place.md)), which
holds from launch to launch but not from one platform's host to another's. There is no Material dependency.

<p>
  <img src="docs/images/demo/joins.gif" width="300" alt="The demo: actions bud out of the round button, a message lifts it, the search opens out of its icon, and in the queue the button and the message grow together">
  &nbsp;
  <img src="docs/images/demo/recording-kopiya.png" width="300" alt="The demo's recording screen in the light Kopiya palette, its three controls grown into one body">
</p>

*Both are drawn by the code of this repository: `./gradlew :sample:demoPictures --args="$PWD/docs/images/demo"` makes them.*

Bodies near each other flow together, bud out of one another and become one another: a button lets its actions out, a dialog
comes out of the button that asks for it and goes back into it.

**[Try it in the browser →](https://youndie.github.io/mutant-ui/)** Every component on one page, both palettes,
reduce motion, the clean signal and the demo screens.

## What is in it

| Group | Components |
|---|---|
| Actions | `MutantButton`, `MutantOutlinedButton`, `MutantTextButton`, `MutantIconButton`, `MutantFab`, `MutantExtendedFab`, `MutantSpeedDial`, `MutantSegmentedButton` |
| Selection and input | `MutantCheckbox`, `MutantRadioButton`, `MutantSwitch`, `MutantSlider`, `MutantChip`, `MutantTextField`, `MutantSearchBar`, `MutantDatePicker`, `MutantTimePicker` |
| Containment | `MutantCard`, `MutantListItem`, `MutantDivider`, `MutantCarousel`, `MutantDataTable` |
| Navigation | `MutantTopAppBar`, `MutantTabs`, `MutantNavigationBar`, `MutantNavigationDrawer`, `MutantMenu`, `MutantDropdown` |
| Communication | `MutantBadge`, `MutantLinearProgress`, `MutantCircularProgress`, `MutantCocoon` (loading), `MutantSnackbar`, `MutantSnackbarDock`, `MutantTooltipBox`, `MutantEmptyState`, `MutantPullToRefresh` |
| Overlays | `MutantDialog` (given the key of a button, it comes out of it and goes back into it), `MutantBottomSheet` |
| Appearing | `MutantAppear` (its content tunes in through a 16 dp and an 8 dp mosaic, and steps out through the 8 dp one; in a `MutantMorphGroup` it buds from a neighbour instead and returns into it), `MutantScreen` (a content slot keyed by the screen: a new screen tunes in as the pill, the tabs' bar or the chip that chose it starts to move, once an 8 dp mosaic of the old one has stood for 80 ms) |
| Joining | `MutantMorphGroup` (the bodies in it flow into each other where they come within its spacing, hold on by a strand as they are drawn apart, and tear; the layout and the touch targets stay as they are), `MutantMorphKey` (a body that takes another's key in the group grows out of its shape) |
| Screen effects | `Modifier.mutantTape()` (the tape noise), `MutantKeyframeLoss` (a band of the picture that breaks and drags every nine seconds), `Modifier.mutantPattern()`, `MutantIllustration`, `MutantIcon` |

## Using it

```kotlin
repositories {
    maven("https://reposilite.kotlin.website/snapshots") {
        mavenContent { includeGroupAndSubgroups("io.github.youndie") }
    }
}

dependencies {
    implementation("io.github.youndie:mutant-core:0.1.0.<build>")
}
```

Every push to `main` publishes `<head>.<build>`, where the head names the next release; the latest build is the last
`<version>` in
[maven-metadata.xml](https://reposilite.kotlin.website/snapshots/io/github/youndie/mutant-core/maven-metadata.xml).
There is no release yet.

```kotlin
MutantTheme {
    Box(Modifier.fillMaxSize().background(MutantTheme.colors.background).mutantTape()) {
        MutantButton("Play", onClick = {})
    }
}
```

Put the Tape once on a screen's root, not on each component.

### The theme's switches

| Parameter | Default | What it does |
|---|---|---|
| `colors` | `MutantPalettes.Efir` | the palette: `Efir` (dark) or `Kopiya` (light) |
| `cassette` | the kit's | the seed every body's damage is drawn from; the same seed, the same damage |
| `reduceMotion` | the platform's setting | pauses the clock: the damage stays, nothing moves, toggles land at once |
| `cleanSignal` | `false` | «Чистый сигнал», for long sessions and those sensitive to flicker: no Tape, no keyframe loss, no idle glitches; the bodies keep their shapes and the clock runs. Offer it to the user as a switch |
| `steppedMotion` | `false` | movement steps on the design's tick, eight times a second, as the design draws it, instead of on every frame |
| `mosaicPastContour` | `false` | an experiment: the edge mosaic's blocks cross the outline and stand outside the body ([B-137](docs/backlog/B-137-mosaic-past-the-contour.md)) |

One clock drives a screen. Where an app shows several screens at once, wrap each in `MutantScreenClock`, so a dialog
opened in one holds only that one.

### In the browser

Compose gives its canvas a size again whenever the visible part of the page changes, the size it has too, and that wipes it: on an iPhone the page
blinks as the keyboard comes up, and while two fingers scale it the whole page is laid out again at every step. The sample's page loads
[`steady-canvas.js`](sample/src/wasmJsMain/resources/steady-canvas.js) before Compose, which keeps a size the canvas has already from
being given to it again, and tells Compose of a new scale once it stands; take it into yours
([B-293](docs/backlog/B-293-a-page-that-changes-its-size-in-the-browser.md)).

A scroll of Compose's is kept in pixels, so a page that is scaled jumps to another place. The sample's
[`steadyVerticalScroll`](sample/src/commonMain/kotlin/io/github/youndie/mutant/sample/scroll/SteadyScroll.kt) keeps it where it was.

### On the desktop

Skiko, which draws Compose on the desktop, asks the JVM for a full collection every thirty seconds, and the window stands still for 30
to 45 ms of it. One flag of the JVM's makes that collection run beside the frames
([B-281](docs/backlog/B-281-less-garbage-on-the-jvm.md)):

```kotlin
compose.desktop.application {
    jvmArgs += "-XX:+ExplicitGCInvokesConcurrent"
}
```

## Platforms

Targets: desktop (JVM), Android, iOS (arm64 and the arm64 simulator) and wasm in the browser.

| Where | Run it | How it runs |
|---|---|---|
| Desktop | `./gradlew :sample:run` | 60 frames a second on the resting Components page, 2.8 ms of work a frame ([B-138](docs/backlog/B-138-a-round-on-every-platform.md)) |
| Browser | [the site](https://youndie.github.io/mutant-ui/), or `./gradlew :sample:wasmJsBrowserDistribution` and serve its output | 59 f/s in Chrome on a Mac. On a Pixel 6a about 50 f/s at 7–8 ms ([B-141](docs/backlog/B-141-the-tape-draws-in-a-layer-of-its-own.md)), but one second in nine drops to 8–20 f/s while a keyframe loss runs ([B-145](docs/backlog/B-145-the-keyframe-losss-steps-off-the-slow-path.md): a faster loss was measured and did not hold, so the stall stays) |
| Android | `bench-android` (a measuring host, not a sample) | 60 f/s natively on a Pixel 6a for ten cards ([B-138](docs/backlog/B-138-a-round-on-every-platform.md)) |
| iOS | `scripts/sim-bench.sh bundle`, then `scripts/sim-bench.sh show` (the simulator; no Xcode project) | 112 f/s of 120 on the Components page on an iPhone 17, by `scripts/iphone-bench.sh` ([B-217](docs/backlog/B-217-the-sample-on-a-real-iphone.md)); 57 in the simulator, a Mac's number ([B-138](docs/backlog/B-138-a-round-on-every-platform.md)) |

One bench plays every gesture of the kit and says which frames came late: on the desktop, in every browser of the matrix, on iOS and
on Android ([B-216](docs/backlog/B-216-one-motion-bench-for-every-host.md)).

## How it is kept honest

The design is a Claude Design project with an executable generator, frozen in
[`reference/design-system/`](reference/design-system/) on 2026-11-13. Since 2026-11-16 the code is primary and the
design records where the kit started ([research D20](docs/research/research-architecture.md)); a departure from it is
named in the check it moves.

- **The bodies** come from the design's own generator, ported to common Kotlin stream for stream and rounding for
  rounding, and held to it by numeric goldens taken from the engine.
- **The components** are held in pixels to references rendered from the design's pages in headless Chrome, against a
  measured floor, and by screenshot goldens of every state.
- **Behaviour** — focus, keyboard, touch targets of at least 48 dp, reduce motion, right to left, font scale, overlays — by
  tests on the desktop JVM.
- **Frame cost** is measured on the platforms above with a known cost planted as a control in every run; the logs stay
  under [`logs/`](logs/README.md).

## Building it

The gates run on a Mac, where the goldens were recorded:

```bash
make check        # the documentation gate and the design's golden
```

```bash
./gradlew check   # tests, ktlint, screenshot goldens, ABI
```

The public API is pinned in [`mutant-core/api/`](mutant-core/api/). Every change is a backlog item on its own branch,
merged when both gates pass on its last commit.

## Where things are

| | |
|---|---|
| [`mutant-core/`](mutant-core/) | the library |
| [`sample/`](sample/) | the sample: every component and the demo screens, desktop, browser and the iOS simulator |
| [`bench-android/`](bench-android/) | the Android host for frame measurements |
| [`reference/design-system/`](reference/design-system/) | the design, frozen |
| [`backlog.md`](backlog.md) | the order of work; one file per item in [`docs/backlog/`](docs/backlog/) |
| [`docs/`](docs/README.md) | the documentation: [why it is built this way](docs/research/research-architecture.md), [the module](docs/services/mutant-core.md) |
| [`logs/`](logs/README.md) | the raw logs behind every measured claim |
| [`scripts/`](scripts/) | references, goldens, tokens, icons and the frame benches |

## Licence

MIT. The bundled fonts, Handjet and Rubik, keep their OFL.
