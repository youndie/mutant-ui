package io.github.youndie.mutant.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.components.MutantBottomSheet
import io.github.youndie.mutant.components.MutantButton
import io.github.youndie.mutant.components.MutantCardTitle
import io.github.youndie.mutant.components.MutantDrawerItem
import io.github.youndie.mutant.components.MutantNavigationDrawer
import io.github.youndie.mutant.surface.LocalMutantFirstFrameWaits
import io.github.youndie.mutant.surface.onUiThread
import io.github.youndie.mutant.theme.MutantTheme

/**
 * B-277: the frames of a sheet and a drawer opening, [OPENINGS] times over in one scene with no window, 60 to the second: the
 * first six frames' whole time on the main thread, and the longest after them. `waits` has the first frame of a body wait for
 * its build, as the JVM and Android have it; `free` does not, as the browser.
 * `./gradlew :mutant-core:panelBench --args="<commit>"`. Not part of `check`.
 */
private const val OPENINGS = 8
private const val FRAME_NS = 16_666_667L

private enum class Panel { Sheet, Drawer }

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun play(
    panel: Panel,
    waits: Boolean?,
    width: Int,
) = onUiThread {
    var open by mutableStateOf(false)
    val scene =
        ImageComposeScene(width * 2, 814 * 2, Density(2f)) {
            CompositionLocalProvider(LocalMutantFirstFrameWaits provides waits) {
                MutantTheme(reduceMotion = false) {
                    Box(Modifier.fillMaxSize()) {
                        when (panel) {
                            Panel.Sheet -> {
                                MutantBottomSheet(open, { }, windowInsets = WindowInsets(0), key = "motion-sheet") {
                                    Box(Modifier.fillMaxWidth().height(120.dp)) { MutantCardTitle("Скорость") }
                                    MutantButton("Готово", { }, key = "motion-sheet-ok")
                                }
                            }

                            Panel.Drawer -> {
                                MutantNavigationDrawer(
                                    open,
                                    { },
                                    listOf(
                                        MutantDrawerItem("CH 01", "Эфир"),
                                        MutantDrawerItem("CH 02", "Шум"),
                                        MutantDrawerItem("CH 03", "Снег"),
                                    ),
                                    0,
                                    { },
                                    key = "motion-drawer",
                                )
                            }
                        }
                    }
                }
            }
        }
    var frame = 0L

    fun next(): Long {
        val began = System.nanoTime()
        scene.render(frame++ * FRAME_NS)
        val took = System.nanoTime() - began
        Thread.sleep(((FRAME_NS - took) / 1_000_000).coerceAtLeast(1))
        return took / 1000
    }
    repeat(20) { next() }
    repeat(OPENINGS) { n ->
        open = true
        val took = List(40) { next() }
        open = false
        repeat(30) { next() }
        println(
            "$panel $width dp ${if (waits == false) "free " else "waits"} opening ${n + 1}: " +
                took.take(6).joinToString(" ") { "%6.1f".format(it / 1000.0) } +
                "   later %.1f ms".format(took.drop(6).max() / 1000.0),
        )
    }
    scene.close()
}

fun main(args: Array<String>) {
    println("# B-277 panel bench, commit ${args.firstOrNull() ?: "unknown"}, ${System.getProperty("java.version")}")
    for (panel in Panel.entries) {
        for (width in listOf(390, 1280)) {
            for (waits in listOf(null, false)) {
                play(
                    panel,
                    waits,
                    width,
                )
            }
        }
    }
    kotlin.system.exitProcess(0)
}
