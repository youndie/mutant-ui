package io.github.youndie.mutant.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.youndie.mutant.components.MutantBottomSheet
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.components.MutantCard
import io.github.youndie.mutant.components.MutantCardSubtitle
import io.github.youndie.mutant.components.MutantCardTitle
import io.github.youndie.mutant.components.MutantCarousel
import io.github.youndie.mutant.components.MutantCarouselItem
import io.github.youndie.mutant.components.MutantChip
import io.github.youndie.mutant.components.MutantCocoon
import io.github.youndie.mutant.components.MutantEmptyState
import io.github.youndie.mutant.components.MutantIconButton
import io.github.youndie.mutant.components.MutantSearchBar
import io.github.youndie.mutant.components.MutantSegmentedButton
import io.github.youndie.mutant.components.MutantSpeedDial
import io.github.youndie.mutant.components.MutantSpeedDialAction
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.illustration.MutantIllustrationKind
import io.github.youndie.mutant.surface.MutantAppear
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantMorphKey
import io.github.youndie.mutant.surface.MutantScreen
import io.github.youndie.mutant.theme.MutantTheme
import kotlinx.coroutines.delay

@Composable
internal fun Library(
    s: SampleStrings,
    tapes: List<Cassette>,
    queue: SnapshotStateList<Cassette>,
    nav: DemoNav,
    stage: DemoStage,
) {
    var chosen by rememberSaveable { mutableIntStateOf(1) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val message = remember { DemoMessage() }
    message.HideInTime()
    var sheet by remember { mutableStateOf(false) }
    var speed by remember { mutableIntStateOf(0) }
    val shown =
        tapes.withIndex().filter { (_, t) ->
            val filed =
                when (chosen) {
                    0 -> true
                    3 -> t.favourite
                    else -> t.kind == chosen
                }
            filed && (query.isBlank() || t.title.contains(query.trim(), ignoreCase = true))
        }
    Box(Modifier.fillMaxSize()) {
        stage.Screen(
            this,
            // The button is the screen's own: it comes and leaves with it. B-283: what it can do buds out of it, and a message
            // lifts it.
            floating = {
                DemoDock(this, s, message) {
                    MutantSpeedDial(
                        adding,
                        { adding = it },
                        MutantIcons.Add,
                        s.add,
                        listOf(
                            MutantSpeedDialAction(s.newRecording, MutantIcons.Edit),
                            MutantSpeedDialAction(s.putInQueue, MutantIcons.Schedule),
                            MutantSpeedDialAction(s.copyToBlank, MutantIcons.Share),
                        ),
                        { action ->
                            when (action) {
                                0 -> {
                                    sheet = true
                                }

                                1 -> {
                                    val next = shown.map { it.value }.firstOrNull { it !in queue }
                                    if (next != null) queue.add(next)
                                    message.show(s.queued) { if (next != null) queue.remove(next) }
                                }

                                else -> {
                                    message.show(s.copyStarted)
                                }
                            }
                        },
                        key = "fab",
                    )
                }
            },
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                TabBar(s.onAir, s, nav, status = s.clock)
                TabScroll {
                    Spacer(Modifier.height(8.dp))
                    LibrarySearch(s, searching, query, { query = it }) {
                        searching = it
                        if (!it) query = ""
                    }
                    Spacer(Modifier.height(16.dp))
                    // B-283: the filter is one piece: its chips stand near enough to have grown together.
                    MutantMorphGroup {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(s.all, s.recordings, s.noise, s.favourites).forEachIndexed { i, label ->
                                MutantChip(label, chosen == i, { chosen = i }, key = "chipA$i")
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    // B-180: what a chip files tunes in as the chip starts to pour; what it filed leaves first.
                    MutantScreen(chosen) {
                        // B-179: what takes the other's place tunes in; the one it replaces goes in one frame.
                        if (shown.isEmpty()) {
                            MutantAppear {
                                MutantEmptyState(
                                    MutantIllustrationKind.Cassette,
                                    s.emptyTitle,
                                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    text = s.emptyText,
                                    cassetteLabel = s.cassetteLabel,
                                )
                            }
                        } else {
                            MutantAppear {
                                Column(verticalArrangement = Arrangement.spacedBy(30.dp)) {
                                    for ((i, t) in shown.take(2)) TapeCard(t, "cardA$i") { nav.open = i }
                                    // The third tape is still being copied: its card has not hatched yet.
                                    MutantCocoon(Modifier.fillMaxWidth().height(80.dp), key = "0")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    MutantButton(s.playAllWide, {
                        shown.firstOrNull()?.let { nav.open = it.index }
                    }, Modifier.fillMaxWidth(), key = "button")
                    Spacer(Modifier.height(32.dp))
                    Osd(s.recentlyOnAir, MutantTheme.colors.textSecondary, size = 18)
                    Spacer(Modifier.height(12.dp))
                    val recent = listOf(6, 3, 2)
                    MutantCarousel(
                        recent.map { MutantCarouselItem(tapes[it].title, tapes[it].side, tapes[it].channel) },
                        Modifier.fillMaxWidth(),
                        onClick = { nav.open = recent[it] },
                        key = "demo-car",
                        indicatorKey = "demo-cd",
                    )
                    MutantScreen(chosen) {
                        if (shown.size > 2) {
                            Column {
                                Spacer(Modifier.height(32.dp))
                                Osd(s.onTheShelf, MutantTheme.colors.textSecondary, size = 18)
                                Spacer(Modifier.height(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(30.dp)) {
                                    for ((i, t) in shown.drop(2)) TapeCard(t, "cardA$i") { nav.open = i }
                                }
                            }
                        }
                    }
                }
            }
        }
        MutantBottomSheet(sheet, { sheet = false }, windowInsets = WindowInsets(0), key = "demo-new") {
            BasicText(s.newRecording, style = MutantTheme.textStyles.display(24.sp))
            Osd(s.speed, size = 18)
            MutantSegmentedButton(listOf("SP · 2 h", "LP · 4 h", "EP · 6 h").localised(s), speed, {
                speed = it
            }, Modifier.fillMaxWidth(), key = "demo-speed")
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                MutantButton(s.record, { sheet = false }, key = "demo-record")
            }
        }
    }
}

/**
 * B-283: the library's search: an icon at the end of the shelf's line that becomes the search bar it opens, and before the bar the
 * arrow that closes it, which buds out of the bar; a cross would stand by the bar's own, which empties it. Escape closes it as well, and the focus goes back to the
 * icon.
 */
@Composable
private fun LibrarySearch(
    s: SampleStrings,
    open: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    val field = remember { FocusRequester() }
    val icon = remember { FocusRequester() }
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (!asked) return@LaunchedEffect
        asked = false
        (if (open) field else icon).requestFocus()
    }
    // It buds from the bar, so it waits until the bar is there to come out of.
    var closes by remember { mutableStateOf(open) }
    LaunchedEffect(open) {
        if (open) delay(BAR_COMES_MS)
        closes = open
    }
    val turn = { to: Boolean ->
        asked = true
        onOpenChange(to)
    }
    MutantMorphGroup(
        Modifier.fillMaxWidth().height(SEARCH_LINE).onPreviewKeyEvent {
            (open && it.type == KeyEventType.KeyDown && it.key == Key.Escape).also { closes -> if (closes) turn(false) }
        },
    ) {
        Box(contentAlignment = Alignment.CenterStart) {
            if (!open) Osd(s.archiveWord, MutantTheme.colors.textSecondary, size = 18)
            MutantMorphKey(SEARCH) {
                if (open) {
                    MutantSearchBar(
                        query,
                        onQueryChange,
                        Modifier.fillMaxWidth().padding(start = CLOSE_ROOM).focusRequester(field),
                        prefix = s.search,
                        placeholder = s.findRecording,
                        clearLabel = s.clear,
                        key = "field",
                    )
                } else {
                    MutantIconButton(
                        MutantIcons.Search,
                        s.findRecording,
                        { turn(true) },
                        Modifier.align(Alignment.CenterEnd).focusRequester(icon),
                        key = "field-icon",
                    )
                }
            }
            // It goes in one frame: the shelf's word stands where it stood.
            if (open) {
                Box(Modifier.align(Alignment.CenterStart).size(CLOSE)) {
                    MutantAppear(closes, from = SEARCH) {
                        MutantIconButton(MutantIcons.Back, s.close, { turn(false) }, key = "field-close")
                    }
                }
            }
        }
    }
}

/** The search's line, as tall as its bar; the button that closes it, and the room it takes from the bar. */
private val SEARCH_LINE = 56.dp
private val CLOSE = 48.dp
private val CLOSE_ROOM = 54.dp

/** The icon and the bar it becomes are one thing. */
private const val SEARCH = "library-search"

/** What a body takes to become another, and a frame or two more. */
private const val BAR_COMES_MS = 370L

/** The speeds' hours, in the language's letter. */
private fun List<String>.localised(s: SampleStrings) =
    if (s.language == SampleLanguage.Russian) map { it.replace(" h", " ч") } else this

@Composable
private fun TapeCard(
    t: Cassette,
    key: String,
    onClick: () -> Unit,
) {
    MutantCard(Modifier.fillMaxWidth(), onClick = onClick, key = key) {
        MutantCardTitle(t.title)
        MutantCardSubtitle(t.side)
    }
}
