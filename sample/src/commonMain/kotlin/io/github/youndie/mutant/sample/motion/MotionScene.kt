package io.github.youndie.mutant.sample.motion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The gestures motion is held on: the continuity gate's `Gesture`, name for name (B-245), and the bench's two controls. */
internal enum class MotionKind {
    PressAndRelease,
    Pour,
    Melt,
    Slide,
    Venom,
    Tabs,
    ScreenChange,
    ScrollAndFling,
    Sheet,
    Drawer,
    Dialog,
    Menu,
    Tooltip,
    Snackbar,
    SheetDragged,
    DrawerDragged,
    PullToRefresh,
    Carousel,
    CardTunesInAndOut,
    KeyframeLossUnderAScroll,

    /** The blank page under the same touches: T, and the floor. */
    Blank,

    /** The blank page with 1.5 T of busy-waiting in one frame: the reader must call it missed. */
    Late,
}

/** One gesture of a page's script; [reads] is what it is to change, null where nothing outside the kit tells. */
internal class MotionPart(
    val kind: MotionKind,
    val name: String,
    val reads: (() -> Any?)? = null,
    val play: suspend Hand.() -> Unit,
)

internal class MotionPage(
    val script: List<MotionPart>,
    val content: @Composable () -> Unit,
)

/**
 * B-216: plays research D27's gestures by touches put into its own root and records every frame of the run. A visit opens
 * each page of [motionPages] once and plays its script. The recorder asks for every frame, so a page at rest is not read
 * as a missed one. What it does not see is the system's own delivery of a touch, and a frame handed over in time that the
 * GPU or the compositor shows late.
 *
 * The windows alone take 1 s a gesture, so 60 counted ones of twenty kinds are 20 minutes before a finger moves:
 * [visits] at 11 give 20 or more a kind in one process, and research D27 wants three processes.
 */
@Composable
internal fun MotionScene(
    host: MotionHost,
    visits: Int = VISITS,
) {
    var page by remember { mutableStateOf<MotionPage?>(null) }
    val drawn = remember { mutableLongStateOf(0L) }
    val density by rememberUpdatedState(LocalDensity.current.density)
    val run = remember { MotionRun(host, visits, { density }) { page = it } }
    LaunchedEffect(run) {
        while (true) {
            withFrameNanos { vsync ->
                run.frame(vsync)
                drawn.longValue = vsync
            }
        }
    }
    // Unconfined: a step goes on inside the callback that follows a frame, not whenever a dispatcher gets to it.
    LaunchedEffect(run) { withContext(Dispatchers.Unconfined) { run.play() } }
    Box(Modifier.fillMaxSize()) {
        page?.let { key(it) { it.content() } }
        // One dot drawn anew each frame, in a layer of its own, so that a frame asked for is a frame drawn.
        Box(
            Modifier.size(1.dp).graphicsLayer { }.drawBehind {
                drawRect(if (drawn.longValue % 2 == 0L) Color.Black else Color.DarkGray)
            },
        )
    }
}

private class MotionRun(
    private val host: MotionHost,
    private val visits: Int,
    density: () -> Float,
    private val show: (MotionPage?) -> Unit,
) {
    private val log = MotionLog()
    private val frames = AfterFrames()
    private val hand = Hand(host, frames, density)
    private var recording = true
    private var burnNs = 0L

    /** The open page's first frame. */
    private var pageFrom = 0

    fun frame(vsyncNs: Long) {
        if (!recording) return
        val at = log.began(host.nowNs(), vsyncNs)
        if (burnNs > 0) {
            val until = host.nowNs() + burnNs
            burnNs = 0
            @Suppress("ControlFlowWithEmptyBody")
            while (host.nowNs() < until) {
            }
        }
        host.afterFrame {
            log.ended(at, host.nowNs(), host.collectorNs())
            frames.step()
        }
    }

    suspend fun play() {
        frames.next()
        val started = host.nowNs()
        for (visit in 1..visits) {
            for (make in motionPages(host) { burnNs = log.medianIntervalNs(pageFrom) * 3 / 2 }) {
                val page = make()
                show(page)
                // Its first frames compose and build it, and may take seconds: the settling is counted from their end.
                repeat(FIRST_FRAMES) { frames.next() }
                hand.wait(SETTLE_MS)
                pageFrom = log.count
                for (part in page.script) play(part)
            }
            host
                .say(
                    "visit $visit of $visits, ${(host.nowNs() - started) / 1_000_000_000} s, ${log.played.size} gestures",
                )
        }
        show(null)
        recording = false
        host.finished(log.csv(host.about + "visits $visits, ${(host.nowNs() - started) / 1_000_000_000} s"))
    }

    private suspend fun play(part: MotionPart) {
        val before = part.reads?.invoke()
        hand.begin()
        part.play(hand)
        hand.wait((MotionLog.WINDOW_NS / 1_000_000).toInt())
        log.played += Played(part.kind, part.name, hand.firstNs, hand.lastNs, part.reads?.let { it() != before })
    }

    private companion object {
        /** From a page's first frames to the first touch: its first builds are not the gesture's. */
        const val SETTLE_MS = 1_000
        const val FIRST_FRAMES = 3
    }
}

internal const val VISITS = 11
