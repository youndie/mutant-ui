package io.github.youndie.mutant.sample.morph

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.components.MutantButtonState
import io.github.youndie.mutant.components.MutantCard
import io.github.youndie.mutant.components.MutantCardSubtitle
import io.github.youndie.mutant.components.MutantCardTitle
import io.github.youndie.mutant.components.MutantChip
import io.github.youndie.mutant.components.MutantFab
import io.github.youndie.mutant.components.MutantIconButton
import io.github.youndie.mutant.components.MutantOutlinedButton
import io.github.youndie.mutant.components.MutantSearchBar
import io.github.youndie.mutant.components.MutantSlider
import io.github.youndie.mutant.components.MutantTextField
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.MutantAppear
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantMorphKey
import io.github.youndie.mutant.theme.MutantTheme

/** What stands beside the first button on the stage: another fill, or another state. */
enum class MorphPair { Same, Card, Outlined, Fab, Loading, Error, Disabled }

private fun MorphPair.title(words: MorphWords) =
    when (this) {
        MorphPair.Same -> words.same
        MorphPair.Card -> words.card
        MorphPair.Outlined -> words.outlined
        MorphPair.Fab -> words.fab
        MorphPair.Loading -> words.loading
        MorphPair.Error -> words.error
        MorphPair.Disabled -> words.disabled
    }

/**
 * B-239: the morph under a finger. Two bodies to drag into each other, of the pair the chips
 * choose; the spacing of every group here, by a slider; a row whose gap is one more; a button that
 * becomes a card; and one that splits into four.
 */
@Composable
fun MorphStage(
    words: MorphWords,
    modifier: Modifier = Modifier,
) {
    var pair by remember { mutableStateOf(MorphPair.Same) }
    var spacing by remember { mutableIntStateOf(SPACING) }
    var gap by remember { mutableIntStateOf(ROW_GAP) }
    Column(modifier.testTag("morph-stage"), verticalArrangement = Arrangement.spacedBy(PART_GAP)) {
        BasicText(
            words.drag,
            style = MutantTheme.textStyles.text(12.sp).copy(color = MutantTheme.colors.textSecondary),
        )
        MutantMorphGroup(Modifier.fillMaxWidth(), spacing.dp) { key(pair) { TwoBodies(pair, words) } }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (each in MorphPair.entries) {
                MutantChip(each.title(words), each == pair, { pair = each }, key = "morph/pair/${each.name}")
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PART_GAP),
            verticalArrangement = Arrangement.spacedBy(PART_GAP),
        ) {
            val wide = Modifier.widthIn(max = SLIDER).fillMaxWidth()
            MutantSlider(
                spacing,
                { spacing = it },
                wide.testTag("morph-spacing"),
                words.spacing,
                SPACINGS,
                key = "morph/k",
            )
            MutantSlider(gap, { gap = it }, wide.testTag("morph-gap"), words.rowGap, ROW_GAPS, key = "morph/gap")
        }
        MutantMorphGroup(spacing = spacing.dp) {
            Row(Modifier.testTag("morph-row"), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                MutantIconButton(MutantIcons.Play, words.play, {}, key = "morph/row/play")
                MutantButton(words.record, {}, key = "morph/row/record")
                MutantFab(MutantIcons.Add, words.newRecording, {}, key = "morph/row/add")
            }
        }
        BecomesACard(words, spacing)
        BecomesASearch(words, spacing)
        SplitsIntoFour(words, spacing)
    }
}

/** A button and the card it becomes (B-236); the card's room is there from the start, so nothing below it moves. */
@Composable
private fun BecomesACard(
    words: MorphWords,
    spacing: Int,
) {
    var open by remember { mutableStateOf(false) }
    MutantMorphGroup(Modifier.fillMaxWidth().height(CARD_ROOM), spacing.dp) {
        Box {
            MutantMorphKey("record") {
                if (open) {
                    MutantCard(Modifier.fillMaxWidth(), onClick = { open = false }, key = "morph/card") {
                        MutantCardTitle(words.untitled)
                        MutantCardSubtitle(words.sideA)
                    }
                } else {
                    MutantButton(words.record, { open = true }, key = "morph/button")
                }
            }
        }
    }
}

