package io.github.youndie.mutant.continuity

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.components.MutantBadge
import io.github.youndie.mutant.components.MutantBottomSheet
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.components.MutantCard
import io.github.youndie.mutant.components.MutantCardTitle
import io.github.youndie.mutant.components.MutantCarousel
import io.github.youndie.mutant.components.MutantCarouselItem
import io.github.youndie.mutant.components.MutantCheckbox
import io.github.youndie.mutant.components.MutantChip
import io.github.youndie.mutant.components.MutantCircularProgress
import io.github.youndie.mutant.components.MutantCocoon
import io.github.youndie.mutant.components.MutantDataTable
import io.github.youndie.mutant.components.MutantDatePicker
import io.github.youndie.mutant.components.MutantDialog
import io.github.youndie.mutant.components.MutantDialogAction
import io.github.youndie.mutant.components.MutantDrawerItem
import io.github.youndie.mutant.components.MutantExtendedFab
import io.github.youndie.mutant.components.MutantFab
import io.github.youndie.mutant.components.MutantIconButton
import io.github.youndie.mutant.components.MutantLinearProgress
import io.github.youndie.mutant.components.MutantListItem
import io.github.youndie.mutant.components.MutantMenu
import io.github.youndie.mutant.components.MutantNavigationBar
import io.github.youndie.mutant.components.MutantNavigationDrawer
import io.github.youndie.mutant.components.MutantNavigationItem
import io.github.youndie.mutant.components.MutantOutlinedButton
import io.github.youndie.mutant.components.MutantPullToRefresh
import io.github.youndie.mutant.components.MutantRadioButton
import io.github.youndie.mutant.components.MutantSearchBar
import io.github.youndie.mutant.components.MutantSearchResult
import io.github.youndie.mutant.components.MutantSegmentedButton
import io.github.youndie.mutant.components.MutantSlider
import io.github.youndie.mutant.components.MutantSnackbar
import io.github.youndie.mutant.components.MutantSnackbarDock
import io.github.youndie.mutant.components.MutantSpeedDial
import io.github.youndie.mutant.components.MutantSpeedDialAction
import io.github.youndie.mutant.components.MutantSwitch
import io.github.youndie.mutant.components.MutantTab
import io.github.youndie.mutant.components.MutantTableColumn
import io.github.youndie.mutant.components.MutantTabs
import io.github.youndie.mutant.components.MutantTextButton
import io.github.youndie.mutant.components.MutantTimePicker
import io.github.youndie.mutant.components.MutantTooltipBox
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.MutantAppear
import io.github.youndie.mutant.surface.MutantKeyframeLoss
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantMorphKey
import io.github.youndie.mutant.surface.MutantScreen
import io.github.youndie.mutant.surface.MutantSurface
import io.github.youndie.mutant.theme.DEFAULT_CASSETTE
import io.github.youndie.mutant.theme.LocalMutantCassette
import io.github.youndie.mutant.tokens.MutantBody
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The gestures motion is held on (B-245). */
internal enum class Gesture {
    PressAndRelease,
    Pour,
    Melt,
    Slide,
    Venom,
    Tabs,
    ScreenChange,
    ScrollAndFling,
    Sheet,
    Drawer,
    Dialog,
    Menu,
    Tooltip,
    Snackbar,
    SheetDragged,
    DrawerDragged,
    PullToRefresh,
    Carousel,
    CardTunesInAndOut,
    KeyframeLossUnderAScroll,
}

/** What a movement's script does to the scene before a frame. */
internal interface Hand {
    /** The finger is on the screen. */
    val held: Boolean

    fun down(at: Offset)

    fun move(to: Offset)

    fun up()

    fun key(key: Key)
}

/**
 * A change the design makes in one frame on purpose, or one an open item is to smooth. It covers what happens within
 * [LATE_MS] after [on] ms from the start, and after [off] ms from a turn back; with neither, at any time. Up to [upTo] px.
 * A line is added only with the answer, decision or item it comes from.
 */
internal class Cut(
    val from: String,
    val upTo: Int,
    val on: List<Int> = emptyList(),
    val off: List<Int> = emptyList(),
) {
    /** Whether one frame may stand out in it: not where it may come at any time. */
    val flicks: Boolean get() = on.isNotEmpty() || off.isNotEmpty()

    fun covers(
        after: Double,
        until: Double,
        turnMs: Double?,
    ): Boolean =
        (on.isEmpty() && off.isEmpty()) ||
            on.any { until > it && after < it + LATE_MS } ||
            (turnMs != null && off.any { until > turnMs + it && after < turnMs + it + LATE_MS })

    private companion object {
        /** A popup's first frame, and in the browser a body's first build, come a frame or two after the state. */
        const val LATE_MS = 45
    }
}

