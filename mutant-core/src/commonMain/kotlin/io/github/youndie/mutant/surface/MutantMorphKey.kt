package io.github.youndie.mutant.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Makes the slime body in [content] the same thing as the body that had this [key] before it (B-236): inside a
 * [MutantMorphGroup], when a body with a key leaves the composition and another with the same key comes in its place, in one
 * change of state, the shape of the first runs into the second's over 330 ms. A body whose own size changes needs no key: it
 * goes with its size, and takes its own shape once that rests (B-225).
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
 * themselves. While it runs the body keeps its necks to its neighbours, and tears or catches one where its picture leaves their
 * reach or comes into it (B-256).
 *
 * A dialog is outside of every group. Given the key as its `from`, it comes out of the body with it and goes back into it
 * (B-274).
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
