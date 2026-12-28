package io.github.youndie.mutant.sample.motion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantBottomSheet
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.components.MutantCard
import io.github.youndie.mutant.components.MutantCardSubtitle
import io.github.youndie.mutant.components.MutantCardTitle
import io.github.youndie.mutant.components.MutantCarousel
import io.github.youndie.mutant.components.MutantCarouselItem
import io.github.youndie.mutant.components.MutantCheckbox
import io.github.youndie.mutant.components.MutantChip
import io.github.youndie.mutant.components.MutantDataTable
import io.github.youndie.mutant.components.MutantDialog
import io.github.youndie.mutant.components.MutantDialogAction
import io.github.youndie.mutant.components.MutantDrawerItem
import io.github.youndie.mutant.components.MutantListItem
import io.github.youndie.mutant.components.MutantMenu
import io.github.youndie.mutant.components.MutantNavigationBar
import io.github.youndie.mutant.components.MutantNavigationDrawer
import io.github.youndie.mutant.components.MutantNavigationItem
import io.github.youndie.mutant.components.MutantPullToRefresh
import io.github.youndie.mutant.components.MutantRadioButton
import io.github.youndie.mutant.components.MutantSegmentedButton
import io.github.youndie.mutant.components.MutantSlider
import io.github.youndie.mutant.components.MutantSnackbar
import io.github.youndie.mutant.components.MutantSwitch
import io.github.youndie.mutant.components.MutantTab
import io.github.youndie.mutant.components.MutantTableColumn
import io.github.youndie.mutant.components.MutantTabs
import io.github.youndie.mutant.components.MutantTooltipBox
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.MutantAppear
import io.github.youndie.mutant.surface.MutantKeyframeLoss
import io.github.youndie.mutant.surface.MutantScreen
import io.github.youndie.mutant.surface.mutantTape
import io.github.youndie.mutant.theme.MutantTheme

/**
 * The pages of one visit, each made as its turn comes, so that every visit starts from the same state and none keeps the pages
 * it has left (B-276). [late] holds the next frame up.
 */
internal fun motionPages(
    host: MotionHost,
    late: () -> Unit,
): List<() -> MotionPage> =
    listOf(
        { blankPage(host, late) },
        { controlsPage(host) },
        { choicesPage(host) },
        { listPage(host) },
        { overlaysPage(host) },
        { windowsPage(host) },
        // The kit's loss comes 3.5 s after its screen's clock starts and every 9 s after that: two fresh screens are
        // sooner than two losses of one.
        { lossPage(host) },
        { lossPage(host) },
    )

/** Aims [target] at what this stands on. */
private fun Modifier.aim(
    host: MotionHost,
    target: MotionTarget,
) = then(host.pin(target)).onGloballyPositioned { target.at = it }

/** A page as the sample's screens stand: the theme running, its ground, the Tape over it, a phone's width. */
@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    MutantTheme(reduceMotion = false) {
        Box(Modifier.fillMaxSize().background(MutantTheme.colors.background).mutantTape()) {
            Column(
                Modifier.widthIn(max = 390.dp).padding(start = 16.dp, top = 64.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

private fun blankPage(
    host: MotionHost,
    late: () -> Unit,
): MotionPage {
    val page = MotionTarget()
    var touches = 0
    val felt = { touches }
    val tap = MotionPart(MotionKind.Blank, "tap", felt) { tap(page) }
    val drag = MotionPart(MotionKind.Blank, "drag", felt) { drag(page, 0f, -160f, 240) }
    return MotionPage(
        listOf(
            tap,
            drag,
            tap,
            drag,
            MotionPart(MotionKind.Late, "tap", felt) {
                tap(page)
                late()
            },
        ),
        QUIET_MS,
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0xFF10142A)).aim(host, page).pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                        touches++
                    }
                }
            },
        )
    }
}