/**
 * An icon button and the search bar it opens (B-273). The bar takes the focus as it opens and hands it back as Escape or the
 * keyboard's search closes it; the chip under them opens and closes it too, for a finger.
 */
@Composable
private fun BecomesASearch(
    words: MorphWords,
    spacing: Int,
) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val field = remember { FocusRequester() }
    val opener = remember { FocusRequester() }
    var back by remember { mutableStateOf(false) }

    fun close() {
        back = true
        open = false
    }
    LaunchedEffect(open) {
        if (open) {
            field.requestFocus()
        } else if (back) {
            opener.requestFocus()
        }
        back = false
    }
    Column(verticalArrangement = Arrangement.spacedBy(PART_GAP)) {
        MutantMorphGroup(Modifier.fillMaxWidth().height(SEARCH_ROOM), spacing.dp) {
            Box {
                MutantMorphKey("search") {
                    if (open) {
                        MutantSearchBar(
                            query,
                            { query = it },
                            Modifier
                                .widthIn(max = SEARCH)
                                .fillMaxWidth()
                                .align(Alignment.CenterStart)
                                .testTag("morph-search")
                                .focusRequester(field)
                                .onPreviewKeyEvent {
                                    val escape = it.key == Key.Escape && it.type == KeyEventType.KeyDown
                                    if (escape) close()
                                    escape
                                },
                            prefix = words.search,
                            placeholder = words.findRecording,
                            onSearch = { close() },
                            clearLabel = words.clear,
                            key = "morph/search",
                        )
                    } else {
                        MutantIconButton(
                            MutantIcons.Search,
                            words.findRecording,
                            { open = true },
                            Modifier.align(Alignment.CenterStart).focusRequester(opener),
                            key = "morph/find",
                        )
                    }
                }
            }
        }
        MutantChip(words.findRecording, open, { open = !open }, key = "morph/search/chip")
    }
}

/** A button that four bud out of, and go back into (B-237). */
@Composable
private fun SplitsIntoFour(
    words: MorphWords,
    spacing: Int,
) {
    var split by remember { mutableStateOf(false) }
    val four =
        listOf(
            MutantIcons.Play to words.play,
            MutantIcons.Edit to words.rename,
            MutantIcons.Share to words.share,
            MutantIcons.Delete to words.erase,
        )
    MutantMorphGroup(Modifier.fillMaxWidth().height(SPLIT_ROOM), spacing.dp) {
        Box {
            MutantMorphKey("split") {
                MutantFab(
                    MutantIcons.Add,
                    words.newRecording,
                    { split = !split },
                    Modifier.align(Alignment.CenterStart),
                    key = "morph/fab",
                )
            }
            for ((i, of) in four.withIndex()) {
                MutantAppear(
                    split,
                    Modifier.align(Alignment.CenterStart).offset(x = SPLIT_FIRST + SPLIT_STEP * i),
                    from = "split",
                ) {
                    MutantIconButton(of.first, of.second, { split = false }, key = "morph/of$i")
                }
            }
        }
    }
}

/** A dragged body: where the hand has it, px from the stage's left top; null: at home. */
private class Dragged {
    var at by mutableStateOf<Offset?>(null)

    /** Where it was last placed, and how far it may go. */
    var placed = IntOffset.Zero
    var free = IntSize.Zero

    fun place(home: IntOffset): IntOffset {
        val p = at?.round() ?: home
        placed = IntOffset(p.x.coerceIn(0, free.width), p.y.coerceIn(0, free.height))
        return placed
    }
}

/**
 * Two bodies, each where the hand has put it, never out of the stage. A move is the stage's placement alone: nothing is
 * composed or measured for it.
 */
