package io.github.youndie.mutant.sample.morph

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantChip
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantPalettes

/**
 * B-239: the morph's stage alone, for a phone and for a recorder: the browser's `?scene=Morph`, `-page Morph` on iOS,
 * `show Morph` on Android and an argument on the desktop. Over it the switches the sample's header has for the rest.
 */
@Composable
fun MorphScene(words: MorphWords = remember { MorphWords(russian = false) }) {
    var kopiya by remember { mutableStateOf(false) }
    var still by remember { mutableStateOf(false) }
    var rtl by remember { mutableStateOf(false) }
    MutantTheme(colors = if (kopiya) MutantPalettes.Kopiya else MutantPalettes.Efir, reduceMotion = still) {
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MutantTheme.colors.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FlowRow(
                    Modifier.testTag("morph-switches"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MutantChip(words.themeEfir, !kopiya, { kopiya = false }, key = "morph/efir")
                    MutantChip(words.themeKopiya, kopiya, { kopiya = true }, key = "morph/kopiya")
                    MutantChip(words.reduceMotion, still, { still = !still }, key = "morph/still")
                    MutantChip(words.rightToLeft, rtl, { rtl = !rtl }, key = "morph/rtl")
                }
                MorphStage(words, Modifier.fillMaxWidth())
            }
        }
    }
}
