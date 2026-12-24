package io.github.youndie.mutant.sample

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.github.youndie.mutant.sample.morph.MorphScene
import io.github.youndie.mutant.sample.motion.MotionScene
import io.github.youndie.mutant.sample.motion.VISITS
import kotlinx.browser.document
import kotlinx.browser.window

/**
 * The sample in a browser: the same `MutantUiSample` as the desktop window, one of B-73's scenes by `?scene=<name>`
 * ([benchScene]), B-216's motion bench by `?scene=Motion`, the morph's stage by `?scene=Morph` ([MorphScene], B-239), or
 * the Demo's phone alone by `?scene=app` ([DemoAppScene], B-213), which kotlin.website embeds.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val asked =
        window.location.search
            .removePrefix("?")
            .split("&")

    fun parameter(name: String) = asked.firstOrNull { it.startsWith("$name=") }?.removePrefix("$name=")
    val scene = parameter("scene")
    val bench = benchScene(scene)
    ComposeViewport(document.body!!) {
        when {
            scene == "app" -> DemoAppScene()
            scene == "Morph" -> MorphScene()
            scene == "Motion" -> MotionScene(BrowserMotionHost, parameter("visits")?.toIntOrNull() ?: VISITS)
            bench != null -> bench()
            else -> MutantUiSample()
        }
    }
}
