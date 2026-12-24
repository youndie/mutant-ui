package io.github.youndie.mutant.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantBadge
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.components.MutantCard
import io.github.youndie.mutant.components.MutantCardSubtitle
import io.github.youndie.mutant.components.MutantCardTitle
import io.github.youndie.mutant.components.MutantCarousel
import io.github.youndie.mutant.components.MutantCarouselItem
import io.github.youndie.mutant.components.MutantDataTable
import io.github.youndie.mutant.components.MutantDivider
import io.github.youndie.mutant.components.MutantFab
import io.github.youndie.mutant.components.MutantIconButton
import io.github.youndie.mutant.components.MutantListItem
import io.github.youndie.mutant.components.MutantTableCellStyle
import io.github.youndie.mutant.components.MutantTableColumn
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.MutantAppear
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantMorphKey

// The sections of Containment, in the catalogue's order (`SpecCatalogue.kt`); `ComponentsPage` lays them out.

@Composable
internal fun Cards(s: SampleStrings) {
    States(s) {
        Cell(s.stRest, CARD) {
            MutantCard(Modifier.fillMaxWidth(), onClick = {}, key = "card-rest") {
                MutantCardTitle(s.untitled)
                MutantCardSubtitle(s.sideA)
            }
        }
        Cell(s.stDisabled, CARD) {
            MutantCard(Modifier.fillMaxWidth(), enabled = false, key = "card-off") {
                MutantCardTitle(s.nightTuesday)
                MutantCardSubtitle(s.recordedOver)
            }
        }
    }
}

@Composable
internal fun ListItems(s: SampleStrings) {
    Variants(s) {
        Cell(s.vTrailingText, BAR) {
            MutantListItem(
                s.testCard,
                supporting = s.fourthGeneration,
                leadingIcon = MutantIcons.Play,
                trailingText = "12:04",
                onClick = {},
                key = "tile1",
            )
        }
        Cell(s.vTrailingBadge, BAR) {
            MutantListItem(
                s.nightTuesday,
                supporting = s.recordedOver,
                leadingIcon = MutantIcons.Play,
                trailing = { MutantBadge(s.brandNew) },
                onClick = {},
                key = "tile2",
            )
        }
    }
    States(s) {
        Cell(s.stRest, BAR) { MutantListItem(s.untitled, supporting = s.sideA, onClick = {}, key = "tile3") }
    }
}

@Composable
internal fun Dividers(s: SampleStrings) {
    States(s) { Cell(s.stRest, BAR) { MutantDivider(key = "d0") } }
}

@Composable
internal fun Carousels(s: SampleStrings) {
    States(s) {
        Cell(s.stRest, TABLE) {
            MutantCarousel(
                listOf(
                    MutantCarouselItem(s.untitled, s.sideA),
                    MutantCarouselItem(s.nightTuesday, s.recordedOver, s.status),
                    MutantCarouselItem(s.testCard, s.fourthGeneration),
                ),
                Modifier.fillMaxWidth(),
                rememberPagerState(initialPage = 1) { 3 },
            )
        }
    }
}

@Composable
internal fun Tables(s: SampleStrings) {
    var selected by remember { mutableStateOf(setOf(1)) }
    val rows =
        listOf(
            Triple(s.untitled, "46:00", "CH 03"),
            Triple(s.nightTuesday, "12:04", "CH 03"),
            Triple(s.testCard, "02:10", "CH 01"),
            Triple(s.noSignal, "00:42", "CH 99"),
        )
    States(s) {
        Cell("${s.stRest} · ${s.stRowSelected}", TABLE) {
            MutantDataTable(
                rows,
                listOf(
                    MutantTableColumn(s.columnRecord) { it.first },
                    MutantTableColumn(s.columnLength, 90.dp, MutantTableCellStyle.Osd) { it.second },
                    MutantTableColumn(s.columnChannel, 80.dp, MutantTableCellStyle.OsdSecondary) { it.third },
                ),
                Modifier.fillMaxWidth(),
                selected,
                { i, on -> selected = if (on) selected + i else selected - i },
            )
        }
    }
}

/** B-233: one row at two gaps, joined and apart; B-236: a button that becomes a card; B-237: one that splits into four. Dragging bodies together is B-239's. */
@Composable
internal fun Morphs(s: SampleStrings) {
    Variants(s) {
        for (gap in listOf(4, 16)) {
            Cell("$gap dp", BAR) {
                MutantMorphGroup {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                        MutantIconButton(MutantIcons.Play, s.play, {}, key = "morph/$gap/play")
                        MutantButton(s.record, {}, key = "morph/$gap/record")
                        MutantButton(s.reset, {}, key = "morph/$gap/reset")
                    }
                }
            }
        }
        Cell("${s.record} → ${s.untitled}", BAR) {
            var open by remember { mutableStateOf(false) }
            // The card's room is there from the start, so nothing below it moves.
            MutantMorphGroup(Modifier.fillMaxWidth().height(MORPH_ROOM)) {
                Box {
                    MutantMorphKey("record") {
                        if (open) {
                            MutantCard(Modifier.fillMaxWidth(), onClick = { open = false }, key = "morph/card") {
                                MutantCardTitle(s.untitled)
                                MutantCardSubtitle(s.sideA)
                            }
                        } else {
                            MutantButton(s.record, { open = true }, key = "morph/button")
                        }
                    }
                }
            }
        }
        Cell("1 → 4", BAR) {
            var split by remember { mutableStateOf(false) }
            val four =
                listOf(
                    MutantIcons.Play to s.play,
                    MutantIcons.Edit to s.rename,
                    MutantIcons.Share to s.shareWord,
                    MutantIcons.Delete to s.erase,
                )
            MutantMorphGroup(Modifier.fillMaxWidth().height(SPLIT_ROOM)) {
                Box {
                    MutantMorphKey("split") {
                        MutantFab(
                            MutantIcons.Add,
                            s.newRecording,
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
    }
}

private val MORPH_ROOM = 120.dp
private val SPLIT_ROOM = 80.dp

/** Where the first of the four stands, past the button's 56 dp, and how far the next is: the first stays joined to it. */
private val SPLIT_FIRST = 64.dp
private val SPLIT_STEP = 72.dp
