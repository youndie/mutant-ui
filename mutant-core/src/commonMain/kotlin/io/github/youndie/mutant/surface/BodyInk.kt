package io.github.youndie.mutant.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.youndie.mutant.theme.MutantTheme

/**
 * The fill under the nearest body's middle while it boils or a new fill pours over it, or null at rest (B-91, B-94).
 * [MutantSurface] provides it to its content.
 */
internal val LocalMutantBodyGround = staticCompositionLocalOf<State<Color?>?> { null }

/**
 * The colour for words or an icon on the nearest body: [preferred] at rest, and while the body boils towards amber or a
 * new fill pours over it, whichever of [preferred] and [other] (the theme's `onPrimary`) reads better against the fill
 * under its middle on that frame (B-91, B-94). The
 * design pairs `onPrimary` with amber; a light label stood on it at 1.4:1. The pick follows the fill, not the press, so
 * the release keeps the dark word until the fill has cooled past the point where the light one reads better.
 */
@Composable
internal fun inkOnBody(
    preferred: Color,
    other: Color = MutantTheme.colors.onPrimary,
): Color = rememberInkOnBody(preferred, other).value

/** [inkOnBody] to be read in a draw: a pick that turns while the body heats then composes nothing (B-222, B-241). */
@Composable
internal fun rememberInkOnBody(
    preferred: Color,
    other: Color = MutantTheme.colors.onPrimary,
): State<Color> {
    val ground = LocalMutantBodyGround.current
    return remember(ground, preferred, other) {
        derivedStateOf {
            val g = ground?.value
            if (g != null && contrast(other, g) > contrast(preferred, g)) other else preferred
        }
    }
}

/** WCAG's contrast ratio of two opaque colours. */
internal fun contrast(
    a: Color,
    b: Color,
): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + .05f) / (minOf(la, lb) + .05f)
}
