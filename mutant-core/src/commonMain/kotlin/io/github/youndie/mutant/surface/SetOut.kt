package io.github.youndie.mutant.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos

/**
 * B-277: a window that comes in from past the screen's edge stands there until its bodies are built, and only then sets out.
 * A sheet's body is the largest the kit draws, and where a first frame waits for its build (B-149) the frame that opened
 * one stood for as long as that took, some 100 ms on an M1. Nothing of the window shows yet, so nothing has to wait: its
 * bodies draw nothing while they are built, and the frame that finds them all there starts the way in.
 *
 * After [MOST_FRAMES] it sets out all the same, and a body still missing is waited for in its frame, as elsewhere.
 */
internal class SetOut(
    waits: Boolean,
) {
    /** Whether the window still stands at the edge. Observable. */
    var waiting: Boolean by mutableStateOf(waits)
        private set

    private val awaited = ArrayList<HeldInstance>()

    /** From a body's draw: whether it is to draw nothing yet, its first build being under way. */
    fun holds(body: HeldInstance): Boolean {
        if (!waiting || !body.starting) return false
        if (awaited.none { it === body }) awaited += body
        return true
    }

    /** Looks once a frame, before anything of it is drawn; [leave] is told of the frame the window sets out in. */
    @Composable
    fun Watch(leave: () -> Unit) {
        val leaves by rememberUpdatedState(leave)
        LaunchedEffect(this) {
            var frames = 0
            while (waiting) {
                withFrameNanos {
                    if (awaited.all { it.firstDone } || ++frames >= MOST_FRAMES) {
                        waiting = false
                        awaited.clear()
                        leaves()
                    }
                }
            }
        }
    }

    private companion object {
        /** A fifth of a second at 60 Hz: twice what a sheet across a desktop's window takes on an M1. */
        const val MOST_FRAMES = 12
    }
}

/** What a body in a window coming in asks before it waits for its first build; null elsewhere. */
internal val LocalMutantSetOut = staticCompositionLocalOf<SetOut?> { null }

/**
 * A [SetOut] for a window composed now: one that waits only where a frame would have waited, on a clock that runs. Not under
 * [LocalMutantTickWaits], whose tests count their frames.
 */
@Composable
internal fun rememberSetOut(moves: Boolean): SetOut {
    val waits =
        moves && (LocalMutantFirstFrameWaits.current ?: firstFrameWaits) && LocalMutantBuildOffFrame.current &&
            !LocalMutantTickWaits.current
    return remember { SetOut(waits) }
}