private fun controlsPage(host: MotionHost): MotionPage {
    val card = MotionTarget()
    val button = MotionTarget()
    val row = MotionTarget()
    val chip = MotionTarget()
    val checkbox = MotionTarget()
    val radio = MotionTarget()
    val switch = MotionTarget()
    val slider = MotionTarget()
    var clicks by mutableIntStateOf(0)
    var noise by mutableStateOf(false)
    var hiss by mutableStateOf(false)
    var mono by mutableStateOf(true)
    var clean by mutableStateOf(false)
    var speed by mutableIntStateOf(-8)
    return MotionPage(
        listOf(
            MotionPart(MotionKind.PressAndRelease, "card", { clicks }) { tap(card, heldMs = PRESS_MS) },
            MotionPart(MotionKind.PressAndRelease, "button", { clicks }) { tap(button, heldMs = PRESS_MS) },
            MotionPart(MotionKind.PressAndRelease, "list item", { clicks }) { tap(row, heldMs = PRESS_MS) },
            MotionPart(MotionKind.Pour, "chip in", { noise }) { tap(chip) },
            MotionPart(MotionKind.Pour, "chip out", { noise }) { tap(chip) },
            MotionPart(MotionKind.Melt, "checkbox", { hiss }) { tap(checkbox) },
            MotionPart(MotionKind.Melt, "radio", { mono }) { tap(radio) },
            MotionPart(MotionKind.Slide, "switch", { clean }) { tap(switch) },
            MotionPart(MotionKind.Slide, "slider dragged", { speed }) { drag(slider, 180f, 0f, 300, x = 44f, y = 66f) },
        ),
    ) {
        Page {
            MutantCard(Modifier.fillMaxWidth().aim(host, card), onClick = { clicks++ }, key = "motion-card") {
                MutantCardTitle("Кассета 01")
                MutantCardSubtitle("Запись 12:00")
            }
            MutantListItem(
                "Дорожка",
                Modifier.aim(host, row),
                supporting = "Сторона A",
                leadingIcon = MutantIcons.Home,
                onClick = { clicks++ },
                key = "motion-row",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                MutantButton("Запись", { clicks++ }, Modifier.aim(host, button), key = "motion-button")
                MutantChip("Шум", noise, { noise = !noise }, Modifier.aim(host, chip), key = "motion-chip")
            }
            MutantCheckbox(hiss, { hiss = it }, Modifier.aim(host, checkbox), "Шум головки", key = "motion-check")
            MutantRadioButton(mono, { mono = true }, label = "Моно", key = "motion-mono")
            MutantRadioButton(!mono, { mono = false }, Modifier.aim(host, radio), "Стерео", key = "motion-stereo")
            MutantSwitch(clean, { clean = it }, Modifier.aim(host, switch), "Чистый сигнал", key = "motion-switch")
            MutantSlider(speed, { speed = it }, Modifier.width(288.dp).aim(host, slider), key = "motion-slider")
        }
    }
}

