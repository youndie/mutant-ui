package io.github.youndie.mutant.sample

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.youndie.mutant.sample.morph.MorphScene

/** `./gradlew :sample:run`: the kit in one window; with `--args=Morph` the morph's stage alone (B-239). */
fun main(args: Array<String>) =
    application {
        Window(
            ::exitApplication,
            rememberWindowState(size = DpSize(1280.dp, 900.dp)),
            title = "mutant-ui",
        ) { if ("Morph" in args) MorphScene() else MutantUiSample() }
    }
