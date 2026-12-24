package io.github.youndie.mutant.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Makes the slime body in [content] the same thing as the body that had this [key] before it (B-236): inside a
 * [MutantMorphGroup], when a body with a key leaves the composition and another with the same key comes in its place, in one
 * change of state, the shape of the first runs into the second's over 330 ms. So does a body whose own size changes.
 *
 * ```
 * MutantMorphGroup {
 *     if (open) {
 *         MutantMorphKey("note") { MutantCard(Modifier.align(Alignment.Center)) { … } }
 *     } else {
 *         MutantMorphKey("note") { MutantFab(MutantIcons.Edit, "Note", onClick = { open = true }) }
 *     }
 * }
 * ```
 *
 * Only the picture runs. The new body is laid out in its place at once, with its touch targets and what a reader hears.
 * Words and icons are never stretched: the old ones leave at once and the new ones come with the body whole. A fill that
 * differs pours down. Turned back half-way, the shape goes back from where it stands. Under reduce motion the new body stands
 * at once, and so it does if either is disabled, a clean frame of success, or tuning in.
 *
 * The key is that of the first body in [content], not of those inside it. Two bodies with one key at once are each by
 * themselves. While it runs the body joins none of its neighbours. A size that changes on every frame starts the run anew on
 * every frame, and the body comes after it: give it in one step.
 */
@Composable
public fun MutantMorphKey(
    key: Any,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMutantMorphKey provides key) { content() }
}

/** The key of the next body down the composition; a body gives none on to its content. */
internal val LocalMutantMorphKey = staticCompositionLocalOf<Any?> { null }