private fun choicesPage(host: MotionHost): MotionPage {
    val segmented = MotionTarget()
    val tabs = MotionTarget()
    val table = MotionTarget()
    val bar = MotionTarget()
    val carousel = MotionTarget()
    var speed by mutableIntStateOf(0)
    var tab by mutableIntStateOf(0)
    var marked by mutableStateOf(emptySet<Int>())
    var place by mutableIntStateOf(0)
    var card by mutableStateOf(false)
    val pager = PagerState { 5 }
    val shown = { pager.currentPage }
    return MotionPage(
        listOf(
            MotionPart(MotionKind.Venom, "segmented", { speed }) { tap(segmented, x = 300f) },
            MotionPart(MotionKind.Tabs, "forth", { tab }) { tap(tabs, x = 150f) },
            MotionPart(MotionKind.Tabs, "back", { tab }) { tap(tabs, x = 40f) },
            MotionPart(MotionKind.Melt, "table row", { marked }) { tap(table, x = 24f) },
            MotionPart(MotionKind.Slide, "navigation pill", { place }) { tap(bar, x = 300f) },
            MotionPart(MotionKind.Carousel, "forth", shown) { drag(carousel, -200f, 0f, 150, x = 260f) },
            MotionPart(MotionKind.Carousel, "back", shown) { drag(carousel, 200f, 0f, 150, x = 60f) },
            MotionPart(MotionKind.CardTunesInAndOut, "in") { app { card = true } },
            MotionPart(MotionKind.CardTunesInAndOut, "out") { app { card = false } },
        ),
    ) {
        Page {
            MutantSegmentedButton(
                listOf("SP", "LP", "EP"),
                speed,
                { speed = it },
                Modifier.fillMaxWidth().aim(host, segmented),
                key = "motion-speed",
            )
            MutantTabs(
                listOf(MutantTab("Дорожки"), MutantTab("Заметки"), MutantTab("Копии")),
                tab,
                { tab = it },
                Modifier.aim(host, tabs),
            )
            MutantDataTable(
                listOf("Эфир", "Шум", "Снег"),
                listOf(MutantTableColumn("Имя") { it }),
                Modifier.fillMaxWidth().aim(host, table),
                marked,
                { row, on -> marked = if (on) marked + row else marked - row },
                key = "motion-table",
            )
            MutantCarousel(
                List(5) { MutantCarouselItem("Кассета $it", "Сторона A") },
                Modifier.fillMaxWidth().aim(host, carousel),
                pager,
                key = "motion-carousel",
            )
            MutantNavigationBar(
                listOf(
                    MutantNavigationItem("Эфир", MutantIcons.Home),
                    MutantNavigationItem("Очередь", MutantIcons.Schedule),
                    MutantNavigationItem("Поиск", MutantIcons.Search),
                ),
                place,
                { place = it },
                Modifier.aim(host, bar),
                WindowInsets(0),
                key = "motion-bar",
            )
            MutantAppear(card) {
                MutantCard(Modifier.fillMaxWidth(), key = "motion-new") { MutantCardTitle("Новая запись") }
            }
        }
    }
}

