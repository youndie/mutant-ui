package io.github.youndie.mutant.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.mutant.components.MutantDrawerItem
import io.github.youndie.mutant.components.MutantIconButton
import io.github.youndie.mutant.components.MutantNavigationBar
import io.github.youndie.mutant.components.MutantNavigationDrawer
import io.github.youndie.mutant.components.MutantNavigationItem
import io.github.youndie.mutant.components.MutantSnackbar
import io.github.youndie.mutant.components.MutantSnackbarDock
import io.github.youndie.mutant.components.MutantTooltipBox
import io.github.youndie.mutant.components.MutantTopAppBar
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.MutantScreen
import io.github.youndie.mutant.theme.MutantTheme
import kotlinx.coroutines.delay

/** The demo app's four destinations, the navigation bar's and the drawer's, in their order. */
internal enum class DemoTab { OnAir, Queue, Search, Settings }

/**
 * Where the demo app stands: its tab, the cassette open over it (an index into [archive], or none), whether the drawer
 * is out, and whether the erase dialog is up — the Settings phone opens with it, as the design's third screen does.
 */
@Stable
internal class DemoNav(
    tab: DemoTab = DemoTab.OnAir,
    open: Int? = null,
    erasing: Boolean = false,
) {
    var tab by mutableStateOf(tab)
    var open by mutableStateOf(open)

    /** The recording's tab, per tape opened: kept here, so the phone's keyframe loss hears it switch (B-198). */
    val pages = mutableStateMapOf<Int, Int>()

    /** The screen the phone shows, for its keyframe loss (B-198): the tab, or the tape opened over it and its tab. */
    val screen: Any get() = open?.let { it to (pages[it] ?: 0) } ?: tab

    /** What takes the whole phone: a tab, or the tape opened over it. A page of the tape is a screen of its own inside. */
    val place: Any get() = open ?: tab

    /** The tab bar's menu button: the drawer it opens, and the dialog the Settings tab opens under, give focus back to it. */
    val menu = FocusRequester()
    var drawer by mutableStateOf(false)
    var erasing by mutableStateOf(erasing)

    fun go(to: DemoTab) {
        tab = to
        open = null
        drawer = false
    }
}

/** One tape of the archive the demo browses. [kind] is the chip it is filed under: 1 recordings, 2 noise. */
internal class Cassette(
    val title: String,
    val side: String,
    val length: String,
    val channel: String,
    val kind: Int,
    val favourite: Boolean,
)

internal fun archive(s: SampleStrings): List<Cassette> =
    listOf(
        Cassette(s.untitled, s.sideA, "46:00", "CH 03", 1, false),
        Cassette(s.nightTuesday, s.recordedOver, "12:04", "CH 03", 1, true),
        Cassette(s.testCard, s.fourthGeneration, "08:30", "CH 01", 2, false),
        Cassette(s.rain, s.sideB, "31:12", "CH 05", 1, true),
        Cassette(s.staticBetween, s.noiseNine, "09:02", "CH 07", 2, false),
        Cassette(s.weather, s.recordedOverTwenty, "20:40", "CH 02", 1, false),
        Cassette(s.lateRepeat, s.longPlay, "1:58:10", "CH 03", 1, true),
    )

/**
 * The demo app inside one phone (B-96): the navigation bar and the drawer move between the four tabs, a cassette opens
 * the recording over them, and its back arrow returns. Each tab keeps its scroll and its fields while another is shown.
 */
@Composable
internal fun DemoApp(
    nav: DemoNav,
    s: SampleStrings,
) {
    val tapes = remember(s) { archive(s) }
    val queue = remember(s) { mutableStateListOf(tapes[3], tapes[5], tapes[6]) }
    val holder = rememberSaveableStateHolder()
    // Each tab draws the bar over its content and under its own sheets and dialogs; the bar moves between tabs whole,
    // so its pill slides from the tab left to the tab taken.
    val bar: @Composable BoxScope.() -> Unit =
        remember(s, nav) {
            movableContentWithReceiverOf<BoxScope> {
                // B-174: moving to the new tab detaches the bar, and the focused item loses the focus with it; an item
                // taken from the keyboard gets the focus back once the bar stands in the new tab.
                val focusManager = LocalFocusManager.current
                val barFocus = remember { FocusRequester() }
                val keys = remember { DemoBarFocus() }
                LaunchedEffect(nav.tab) {
                    val to = keys.refocus ?: return@LaunchedEffect
                    keys.refocus = null
                    withFrameNanos { }
                    if (barFocus.requestFocus()) repeat(to) { focusManager.moveFocus(FocusDirection.Next) }
                }
                MutantNavigationBar(
                    listOf(
                        MutantNavigationItem(s.onAir, MutantIcons.Home),
                        MutantNavigationItem(s.queue, MutantIcons.Schedule, badge = "${queue.size}"),
                        MutantNavigationItem(s.find, MutantIcons.Search),
                        MutantNavigationItem(s.settings, MutantIcons.Settings),
                    ),
                    nav.tab.ordinal,
                    {
                        if (keys.held) keys.refocus = it
                        nav.go(DemoTab.entries[it])
                    },
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                        .focusRequester(barFocus)
                        .onFocusChanged { keys.held = it.hasFocus },
                    windowInsets = WindowInsets(0),
                    key = "navbar",
                )
            }
        }
    // B-242: a screen leaves through a mosaic only where the same MutantScreen shows the next one, so one goes from tab to
    // tab with the bar, and another over the bar with what floats there.
    val stage = remember(nav, bar) { DemoStage(nav, bar) }
    Box(Modifier.fillMaxSize()) {
        val open = nav.open
        if (open != null) {
            holder.SaveableStateProvider("recording-$open") { Recording(s, tapes[open], nav, tape = open, stage) }
        } else {
            holder.SaveableStateProvider(nav.tab) {
                when (nav.tab) {
                    DemoTab.OnAir -> Library(s, tapes, queue, nav, stage)
                    DemoTab.Queue -> Queue(s, queue, nav, tapes, stage)
                    DemoTab.Search -> Search(s, tapes, nav, stage)
                    DemoTab.Settings -> Settings(s, nav, stage)
                }
            }
        }
        MutantNavigationDrawer(
            nav.drawer,
            { nav.drawer = false },
            s.channelNames.mapIndexed { i, name -> MutantDrawerItem("CH 0${i + 1}", name) },
            nav.tab.ordinal,
            { nav.go(DemoTab.entries[it]) },
            title = s.channels,
            returnFocusTo = nav.menu,
            key = "demo-drawer",
        )
    }
}