internal class Movement(
    val name: String,
    val gesture: Gesture?,
    /** The components it moves. */
    val shows: List<String>,
    /** How long it is watched, ms. */
    val ms: Int,
    /** The fastest an edge of it moves, px a ms: on the slide's curve (ease-out²) twice the way over the time. */
    val pace: Double,
    /** What a tick of the boil moves an edge by, px: the most of 24 seeds of its bodies standing still (B-253). */
    val boil: Int = BOIL,
    val tall: Int = 160,
    /** Its bodies heat, and their colour goes at the heat's rate (B-241). */
    val heat: Boolean = false,
    val cuts: List<Cut> = emptyList(),
    /** The kit's time it starts from, ms. */
    val clockAt: Double = 0.0,
    /** Its bodies let drops go: where none does, a mark of that size that goes at once is a leap. */
    val drops: Boolean = true,
    /** How much of [ms] it is on its way for: a movement that is short beside what it is watched with says it (B-253). */
    val goes: Int = ms,
    val hand: (Hand.(ms: Int, frame: Int) -> Unit)? = null,
    val content: @Composable (on: Boolean) -> Unit,
) {
    /** The same movement of [content]. */
    fun at(content: @Composable (on: Boolean) -> Unit): Movement =
        Movement(name, gesture, shows, ms, pace, boil, tall, heat, cuts, clockAt, drops, goes, hand, content)

    /**
     * How far an edge may go in a frame of [ms], with a tick of the boil in it or without. A hot body's mosaic runs from the
     * press on, not from a tick.
     */
    fun allowed(
        ms: Double,
        ticked: Boolean,
    ): Int = ceil(pace * ms).toInt() + if (ticked || boil == HOT_BOIL) boil else BETWEEN_TICKS
}

/** A screen goes by one mosaic, 80 ms, and the next comes by two, 107 ms a step (B-242). */
private val CHANGE = listOf(0, 80, 187, 294)

/** A body comes by two mosaics, 107 ms a step, and goes by one, 80 ms (the designer's answer 1, B-179). */
private fun tune(upTo: Int) = Cut("the designer's answer 1", upTo, on = listOf(0, 107, 214), off = listOf(0, 80, 160))

/**
 * The mosaic and the dead pixels change over whole at the middle of the way to a body's own instance: after a tick, a frame,
 * half the way and up to a tick more.
 */
private val stills = Cut("B-236", STILLS, on = listOf(290, 335, 380), off = listOf(290, 335, 380))

/** The same of a body that becomes another, which sets off at once. */
private val keyStills = Cut("B-236", STILLS, on = listOf(165, 210), off = listOf(165, 210))

/** The same of a size that went on every frame: it stands for a tick first, and then half the way. */
private val stoodStills = Cut("B-236", STILLS, on = listOf(620, 665, 710))

/** The widest a body's mosaic and its dirty corner are side by side, px. */
private const val STILLS = 27

/** Three steps of 100 ms going, the tune-in coming back. */
private val signalLoss =
    listOf(
        Cut(
            "the designer's answer 3 (B-181)",
            60,
            on = listOf(0, 100, 200, 300),
            off = listOf(0, 100, 107, 200, 214, 300),
        ),
    )

private const val SLIDE = 330.0

/** A held key's repeat, ms. */
private const val KEY_REPEAT = 33

/** What a resting body's tick moves an edge by, px: a drip that lets its drop go draws up (B-253). */
private const val BOIL = 12

/** What an edge may be off the movement's own pace by in a frame with no tick in it, px. */
private const val BETWEEN_TICKS = 7

/** A hot body's tick, px: its running mosaic's blocks of 16 dp come and go, with a sliver of the ones beside them. */
private const val HOT_BOIL = 23

/** The components no movement here shows, each with why. */
internal val unmoved: Map<String, String> =
    mapOf(
        "MutantCardSubtitle" to "a line of text",
        "MutantDivider" to "stands still; the keyframe loss draws it",
        "MutantIcon" to "a glyph",
        "MutantIllustration" to "its reels turn a step a tick, as the design draws them",
        "MutantEmptyState" to "an illustration and its words",
        "MutantScreenClock" to "the clock",
        "MutantTheme" to "the theme",
        "MutantTopAppBar" to "a plate that only boils",
        "MutantTextField" to "a card's body, pressed and focused as the ones here; its caret blinks",
        "MutantSearchResultLoading" to "a cocoon, which changes on its tick",
        "MutantSearchSuggestions" to "a row of chips",
        "MutantDropdown" to "the menu under a chip",
    )

/**
 * Each body has a key of its own, so that no change of a layout gives it another shape (B-253): `ContinuityCoverageTest`
 * holds it.
 */