private fun listPage(host: MotionHost): MotionPage {
    val list = MotionTarget()
    val state = LazyListState()
    var refreshing by mutableStateOf(false)
    val at = { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
    return MotionPage(
        listOf(
            MotionPart(MotionKind.PullToRefresh, "pulled", { refreshing }) { drag(list, 0f, 170f, 240, y = 60f) },
            MotionPart(MotionKind.PullToRefresh, "refreshed") { app { refreshing = false } },
            MotionPart(MotionKind.ScrollAndFling, "down", at) { drag(list, 0f, -260f, 130, y = 400f) },
            MotionPart(MotionKind.ScrollAndFling, "up", at) { drag(list, 0f, 200f, 130, y = 160f) },
        ),
    ) {
        Page {
            MutantPullToRefresh(
                refreshing,
                { refreshing = true },
                Modifier.fillMaxSize().aim(host, list),
                key = "motion-pull",
            ) {
                LazyColumn(Modifier.fillMaxSize(), state, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(60) { Recording(it) }
                }
            }
        }
    }
}

/** A row of the list, every third one a card. */
@Composable
private fun Recording(i: Int) {
    if (i % 3 == 2) {
        MutantCard(Modifier.fillMaxWidth(), key = "motion-c$i") {
            MutantCardTitle("Кассета $i")
            MutantCardSubtitle("Сторона A")
        }
    } else {
        MutantListItem("Дорожка $i", supporting = "03:2${i % 10}", leadingIcon = MutantIcons.Home, key = "motion-r$i")
    }
}

/** What stands under the windows of [overlaysPage] and [windowsPage]. */
@Composable
private fun Under() {
    repeat(3) { Recording(it) }
}

private fun overlaysPage(host: MotionHost): MotionPage {
    val menuOpens = MotionTarget()
    val menu = MotionTarget()
    val tip = MotionTarget()
    val leaves = MotionTarget()
    var menuOpen by mutableStateOf(false)
    var speed by mutableIntStateOf(0)
    var added by mutableStateOf(false)
    var screen by mutableIntStateOf(0)
    val rowDp = 36f
    return MotionPage(
        listOf(
            MotionPart(MotionKind.Menu, "in", { menuOpen }) { tap(menuOpens) },
            MotionPart(MotionKind.Venom, "menu", { speed }) { tap(menu, x = 100f, y = rowDp * 2.5f) },
            // A press on the chosen row goes to the caller, who closes the menu on it.
            MotionPart(MotionKind.Menu, "out", { menuOpen }) { tap(menu, x = 100f, y = rowDp * 2.5f) },
            MotionPart(MotionKind.Tooltip, "in") {
                press(tip)
                wait(LONG_PRESS_MS)
                app {}
            },
            MotionPart(MotionKind.Tooltip, "out") {
                release()
                wait(LINGER_MS)
                app {}
            },
            MotionPart(MotionKind.Snackbar, "in") { app { added = true } },
            MotionPart(MotionKind.Snackbar, "out") { app { added = false } },
            MotionPart(MotionKind.ScreenChange, "forth", { screen }) { tap(leaves) },
            MotionPart(MotionKind.ScreenChange, "back", { screen }) { tap(leaves) },
        ),
    ) {
        Page {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    MutantButton("Скорость", { menuOpen = true }, Modifier.aim(host, menuOpens), key = "motion-menu-by")
                    MutantMenu(
                        menuOpen,
                        { menuOpen = false },
                        listOf("SP", "LP", "EP"),
                        speed,
                        { if (it == speed) menuOpen = false else speed = it },
                        Modifier.aim(host, menu),
                        key = "motion-menu",
                    )
                }
                MutantTooltipBox("Перемотать", key = "motion-tip") {
                    MutantChip("Плёнка", false, {}, Modifier.aim(host, tip), key = "motion-tip-chip")
                }
            }
            MutantButton("Дальше", { screen = 1 - screen }, Modifier.aim(host, leaves), key = "motion-leave")
            MutantScreen(screen) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(4) { Recording(it + screen * 10) }
                }
            }
            MutantSnackbar("Добавлено", visible = added, key = "motion-snack")
        }
    }
}