@Composable
private fun TwoBodies(
    pair: MorphPair,
    words: MorphWords,
) {
    val hands = remember { listOf(Dragged(), Dragged()) }
    Layout(
        {
            Box(Modifier.testTag("morph-first").dragged(hands[0])) {
                MutantButton(words.record, {}, key = "morph/first")
            }
            Box(Modifier.testTag("morph-second").dragged(hands[1])) { Second(pair, words) }
        },
        Modifier
            .fillMaxWidth()
            .height(STAGE)
            .background(MutantTheme.colors.page)
            .testTag("morph-ground"),
    ) { measurables, c ->
        val bodies = measurables.map { it.measure(c.copy(minWidth = 0, minHeight = 0)) }
        val edge = EDGE.roundToPx()
        layout(c.maxWidth, c.maxHeight) {
            for ((i, p) in bodies.withIndex()) {
                val hand = hands[i]
                hand.free = IntSize((c.maxWidth - p.width).coerceAtLeast(0), (c.maxHeight - p.height).coerceAtLeast(0))
                val left = (i == 0) == (layoutDirection == LayoutDirection.Ltr)
                // One under the other's line, so they are apart at home on a phone too.
                val home =
                    IntOffset(if (left) edge else hand.free.width - edge, if (i == 0) edge else hand.free.height - edge)
                p.place(hand.place(home))
            }
        }
    }
}

@Composable
private fun Second(
    pair: MorphPair,
    words: MorphWords,
) {
    val key = "morph/second/${pair.name}"
    when (pair) {
        MorphPair.Same -> {
            MutantButton(words.reset, {}, key = key)
        }

        MorphPair.Card -> {
            MutantCard(Modifier.width(SECOND), key = key) {
                MutantCardTitle(words.untitled)
                MutantCardSubtitle(words.sideA)
            }
        }

        MorphPair.Outlined -> {
            MutantOutlinedButton(words.reset, {}, key = key)
        }

        MorphPair.Fab -> {
            MutantFab(MutantIcons.Add, words.newRecording, {}, key = key)
        }

        MorphPair.Loading -> {
            MutantButton(words.reset, {}, state = MutantButtonState.Loading, key = key)
        }

        MorphPair.Error -> {
            var name by remember { mutableStateOf("") }
            MutantTextField(name, { name = it }, Modifier.width(SECOND), prefix = words.name, isError = true, key = key)
        }

        MorphPair.Disabled -> {
            MutantButton(words.reset, {}, enabled = false, key = key)
        }
    }
}

/**
 * A finger or a mouse moves the body with it from its first move on; past the slop the drag is this body's alone, so neither
 * the page scrolls nor the body's own press goes through.
 */
private fun Modifier.dragged(hand: Dragged) =
    pointerInput(hand) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var to = Offset(hand.placed.x.toFloat(), hand.placed.y.toFloat())
            var gone = Offset.Zero
            var taken = false
            while (true) {
                val change =
                    awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                val by = change.positionChange()
                to += by
                gone += by
                if (by != Offset.Zero) hand.at = to
                taken = taken || gone.getDistance() > viewConfiguration.touchSlop
                if (taken) change.consume()
                if (!change.pressed) break
            }
        }
    }

/** What a group has by default, and the tear at 1.6 of it (B-232). */
private const val SPACING = 16
private const val ROW_GAP = 4
private val SPACINGS = 4..32
private val ROW_GAPS = 0..40

/** Clear of the drips a body hangs under itself, 24 dp at most. */
private val PART_GAP = 32.dp
private val SLIDER = 300.dp

/** The stage's height, and how far from its edges the two stand at first. */
private val STAGE = 240.dp
private val EDGE = 24.dp

/** The width of a second body that has none of its own. */
private val SECOND = 180.dp

private val CARD_ROOM = 120.dp
private val SPLIT_ROOM = 80.dp

/** The search bar's height, and the page's own width of it. */
private val SEARCH_ROOM = 56.dp
private val SEARCH = 328.dp

/** Where the first of the four stands, past the button's 56 dp, and how far the next is: the first stays joined to it. */
private val SPLIT_FIRST = 64.dp
private val SPLIT_STEP = 72.dp