/**
 * What the demo's screens share: the place their content stands in, the navigation bar over it and what floats over the
 * bar. Each moves whole from the screen left to the screen taken.
 */
internal class DemoStage(
    nav: DemoNav,
    private val bar: @Composable BoxScope.() -> Unit,
) {
    private val under =
        movableContentOf<@Composable () -> Unit> { content -> MutantScreen(nav.place) { content() } }
    private val over =
        movableContentOf<@Composable BoxScope.() -> Unit> { content ->
            MutantScreen(nav.place, Modifier.fillMaxSize()) { Box(content = content) }
        }

    /**
     * A screen's [content], which tunes in as the bar's pill starts for it, once the one before it has left; the bar, unless
     * [bare]; and what floats over it: the screen's own button, or its message.
     */
    @Composable
    fun Screen(
        box: BoxScope,
        bare: Boolean = false,
        floating: @Composable BoxScope.() -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        under(content)
        if (!bare) box.bar()
        over(floating)
    }
}

/** What a screen of the demo has just done, said by a snackbar for four seconds, with a way back where there is one. */
@Stable
internal class DemoMessage {
    var visible by mutableStateOf(false)
        private set
    var text by mutableStateOf("")
        private set
    var undo by mutableStateOf<(() -> Unit)?>(null)
        private set
    private var said by mutableIntStateOf(0)

    fun show(
        text: String,
        undo: (() -> Unit)? = null,
    ) {
        this.text = text
        this.undo = undo
        visible = true
        said++
    }

    fun hide() {
        visible = false
    }

    @Composable
    fun HideInTime() {
        LaunchedEffect(said) {
            if (said == 0) return@LaunchedEffect
            delay(MESSAGE_MS)
            hide()
        }
    }

    private companion object {
        const val MESSAGE_MS = 4_000L
    }
}

/** B-283: a tab's button over its navigation bar, [message]'s snackbar lifting it as it comes up. */
@Composable
internal fun DemoDock(
    box: BoxScope,
    s: SampleStrings,
    message: DemoMessage,
    fab: @Composable () -> Unit,
) = with(box) {
    MutantSnackbarDock(
        fab,
        // Its own foot is 18 dp: the button stands 84 over the screen's, clear of the bar.
        Modifier.align(Alignment.BottomCenter).padding(bottom = 66.dp),
        windowInsets = WindowInsets(0),
    ) {
        MutantSnackbar(
            message.text,
            visible = message.visible,
            actionLabel = if (message.undo != null) s.undo else null,
            onAction = {
                message.undo?.invoke()
                message.hide()
            },
            key = "demo-message",
        )
    }
}

/** An icon action of a bar with its name over it on hover, a long press or keyboard focus. */
@Composable
internal fun BarAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    MutantTooltipBox(label, key = label) { MutantIconButton(icon, label, onClick, modifier, key = "bar-$label") }
}

/** A tab's top bar: the menu opens the drawer. */
@Composable
internal fun TabBar(
    title: String,
    s: SampleStrings,
    nav: DemoNav,
    status: String? = null,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    MutantTopAppBar(
        title,
        navigationIcon = {
            BarAction(
                MutantIcons.Menu,
                s.menu,
                Modifier.focusRequester(nav.menu),
            ) { nav.drawer = true }
        },
        status = status,
        windowInsets = WindowInsets(0),
        actions = actions,
        key = "0",
    )
}

@Composable
internal fun Osd(
    text: String,
    color: Color = MutantTheme.colors.textOsd,
    size: Int = 20,
    tracking: Float = 1f,
) {
    BasicText(text, style = MutantTheme.textStyles.osd(size.sp).copy(color = color, letterSpacing = tracking.sp))
}

/** A tab's content under its bar: scrolls, and leaves room at the end for the navigation bar over it. */
@Composable
internal fun TabScroll(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        content()
        Spacer(Modifier.height(112.dp))
    }
}

/** Whether the navigation bar holds the focus, and the item to give it back to once the bar has moved to a new tab. */
private class DemoBarFocus {
    var held = false
    var refocus: Int? = null
}