private fun windowsPage(host: MotionHost): MotionPage {
    val sheetOpens = MotionTarget()
    val sheetDone = MotionTarget()
    val sheetBody = MotionTarget()
    val drawerOpens = MotionTarget()
    val drawer = MotionTarget()
    val dialogOpens = MotionTarget()
    val dialogKeeps = MotionTarget()
    var sheetOpen by mutableStateOf(false)
    var drawerOpen by mutableStateOf(false)
    var dialogOpen by mutableStateOf(false)
    var channel by mutableIntStateOf(0)
    // Let go before either is far enough or fast enough to close: it settles back.
    val sheetDrag = MotionPart(MotionKind.SheetDragged, "down and back") { drag(sheetBody, 0f, 44f, 240) }
    val drawerDrag =
        MotionPart(MotionKind.DrawerDragged, "aside and back") { drag(drawer, -60f, 0f, 240, x = 200f, y = 420f) }
    return MotionPage(
        listOf(
            MotionPart(MotionKind.Sheet, "in", { sheetOpen }) { tap(sheetOpens) },
            sheetDrag,
            sheetDrag,
            MotionPart(MotionKind.Sheet, "out", { sheetOpen }) { tap(sheetDone) },
            MotionPart(MotionKind.Drawer, "in", { drawerOpen }) { tap(drawerOpens) },
            drawerDrag,
            drawerDrag,
            MotionPart(MotionKind.Venom, "drawer", { channel }) { tap(drawer, x = 120f, y = DRAWER_THIRD_Y) },
            // The scrim, past the drawer's 288 dp.
            MotionPart(MotionKind.Drawer, "out", { drawerOpen }) { tap(drawer, x = 340f, y = 420f) },
            MotionPart(MotionKind.Dialog, "in", { dialogOpen }) { tap(dialogOpens) },
            MotionPart(MotionKind.Dialog, "out", { dialogOpen }) { tap(dialogKeeps) },
        ),
    ) {
        Page {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MutantButton("Лист", { sheetOpen = true }, Modifier.aim(host, sheetOpens), key = "motion-sheet-by")
                MutantButton("Каналы", { drawerOpen = true }, Modifier.aim(host, drawerOpens), key = "motion-drawer-by")
                MutantButton(
                    "Стереть",
                    { dialogOpen = true },
                    Modifier.aim(host, dialogOpens),
                    key = "motion-dialog-by",
                )
            }
            Under()
        }
        MutantTheme(reduceMotion = false) {
            MutantBottomSheet(sheetOpen, { sheetOpen = false }, windowInsets = WindowInsets(0), key = "motion-sheet") {
                Box(Modifier.fillMaxWidth().height(120.dp).aim(host, sheetBody)) { MutantCardTitle("Скорость") }
                MutantButton("Готово", { sheetOpen = false }, Modifier.aim(host, sheetDone), key = "motion-sheet-ok")
            }
            MutantNavigationDrawer(
                drawerOpen,
                { drawerOpen = false },
                listOf(
                    MutantDrawerItem("CH 01", "Эфир"),
                    MutantDrawerItem("CH 02", "Шум"),
                    MutantDrawerItem("CH 03", "Снег"),
                ),
                channel,
                { channel = it },
                Modifier.aim(host, drawer),
                key = "motion-drawer",
            )
            MutantDialog(dialogOpen, "Стереть запись?", { dialogOpen = false }, key = "motion-dialog") {
                MutantDialogAction("Отмена", { dialogOpen = false }, Modifier.aim(host, dialogKeeps))
                MutantDialogAction("Стереть", {}, primary = true)
            }
        }
    }
}

private fun lossPage(host: MotionHost): MotionPage {
    val list = MotionTarget()
    val state = LazyListState()
    val at = { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
    return MotionPage(
        listOf(
            MotionPart(MotionKind.KeyframeLossUnderAScroll, "loss", at) {
                // From before the loss starts, 3.5 s into the page, to when the longest has healed, 1775 ms on.
                wait(LOSS_AT_MS - SETTLED_MS)
                begin()
                drag(list, 0f, -120f, 2_000, y = 400f)
                wait(HEALED_BY_MS)
                app {}
            },
        ),
    ) {
        Page {
            MutantKeyframeLoss(Modifier.fillMaxSize().aim(host, list)) {
                LazyColumn(Modifier.fillMaxSize(), state, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(60) { Recording(it) }
                }
            }
        }
    }
}

/** A deliberate press, long enough for a body to heat. */
private const val PRESS_MS = 160

/** Past every platform's long press (400 to 500 ms) with the frame it is noticed in. */
private const val LONG_PRESS_MS = 560

/** As long as a touched tooltip stays after the finger, 1500 ms, with the frame it is noticed in. */
private const val LINGER_MS = 1_540

private const val SETTLED_MS = 1_000
private const val LOSS_AT_MS = 3_300
private const val HEALED_BY_MS = 200
private const val DRAWER_THIRD_Y = 170f

/**
 * B-280: what the blank page waits before its first touch. It is the only quiet page and comes after the heaviest, and once a page
 * has gone quiet V8 collects what the ones before it left, more than once: 40 to 100 ms of the Pixel's main thread each time, the
 * last of them some 18 s after the page opened, and none in the minute after. The floor is what the host gives a page that does
 * nothing, with nothing of another's to clear away.
 */
private const val QUIET_MS = 30_000