internal val movements: List<Movement> =
    listOf(
        Movement(
            "bodies pressed",
            Gesture.PressAndRelease,
            listOf(
                "MutantCard",
                "MutantCardTitle",
                "MutantButton",
                "MutantOutlinedButton",
                "MutantTextButton",
                "MutantFab",
                "MutantExtendedFab",
                "MutantIconButton",
                "MutantListItem",
                "MutantSearchResult",
            ),
            ms = 1_100,
            pace = .0,
            boil = HOT_BOIL,
            tall = 400,
            heat = true,
        ) { on -> Pressed(on) },
        Movement("chip pour", Gesture.Pour, listOf("MutantChip"), 450, pace = 2 * 32 / 420.0) { on ->
            MutantChip("Шум", on, {}, key = "chip")
        },
        Movement(
            "checkbox melt",
            Gesture.Melt,
            listOf("MutantCheckbox"),
            400,
            pace = 2 * 12 / SLIDE,
            drops = false,
        ) { on ->
            MutantCheckbox(on, {}, label = "Шум головки", key = "check")
        },
        Movement(
            "radio melt",
            Gesture.Melt,
            listOf("MutantRadioButton"),
            400,
            pace = 2 * 12 / SLIDE,
            drops = false,
        ) { on ->
            MutantRadioButton(on, {}, label = "Моно", key = "radio")
        },
        Movement(
            "table row's mark",
            Gesture.Melt,
            listOf("MutantDataTable"),
            400,
            pace = 2 * 12 / SLIDE,
            drops = false,
        ) { on ->
            MutantDataTable(
                listOf("Эфир", "Шум"),
                listOf(MutantTableColumn("Имя") { it }),
                Modifier.width(200.dp),
                if (on) setOf(1) else emptySet(),
                { _, _ -> },
                key = "table",
            )
        },
        Movement("switch", Gesture.Slide, listOf("MutantSwitch"), 450, pace = 2 * 24 / SLIDE) { on ->
            MutantSwitch(on, {}, label = "Чистый сигнал", key = "switch")
        },
        Movement(
            "slider",
            Gesture.Slide,
            listOf("MutantSlider"),
            450,
            pace = 2 * 200 / SLIDE,
            boil = HOT_BOIL,
            heat = true,
        ) { on ->
            MutantSlider(if (on) 8 else -8, {}, Modifier.width(288.dp), key = "slider")
        },
        Movement(
            "slider dragged",
            Gesture.Slide,
            listOf("MutantSlider"),
            500,
            pace = .8,
            boil = HOT_BOIL,
            heat = true,
            hand = { ms, frame ->
                if (frame == 0) down(Offset(44f, 66f))
                if (ms in 1..300) move(Offset(44f + ms * .5f, 66f))
                if (ms > 320) up()
            },
        ) { _ ->
            var v by remember { mutableIntStateOf(-10) }
            MutantSlider(v, { v = it }, Modifier.width(288.dp), key = "slider")
        },
        Movement(
            "slider by a key",
            Gesture.Slide,
            listOf("MutantSlider"),
            450,
            pace = 2 * 254 / SLIDE,
            boil = HOT_BOIL,
            heat = true,
            hand = { _, frame -> if (frame == 0) key(Key.MoveEnd) },
        ) { _ ->
            var v by remember { mutableIntStateOf(-10) }
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            MutantSlider(v, { v = it }, Modifier.width(288.dp).focusRequester(focus), key = "slider")
        },
        Movement("navigation pill", Gesture.Slide, listOf("MutantNavigationBar"), 400, pace = 2 * 200 / SLIDE) { on ->
            MutantNavigationBar(
                listOf(
                    MutantNavigationItem("Эфир", MutantIcons.Home),
                    MutantNavigationItem("Очередь", MutantIcons.Schedule),
                    MutantNavigationItem("Поиск", MutantIcons.Search),
                ),
                if (on) 2 else 0,
                {},
                windowInsets = WindowInsets(0),
                key = "navbar",
            )
        },
        Movement(
            "date drop",
            Gesture.Slide,
            listOf("MutantDatePicker"),
            400,
            pace = 2 * 110 / SLIDE,
            tall = 280,
        ) { on -> MutantDatePicker(2026, 11, if (on) 18 else 5, {}, { _, _ -> }, key = "calendar") },
        Movement(
            "progress",
            null,
            listOf("MutantLinearProgress", "MutantCircularProgress"),
            260,
            pace = .1,
            drops = false,
        ) { _ ->
            Column {
                MutantLinearProgress(.6f, Modifier.width(200.dp))
                MutantCircularProgress()
            }
        },
        Movement(
            "bodies joined and parted",
            null,
            listOf("MutantMorphGroup"),
            600,
            pace = 2 * MORPH_WAY / SLIDE + NECK_WAIST,
            tall = 200,
        ) { on -> Joined(on) },
        Movement(
            "segmented venom",
            Gesture.Venom,
            listOf("MutantSegmentedButton"),
            800,
            pace = 1.0,
        ) { on ->
            MutantSegmentedButton(
                listOf("SP", "LP", "EP"),
                if (on) 2 else 0,
                {},
                Modifier.width(180.dp),
                key = "segmented",
            )
        },
        Movement(
            "time fields",
            Gesture.Pour,
            listOf("MutantTimePicker"),
            700,
            pace = 2 * 72 / 620.0,
            boil = HOT_BOIL,
            heat = true,
            hand = { _, frame ->
                if (frame == 0) {
                    down(Offset(190f, 50f))
                    up()
                }
            },
        ) { _ -> MutantTimePicker(9, 30, { _, _ -> }, key = "time") },
        Movement(
            "menu venom",
            Gesture.Venom,
            listOf("MutantMenu"),
            800,
            pace = 1.0,
            tall = 240,
        ) { on -> MutantMenu(true, {}, listOf("SP", "LP", "EP"), if (on) 2 else 0, {}, key = "menu") },
        Movement(
            "drawer venom",
            Gesture.Venom,
            listOf("MutantNavigationDrawer"),
            800,
            pace = 1.0,
            tall = 260,
        ) { on -> MutantNavigationDrawer(true, {}, channels, if (on) 2 else 0, {}, key = "drawer") },
        Movement("tabs bar", Gesture.Tabs, listOf("MutantTabs"), 400, pace = 2 * 200 / SLIDE, drops = false) { on ->
            MutantTabs(listOf(MutantTab("Дорожки"), MutantTab("Заметки"), MutantTab("Копии")), if (on) 2 else 0, {})
        },
        Movement(
            "screen change",
            Gesture.ScreenChange,
            listOf("MutantScreen"),
            400,
            pace = .0,
            // The old screen's mosaic for 80 ms, then the new one's two; turned back at one of these, its own at once.
            cuts = listOf(Cut("B-242", 100, on = CHANGE, off = CHANGE + listOf(107, 214))),
        ) { on ->
            MutantScreen(on) {
                MutantCard(Modifier.width(200.dp).height(if (on) 90.dp else 60.dp), key = "s$on") {
                    MutantCardTitle("$on")
                }
            }
        },
        Movement(
            "scroll and fling",
            Gesture.ScrollAndFling,
            listOf("MutantListItem", "MutantCard"),
            500,
            pace = 1.4,
            tall = 220,
            hand = { ms, frame ->
                if (frame == 0) down(Offset(200f, 200f))
                if (ms in 1..120) move(Offset(200f, 200f - ms))
                if (ms > 130) up()
            },
        ) { _ -> Tapes() },
        Movement(
            "dialog",
            Gesture.Dialog,
            listOf("MutantDialog", "MutantDialogAction"),
            400,
            pace = .1,
            tall = 260,
            cuts = listOf(tune(200)),
        ) { on ->
            MutantDialog(on, "Стереть запись?", {}, key = "dialog") { MutantDialogAction("Да", {}, key = "dialog-ok") }
        },
        // B-274: a button and the dialog it opens, each on a clock of its own.
        Movement(
            "a button becomes a dialog",
            Gesture.Dialog,
            listOf("MutantDialog", "MutantMorphKey"),
            700,
            pace = 2 * DIALOG_WAY / SLIDE + KEY_POUR,
            tall = 260,
            cuts = listOf(keyStills),
        ) { on ->
            MutantMorphGroup(Modifier.padding(start = 24.dp, top = 180.dp)) {
                MutantMorphKey("erase") { MutantButton("Стереть", {}, key = "button") }
            }
            MutantDialog(on, "Стереть запись?", {}, key = "dialog", from = "erase") {
                MutantDialogAction("Да", {}, key = "dialog-ok")
            }
        },
        Movement(
            "sheet",
            Gesture.Sheet,
            listOf("MutantBottomSheet"),
            400,
            pace = 2 * 130 / SLIDE,
            tall = 260,
        ) { on ->
            MutantBottomSheet(on, {}, windowInsets = WindowInsets(0), key = "sheet") {
                MutantButton("Готово", {}, key = "button")
            }
        },
        Movement(
            "drawer",
            Gesture.Drawer,
            listOf("MutantNavigationDrawer"),
            400,
            pace = 2 * 288 / SLIDE,
            tall = 260,
        ) { on -> MutantNavigationDrawer(on, {}, channels.take(1), 0, {}, key = "drawer") },
        Movement(
            "menu",
            Gesture.Menu,
            listOf("MutantMenu"),
            300,
            pace = .0,
            tall = 240,
            cuts = listOf(tune(140)),
        ) { on -> MutantMenu(on, {}, listOf("SP", "LP", "EP"), 0, {}, key = "menu") },
        Movement(
            "tooltip",
            Gesture.Tooltip,
            listOf("MutantTooltipBox", "MutantCocoon"),
            1_000,
            pace = .0,
            boil = 16,
            // After the platform's long press.
            cuts = listOf(Cut("the designer's answer 1", 40, on = listOf(500, 607, 714))),
            hand = { _, frame -> if (frame == 0) down(Offset(100f, 120f)) },
        ) { _ ->
            Box(Modifier.padding(top = 70.dp)) {
                MutantTooltipBox("Подсказка", key = "tip") {
                    MutantCocoon(Modifier.size(200.dp, 50.dp), key = "cocoon")
                }
            }
        },
        Movement(
            "snackbar",
            Gesture.Snackbar,
            listOf("MutantSnackbar"),
            400,
            // Down in 200 ms, its mosaic's blocks with it.
            pace = 2 * 64 / 200.0,
            tall = 180,
            cuts = listOf(tune(48)),
        ) { on ->
            Box(Modifier.fillMaxWidth().padding(top = 80.dp)) {
                MutantSnackbar("Добавлено", visible = on, key = "snack")
            }
        },
        // B-272: up from right under the foot by the cube's curve, the FAB lifted over it; no tune-in, so nothing is cut.
        Movement(
            "a snackbar comes under a fab",
            Gesture.Snackbar,
            listOf("MutantSnackbarDock"),
            700,
            pace = 3 * 90 / 200.0,
            tall = 200,
            goes = 480,
        ) { on ->
            Box(Modifier.height(180.dp), contentAlignment = Alignment.BottomStart) {
                MutantSnackbarDock({ MutantFab(MutantIcons.Add, null, {}, key = "fab") }) {
                    MutantSnackbar("Добавлено", visible = on, key = "snack")
                }
            }
        },
        Movement(
            "sheet dragged",
            Gesture.SheetDragged,
            listOf("MutantBottomSheet"),
            700,
            pace = .4,
            boil = HOT_BOIL,
            tall = 260,
            heat = true,
            hand = { ms, frame ->
                if (frame == 0) down(Offset(200f, 170f))
                if (ms in 1..240) move(Offset(200f, 170f + ms * .15f))
                if (ms > 260) up()
            },
        ) { _ ->
            MutantBottomSheet(true, {}, windowInsets = WindowInsets(0), key = "sheet") {
                Box(Modifier.height(130.dp)) { MutantButton("Готово", {}, key = "button") }
            }
        },
        Movement(
            "drawer dragged",
            Gesture.DrawerDragged,
            listOf("MutantNavigationDrawer"),
            700,
            pace = .6,
            boil = HOT_BOIL,
            tall = 260,
            heat = true,
            hand = { ms, frame ->
                if (frame == 0) down(Offset(200f, 200f))
                if (ms in 1..240) move(Offset(200f - ms * .25f, 200f))
                if (ms > 260) up()
            },
        ) { _ -> MutantNavigationDrawer(true, {}, channels.take(1), 0, {}, key = "drawer") },
        Movement(
            "pulled",
            Gesture.PullToRefresh,
            listOf("MutantPullToRefresh"),
            700,
            pace = 1.0,
            tall = 240,
            heat = true,
            hand = { ms, frame ->
                if (frame == 0) down(Offset(200f, 60f))
                if (ms in 1..240) move(Offset(200f, 60f + ms * .8f))
                if (ms > 260) up()
            },
        ) { _ ->
            var refreshing by remember { mutableStateOf(false) }
            MutantPullToRefresh(refreshing, { refreshing = true }, key = "pull") { Tapes() }
        },
        Movement(
            "refreshed",
            Gesture.PullToRefresh,
            listOf("MutantPullToRefresh"),
            1_700,
            pace = 2 * 74 / 300.0,
            tall = 200,
            heat = true,
        ) { on -> MutantPullToRefresh(!on, {}, key = "pull") { Tapes(1) } },
        Movement(
            "carousel",
            Gesture.Carousel,
            listOf("MutantCarousel"),
            400,
            pace = 2 * 234 / SLIDE,
            hand = { _, frame ->
                if (frame == 0) {
                    down(Offset(30f, 80f))
                    up()
                }
            },
        ) { _ ->
            MutantCarousel(
                List(3) { MutantCarouselItem("Кассета $it", "Сторона A") },
                Modifier.width(288.dp),
                rememberPagerState(initialPage = 1) { 3 },
                key = "carousel",
            )
        },
        Movement(
            "a card appears",
            Gesture.CardTunesInAndOut,
            listOf("MutantAppear"),
            400,
            pace = .0,
            cuts = listOf(tune(100)),
        ) { on -> MutantAppear(on) { MutantCard(Modifier.width(200.dp), key = "in") { MutantCardTitle("№3") } } },
        Movement(
            "a cocoon gives way",
            Gesture.CardTunesInAndOut,
            listOf("MutantCocoon", "MutantAppear"),
            400,
            pace = .0,
            boil = 16,
            cuts =
                listOf(
                    tune(100),
                    Cut("the designer's answer 2 (B-229)", 100, on = listOf(0), off = listOf(0, 80, 160)),
                ),
        ) { on ->
            if (on) {
                MutantAppear { MutantCard(Modifier.size(200.dp, 60.dp), key = "of") { MutantCardTitle("№3") } }
            } else {
                MutantCocoon(Modifier.size(200.dp, 60.dp), key = "cocoon")
            }
        },
        Movement(
            "a badge",
            null,
            listOf("MutantBadge"),
            200,
            pace = .0,
            drops = false,
            cuts = listOf(Cut("the designer's answer 1 (B-179)", 60, on = listOf(0), off = listOf(0))),
        ) { on -> if (on) MutantBadge("REC") },
        Movement(
            "a button loses its signal",
            null,
            listOf("MutantButton"),
            500,
            pace = .0,
            cuts = signalLoss,
        ) { on -> MutantButton("Стереть", {}, enabled = !on, key = "button") },
        Movement(
            "focus",
            null,
            listOf("MutantCard"),
            300,
            pace = .0,
        ) { on -> MutantSurface(MutantBody.Card, "focus", Modifier.size(200.dp, 60.dp), focused = on) {} },
        Movement(
            "keyframe loss under a scroll",
            Gesture.KeyframeLossUnderAScroll,
            listOf("MutantKeyframeLoss"),
            1_950,
            pace = .1,
            // Its finger goes a pixel in 25 ms: at 120 Hz two frames of three show nothing new.
            goes = 1_000,
            tall = 240,
            // Blocks of 16 dp dragged on the tick, by the engine's own effect (B-48).
            // It comes over the page, and heals.
            cuts =
                listOf(
                    Cut("B-48", 48),
                    Cut("B-48", 70, on = listOf(410)),
                    // The last third of the band goes at once, its blocks dragged out over the empty page: the owner's answer in B-250.
                    Cut("B-48", 84, on = listOf(1_540)),
                ),
            clockAt = 3_000.0,
            hand = { ms, frame ->
                if (frame == 0) down(Offset(200f, 200f))
                if (ms in 1..1_800) move(Offset(200f, 200f - ms * .04f))
                if (ms > 1_800) up()
            },
        ) { _ ->
            // The loss is one and the same whatever the take's cassette, as its cuts are: the bodies under it are the take's.
            val cassette = LocalMutantCassette.current
            CompositionLocalProvider(LocalMutantCassette provides DEFAULT_CASSETTE) {
                MutantKeyframeLoss {
                    CompositionLocalProvider(LocalMutantCassette provides cassette) { Tapes() }
                }
            }
        },
        Movement(
            "a screen come back to",
            Gesture.ScreenChange,
            listOf("MutantCard", "MutantChip"),
            500,
            pace = .0,
            // Taken out and put back with nothing between, as a caller without `MutantScreen` does it; the chip comes back
            // chosen, half a tick before the next (B-166).
            clockAt = 60.0,
            cuts = listOf(Cut("the caller's own change", 100, on = listOf(0), off = listOf(0))),
        ) { on ->
            var chosen by remember { mutableStateOf(false) }
            if (on) {
                SideEffect { chosen = true }
                MutantCheckbox(true, {}, label = "Другой экран", key = "check")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MutantCard(Modifier.width(200.dp), key = "back") { MutantCardTitle("№3") }
                    MutantChip("Шум", chosen, {}, key = "chip")
                }
            }
        },
        // B-232: from 14 dp apart, one over the other 14, past where they tear, and back past where they catch.
        Movement(
            "neck torn and caught",
            null,
            listOf("MutantMorphGroup"),
            700,
            // The fastest a strand's tip draws back, 40 dp a life over 168 ms and most of it by halfway, and the way itself.
            pace = 2 * NECK_WAY / SLIDE + NECK_TIP,
            tall = 200,
        ) { on -> Joined(!on, 14, NECK_WAY) },
        // B-235: the one that stays keeps its half of the strand, which draws back while the other loses its signal.
        Movement(
            "a joined button loses its signal",
            null,
            listOf("MutantMorphGroup"),
            600,
            pace = NECK_TIP,
            goes = NECK_LIFE,
            cuts = signalLoss,
        ) { on ->
            MutantMorphGroup {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    MutantButton("Да", {}, Modifier.width(90.dp), key = "yes")
                    MutantButton("Стереть", {}, enabled = !on, key = "button")
                }
            }
        },
        // B-236: round to square, small to large, one fill to another, and across the scene.
        Movement(
            "a button becomes a card",
            null,
            listOf("MutantMorphKey"),
            700,
            pace = 2 * KEY_WAY / SLIDE + KEY_POUR,
            tall = 240,
            cuts = listOf(keyStills),
        ) { on ->
            MutantMorphGroup(Modifier.fillMaxWidth().height(200.dp)) {
                Box {
                    MutantMorphKey("note") {
                        if (on) {
                            MutantCard(Modifier.size(200.dp, 120.dp), key = "card") { MutantCardTitle("№3") }
                        } else {
                            MutantFab(MutantIcons.Search, null, {}, Modifier.align(Alignment.BottomEnd), key = "fab")
                        }
                    }
                }
            }
        },
        Movement(
            "a keyed button takes a longer word",
            null,
            listOf("MutantMorphKey"),
            500,
            pace = 2 * WORD_WAY / SLIDE,
        ) { on ->
            MutantMorphGroup {
                MutantMorphKey("word") { MutantButton(if (on) "Стереть всё сразу" else "Да", {}, key = "yes") }
            }
        },
        // B-225: a size that goes on every frame, as `animateContentSize` gives it, and one that is given at once.
        Movement(
            "a card's width is animated",
            null,
            listOf("MutantCard"),
            700,
            pace = 2 * WIDE_WAY / SLIDE,
            tall = 240,
            cuts = listOf(stoodStills),
        ) { on ->
            val way = way(on)
            MutantCard(Modifier.width((WIDE_LEAST + WIDE_WAY * way()).dp), key = "wide") { MutantCardTitle("№3") }
        },
        Movement(
            "a card takes another size",
            null,
            listOf("MutantCard"),
            700,
            pace = 2 * WIDE_WAY / SLIDE,
            tall = 240,
            cuts = listOf(stills),
        ) { on ->
            val size = if (on) DpSize((WIDE_LEAST + WIDE_WAY).dp, 150.dp) else DpSize(WIDE_LEAST.dp, 90.dp)
            MutantCard(Modifier.size(size), key = "size") { MutantCardTitle("№3") }
        },
        // B-237: one within the spacing, which stays joined, and one body that splits into four.
        Movement(
            "a button buds from its neighbour",
            null,
            listOf("MutantAppear"),
            500,
            pace = 2 * BUD_WAY / SLIDE,
        ) { on ->
            MutantMorphGroup {
                MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                MutantAppear(on, Modifier.absoluteOffset(60.dp)) {
                    MutantIconButton(MutantIcons.Search, null, {}, key = "icon-search")
                }
            }
        },
        Movement(
            "a fab splits into four",
            null,
            listOf("MutantAppear"),
            700,
            pace = 2 * SPLIT_WAY / SLIDE,
            tall = 240,
        ) { on ->
            MutantMorphGroup(Modifier.fillMaxWidth().height(200.dp)) {
                Box {
                    MutantMorphKey("fab") {
                        MutantFab(MutantIcons.Search, null, {}, Modifier.align(Alignment.BottomEnd), key = "fab")
                    }
                    for ((i, at) in listOf(80 to 0, 160 to 0, 80 to 72, 0 to 72).withIndex()) {
                        MutantAppear(
                            on,
                            Modifier.align(Alignment.BottomEnd).absoluteOffset(-at.first.dp, -at.second.dp),
                            from = "fab",
                        ) { MutantIconButton(MutantIcons.Home, null, {}, key = "of$i") }
                    }
                }
            }
        },
        Movement(
            "a speed dial opens",
            null,
            listOf("MutantSpeedDial"),
            700,
            pace = 2 * DIAL_WAY / SLIDE,
            tall = 280,
        ) { on ->
            MutantSpeedDial(
                on,
                {},
                MutantIcons.Add,
                null,
                listOf(MutantIcons.Edit, MutantIcons.Share, MutantIcons.Search).map { MutantSpeedDialAction("", it) },
                {},
                Modifier.absoluteOffset(120.dp, 200.dp),
                key = "dial",
            )
        },
        // Its glide aimed anew at every repeat, about five values behind (B-244).
        Movement(
            "slider by a key held",
            Gesture.Slide,
            listOf("MutantSlider"),
            1100,
            pace = 2 * 254 / SLIDE,
            boil = HOT_BOIL,
            heat = true,
            hand = { ms, frame ->
                if (frame == 0 || ms / KEY_REPEAT != (ms - ms / frame) / KEY_REPEAT) key(Key.DirectionRight)
            },
        ) { _ ->
            var v by remember { mutableIntStateOf(-10) }
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            MutantSlider(v, { v = it }, Modifier.width(288.dp).focusRequester(focus), key = "slider")
        },
        // B-256: joined to a neighbour, a body that becomes another, one that goes out of its reach, and one that takes another
        // size or wear keep their necks.
        // B-273: an icon button and the search bar it opens, which takes the focus.
        Movement(
            "an icon button becomes the search bar",
            null,
            listOf("MutantMorphKey", "MutantSearchBar"),
            700,
            pace = 2 * SEARCH_WAY / SLIDE + KEY_POUR,
            tall = 160,
            cuts = listOf(keyStills),
        ) { on ->
            val focus = remember { FocusRequester() }
            LaunchedEffect(on) { if (on) focus.requestFocus() }
            MutantMorphGroup(Modifier.width(300.dp).height(56.dp)) {
                Box {
                    MutantMorphKey("search") {
                        if (on) {
                            MutantSearchBar("", {}, Modifier.fillMaxWidth().focusRequester(focus), key = "bar")
                        } else {
                            MutantIconButton(
                                MutantIcons.Search,
                                null,
                                {},
                                Modifier.align(Alignment.CenterEnd),
                                key = "icon",
                            )
                        }
                    }
                }
            }
        },
        Movement(
            "a joined button takes a longer word",
            null,
            listOf("MutantMorphGroup", "MutantMorphKey"),
            500,
            pace = 2 * WORD_WAY / SLIDE,
        ) { on ->
            MutantMorphGroup {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                    MutantMorphKey("word") { MutantButton(if (on) "Стереть всё сразу" else "Да", {}, key = "yes") }
                }
            }
        },
        Movement(
            "a joined button becomes a card out of reach",
            null,
            listOf("MutantMorphGroup", "MutantMorphKey"),
            700,
            pace = 2 * KEY_WAY / SLIDE + KEY_POUR + NECK_TIP,
            tall = 240,
            cuts = listOf(keyStills),
        ) { on ->
            MutantMorphGroup(Modifier.fillMaxWidth().height(200.dp)) {
                Box {
                    MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                    MutantMorphKey("note") {
                        if (on) {
                            MutantCard(Modifier.absoluteOffset(130.dp, 80.dp).size(140.dp, 100.dp), key = "card") {
                                MutantCardTitle("№3")
                            }
                        } else {
                            MutantFab(MutantIcons.Search, null, {}, Modifier.absoluteOffset(54.dp), key = "fab")
                        }
                    }
                }
            }
        },
        Movement(
            "a joined card's width is animated",
            null,
            listOf("MutantMorphGroup"),
            700,
            pace = 2 * WIDE_WAY / SLIDE,
            tall = 240,
            cuts = listOf(stoodStills),
        ) { on ->
            val way = way(on)
            MutantMorphGroup {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                    MutantCard(Modifier.width((WIDE_LEAST + WIDE_WAY * way()).dp), key = "wide") {
                        MutantCardTitle("№3")
                    }
                }
            }
        },
        Movement(
            "a joined card is focused",
            null,
            listOf("MutantMorphGroup"),
            300,
            pace = .0,
        ) { on ->
            MutantMorphGroup {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                    MutantSurface(MutantBody.Card, "focus", Modifier.size(200.dp, 60.dp), focused = on) {}
                }
            }
        },
        // B-263: the layout moves those after the one that changes.
        Movement(
            "the first of a joined row takes a longer word",
            null,
            listOf("MutantMorphGroup", "MutantMorphKey"),
            500,
            pace = 2 * WORD_WAY / SLIDE,
        ) { on ->
            MutantMorphGroup {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MutantMorphKey("word") { MutantButton(if (on) "Стереть всё" else "Да", {}, key = "yes") }
                    MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                    MutantIconButton(MutantIcons.Search, null, {}, key = "icon-search")
                }
            }
        },
        // B-268: the layout opens a room for the one that comes, and closes it.
        Movement(
            "one buds in the middle of a joined row",
            null,
            listOf("MutantAppear", "MutantMorphGroup"),
            500,
            pace = 2 * ROOM_WAY / SLIDE,
        ) { on ->
            MutantMorphGroup {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                    MutantAppear(on) { MutantButton("Стереть", {}, key = "yes") }
                    MutantIconButton(MutantIcons.Search, null, {}, key = "icon-search")
                }
            }
        },
        // B-269: one comes out of the first and one out of the last, and the row does not part between them.
        Movement(
            "two bud in the middle of a joined row",
            null,
            listOf("MutantAppear", "MutantMorphGroup"),
            500,
            pace = 2 * ROOM_WAY / SLIDE,
        ) { on ->
            MutantMorphGroup {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
                    MutantAppear(on) { MutantIconButton(MutantIcons.Add, null, {}, key = "icon-add") }
                    MutantAppear(on) { MutantIconButton(MutantIcons.Close, null, {}, key = "icon-close") }
                    MutantIconButton(MutantIcons.Search, null, {}, key = "icon-search")
                }
            }
        },
        // B-248: a finger takes the pill in its second, and it is a tongue again.
        Movement(
            "pulled from the pill",
            Gesture.PullToRefresh,
            listOf("MutantPullToRefresh"),
            1_000,
            pace = 1.0,
            tall = 240,
            heat = true,
            hand = { ms, _ ->
                if (held) move(Offset(200f, 90f + (ms - 480).coerceIn(0, 240) * .4f))
                if (ms > 760) {
                    up()
                } else if (ms > 480 && !held) {
                    down(Offset(200f, 90f))
                }
            },
        ) { on -> MutantPullToRefresh(!on, {}, key = "pull") { Tapes() } },
    )

private val channels =
    listOf(MutantDrawerItem("CH 01", "Эфир"), MutantDrawerItem("CH 02", "Шум"), MutantDrawerItem("CH 03", "Снег"))

/** Every body that takes a press and has no movement of its own, pressed at once and let go. */
@Composable
private fun Pressed(on: Boolean) {
    val source = remember { MutableInteractionSource() }
    var held by remember { mutableStateOf<PressInteraction.Press?>(null) }
    LaunchedEffect(on) {
        if (on) {
            source.emit(PressInteraction.Press(Offset(20f, 20f)).also { held = it })
        } else {
            held?.let { source.emit(PressInteraction.Release(it)) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MutantCard(Modifier.width(200.dp), onClick = {}, interactionSource = source, key = "card") {
            MutantCardTitle("№3")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MutantButton("Да", {}, interactionSource = source, key = "yes")
            MutantOutlinedButton("Нет", {}, interactionSource = source, key = "outlined")
            MutantTextButton("Ещё", {}, interactionSource = source, key = "text")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MutantFab(MutantIcons.Search, null, {}, interactionSource = source, key = "fab")
            MutantExtendedFab("Запись", MutantIcons.Home, {}, interactionSource = source, key = "extended")
            MutantIconButton(MutantIcons.Home, null, {}, interactionSource = source, key = "icon-home")
        }
        MutantListItem("Дорожка", onClick = {}, interactionSource = source, key = "row")
        MutantSearchResult("Эфир", "Эф", onClick = {}, interactionSource = source, key = "result")
    }
}

/** How far the bodies of [Joined] are brought together, dp: from out of each other's reach to touching. */
private const val MORPH_WAY = 30

/** The furthest a side of the body goes, dp: the left one of the card and the right one of the button. */
private const val KEY_WAY = 232

/** The furthest a side of the button goes to be the dialog's, dp (B-274). */
private const val DIALOG_WAY = 180

/** How much longer the search bar is than its button, dp (B-273). */
private const val SEARCH_WAY = 252
private const val WORD_WAY = 118

/** The most a budding button's room moves the one after it, or its own far side goes, dp. */
private const val ROOM_WAY = 130

/** The card's fill runs down 190 dp in 620 ms while the body goes, dp a ms. */
private const val KEY_POUR = .31

/** From joined at 14 dp to torn at 32, and the most a strand's tip moves meanwhile, dp a ms. */
private const val NECK_WAY = 18
private const val NECK_TIP = .34

/** The most the waist of a neck closes in at as its bodies part, dp a ms: the most of 24 seeds (B-253). */
private const val NECK_WAIST = .1

/** How long a torn strand draws back, ms. */
private const val NECK_LIFE = 168

/** How much wider the card of B-225's movements becomes, and what it is before, dp. */
private const val WIDE_WAY = 90
private const val WIDE_LEAST = 120

/** The furthest a side of a budding body goes, dp: out of the neighbour's middle to 60 dp from its corner, and to 160. */
private const val BUD_WAY = 78
private const val SPLIT_WAY = 190

/** The same of the third action of a speed dial, 192 dp over its FAB. */
private const val DIAL_WAY = 200

/** 0 to 1 and back on the slide's curve, moved on every frame by its caller's own hand. */
@Composable
private fun way(on: Boolean): () -> Float {
    val clock = readMutantClock()
    var way by remember { mutableFloatStateOf(if (on) 1f else 0f) }
    LaunchedEffect(on) {
        val from = way
        val since = clock.nowMs
        val to = if (on) 1f else 0f
        while (way != to) {
            withFrameNanos { }
            val p = ((clock.nowMs - since) / SLIDE).coerceIn(0.0, 1.0).toFloat()
            way = from + (to - from) * (1 - (1 - p) * (1 - p))
        }
    }
    return { way }
}

/** Two pairs in a group each (B-233), side by side and one over the other, brought together on the slide's curve and back. */
@Composable
private fun Joined(
    on: Boolean,
    least: Int = 0,
    way0: Int = MORPH_WAY,
) {
    val way = way(on)
    Box {
        MutantMorphGroup {
            MutantButton("Да", {}, Modifier.width(90.dp), key = "yes")
            MutantButton(
                "Нет",
                {},
                Modifier.absoluteOffset { IntOffset(90 + (least + (1 - way()) * way0).roundToInt(), 0) }.width(90.dp),
                key = "no",
            )
        }
        MutantMorphGroup(Modifier.absoluteOffset(200.dp)) {
            MutantIconButton(MutantIcons.Home, null, {}, key = "icon-home")
            MutantIconButton(
                MutantIcons.Search,
                null,
                {},
                Modifier.absoluteOffset { IntOffset(0, 62 + (least + (1 - way()) * way0).roundToInt()) },
                key = "icon-search",
            )
        }
    }
}

/** A list to scroll: [count] pairs of a row and a small card. */
@Composable
private fun Tapes(count: Int = 6) {
    Column(Modifier.width(288.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        repeat(count) { i ->
            MutantListItem("Дорожка $i", key = "t$i")
            MutantCard(Modifier.width(120.dp), key = "c$i") { MutantCardTitle("№$i") }
        }
    }
}
