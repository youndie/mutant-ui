package io.github.youndie.mutant.continuity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.ProvideMutantClock
import io.github.youndie.mutant.surface.BodyPool
import io.github.youndie.mutant.surface.LocalMutantAheadOn
import io.github.youndie.mutant.surface.LocalMutantBodyAsImage
import io.github.youndie.mutant.surface.LocalMutantBodyOnGpu
import io.github.youndie.mutant.surface.LocalMutantDrawnTimeProbe
import io.github.youndie.mutant.surface.LocalMutantFirstFrameWaits
import io.github.youndie.mutant.surface.LocalMutantPoolBodies
import io.github.youndie.mutant.surface.LocalMutantTickWaits
import io.github.youndie.mutant.surface.SceneFaults
import io.github.youndie.mutant.surface.aheadDispatcher
import io.github.youndie.mutant.surface.onUiThread
import io.github.youndie.mutant.theme.DEFAULT_CASSETTE
import io.github.youndie.mutant.theme.MutantTheme
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.job
import org.jetbrains.skia.Bitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/** How a movement is filmed: the display's rate, the way bodies are drawn, and what befalls it. */
internal data class Take(
    val hz: Int,
    /** The browser's way of drawing (a shader, ticks built late, a pool), or the desktop's paths. */
    val browser: Boolean,
    /** The frame at which its state goes back; −1 for none. */
    val turnAt: Int = -1,
    /** The one frame that takes 300 ms; −1 for none. */
    val longAt: Int = -1,
    /** How many frames late a build done between frames is there, in the browser's way. */
    val late: Int = 0,
    /** How many frames late the first build asked for after a change is there, the new body's own, the others on time (B-251). */
    val slow: Int = 0,
    /** How many frames after the change that build is asked for at the soonest: a size builds its body once it has stood. */
    val slowAfter: Int = 0,
    /** What every body's shape is seeded by, with its key: another one gives every body another shape (B-253). */
    val cassette: String = DEFAULT_CASSETTE,
) {
    override fun toString() =
        "$hz Hz, ${if (browser) "the browser's way" else "paths"}" +
            (if (turnAt >= 0) ", turned at frame $turnAt" else "") +
            (if (longAt >= 0) ", frame $longAt long" else "") +
            (if (late > 0) ", builds $late frames late" else "") +
            (if (slow > 0) ", the new body $slow frames late" else "") +
            if (cassette != DEFAULT_CASSETTE) ", cassette $cassette" else ""
}

/** One frame: its pixels and the kit's ms since the movement started. */
internal class Shot(
    val px: IntArray,
    val ms: Double,
    /** The kit's time it moved by, at most [MOST_MS]; [ms] is the sum of them. */
    val moved: Double,
    /** The bodies that drew a frame of an earlier time than their last in it. */
    val back: List<String>,
    /** The bodies drawn from a frame that was built in this one. */
    val built: List<String> = emptyList(),
    /** How far behind the clock the frame of the body furthest behind is, ms. */
    val behind: Double = 0.0,
    /** The boil went on in it: a tick of a resting body or of a hot one came. */
    val ticked: Boolean = false,
)

/**
 * Films [m] on the UI's thread and hands each frame to [see], the one before the movement starts first. Whatever it throws, it says
 * what was filmed (B-264).
 */
internal fun film(
    m: Movement,
    take: Take,
    see: (Shot) -> Unit,
) = try {
    onUiThread { filmed(m, take, see) }
} catch (e: Throwable) {
    throw AssertionError("${m.name}, $take: $e", e)
}

private fun filmed(
    m: Movement,
    take: Take,
    see: (Shot) -> Unit,
) {
    var on by mutableStateOf(false)
    BodyPool.clear()
    val clock = MutantClock(startMs = m.clockAt)
    val drawnAt = HashMap<String, Double>()
    val back = ArrayList<String>()
    val built = ArrayList<String>()
    var root: Job? = null
    val held = if (take.late > 0 || take.slow > 0) LateBuilds(take.late) else null
    val whole = WholeBuilds()
    val between = BetweenFrames()
    val faults = SceneFaults()
    val scene =
        ImageComposeScene(WIDE, m.tall, Density(1f), coroutineContext = faults.context + between) {
            root = rememberCoroutineScope().coroutineContext.job.top()
            CompositionLocalProvider(
                LocalMutantFirstFrameWaits provides if (take.browser) false else null,
                LocalMutantBodyOnGpu provides take.browser,
                LocalMutantPoolBodies provides take.browser,
                // The picture of a tick must not depend on how fast the thread building it ran.
                LocalMutantTickWaits provides !take.browser,
                LocalMutantAheadOn provides (held ?: whole),
                LocalMutantBodyAsImage provides false,
                LocalMutantDrawnTimeProbe provides { key, t, builtNow ->
                    if (builtNow) built += key
                    val last = drawnAt[key]
                    if (last != null && t < last) back += "$key draws its frame of $t after that of $last"
                    drawnAt[key] = t
                },
            ) {
                MutantTheme(cassette = take.cassette, reduceMotion = false) {
                    ProvideMutantClock(clock) {
                        Box(Modifier.fillMaxSize().background(MutantTheme.colors.background).padding(EDGE.dp)) {
                            m.content(on)
                        }
                    }
                }
            }
        }
    try {
        var now = 0.0

        fun frame(ms: Double) =
            run {
                now += ms
                // What a frame asked for is built by the next, however busy the machine: the same pictures each run.
                if (held != null) {
                    held.frame()
                    between.run()
                } else {
                    // What a build brings may ask for another, for the body boiled past the first (B-251).
                    do if (take.browser) root?.waitForBuilds(whole) while (between.run())
                }
                val bitmap = Bitmap.makeFromImage(scene.render((now * 1e6).toLong()))
                val out = IntArray(WIDE * m.tall)
                ByteBuffer
                    .wrap(checkNotNull(bitmap.readPixels()))
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asIntBuffer()
                    .get(out)
                bitmap.close()
                faults.raise()
                out
            }
        val step = 1000.0 / take.hz
        for (ms in warm) frame(ms)
        back.clear()
        see(Shot(frame(step), 0.0, step, emptyList()))
        val start = now
        var kit = 0.0
        val hand = SceneHand(scene) { now.toLong() }
        on = true
        val ms = if (take.turnAt >= 0) take.turnAt * step + TURN_MS else m.ms.toDouble()
        for (i in 0 until (ms / step).toInt()) {
            if (i == take.turnAt) on = false
            if (i == take.slowAfter || i - take.turnAt == take.slowAfter) held?.slow = take.slow
            m.hand?.invoke(hand, (now - start).toInt(), i)
            val dt = if (i == take.longAt) LONG_MS else step
            back.clear()
            built.clear()
            val rest = clock.restTimeMs()
            val hot = clock.hotTimeMs()
            val px = frame(dt)
            val ticked = clock.restTimeMs() != rest || clock.hotTimeMs() != hot
            val moved = minOf(dt, MOST_MS)
            kit += moved
            val behind = clock.nowMs - (drawnAt.values.minOrNull() ?: 0.0)
            see(Shot(px, kit, moved, back.toList(), built.toList(), behind, ticked))
        }
        check(m.hand == null || hand.used) { "${m.name}: the hand pressed nothing" }
    } finally {
        scene.close()
        // The recomposer's last steps: one that never ends is kept, and its scene with it.
        between.run()
    }
}

/** Runs what is dispatched to it on the frame's thread, [late] frames after the next, as one that other work held up. */
private class LateBuilds(
    private val late: Int,
) : CoroutineDispatcher() {
    private class Due(
        val frame: Int,
        val job: Job?,
        val block: Runnable,
    )

    private val due = ArrayDeque<Due>()
    private var frame = 0
    private var running: Job? = null

    /** What the next build asked for is late by besides, once. */
    var slow = 0

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        val job = context[Job]
        // One under way lets the thread go every few ms: it goes on in the same frame, however fast the machine. Another
        // asked for as it ends is a build of its own (B-251).
        if (job != null && job === running) {
            due.addFirst(Due(frame, job, block))
        } else {
            due.addLast(Due(frame + 1 + late + slow, job, block))
            slow = 0
        }
    }

    /** Before a frame: what is due by it. One held up holds up none asked for after it. */
    fun frame() {
        frame++
        while (true) {
            val next = due.firstOrNull { it.frame <= frame } ?: break
            due.remove(next)
            running = next.job
            next.block.run()
            running = null
        }
    }
}

/** The job every coroutine of a scene runs under. */
@OptIn(ExperimentalCoroutinesApi::class)
internal tailrec fun Job.top(): Job = (parent ?: return this).top()

/**
 * What a scene's coroutines go on with, kept for the frame's own thread and run before its next frame, as an application's are. A
 * scene is given `Dispatchers.Unconfined` by default: a body built on another thread was then put in its place there, while this one
 * drew, a frame sooner or later by how busy the machine was (B-289).
 */
private class BetweenFrames : CoroutineDispatcher() {
    private val due = ConcurrentLinkedQueue<Runnable>()

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        due += block
    }

    /** Whether there was anything to run. */
    fun run(): Boolean {
        var any = false
        while (true) {
            (due.poll() ?: return any).run()
            any = true
        }
    }
}

/**
 * [aheadDispatcher], and whether any of its threads still runs what it was given here. A build is done before it has told whoever
 * waits for it, and a busy machine may stop its thread between the two (B-289).
 */
internal class WholeBuilds : CoroutineDispatcher() {
    private val running = AtomicInteger()
    val any: Boolean get() = running.get() > 0

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        running.incrementAndGet()
        aheadDispatcher.dispatch(context) {
            try {
                block.run()
            } finally {
                running.decrementAndGet()
            }
        }
    }
}

/** Waits for every body being built off the frame under this job: each is an `async` of its surface's scope; and for [whole]'s to tell. */
internal fun Job.waitForBuilds(whole: WholeBuilds? = null) {
    fun Job.building(): Boolean = (this is Deferred<*> && isActive) || children.any { it.building() }
    val until = System.nanoTime() + BUILD_LIMIT_NS
    while ((building() || whole?.any == true) && System.nanoTime() < until) Thread.sleep(1)
}

/** A finger and a keyboard, moved by a [Movement]'s script. */
@OptIn(InternalComposeUiApi::class)
private class SceneHand(
    private val scene: ImageComposeScene,
    private val now: () -> Long,
) : Hand {
    private var place = Offset.Zero
    private var isDown = false
    override val held get() = isDown

    /** It has pressed something: a movement whose hand never does would be a film of nothing (B-248). */
    var used = false
        private set

    private fun send(type: PointerEventType) =
        scene.sendPointerEvent(type, place, timeMillis = now(), type = PointerType.Touch)

    override fun down(at: Offset) {
        place = at
        isDown = true
        used = true
        send(PointerEventType.Press)
    }

    override fun move(to: Offset) {
        place = to
        if (isDown) send(PointerEventType.Move)
    }

    override fun up() {
        if (isDown) send(PointerEventType.Release)
        isDown = false
    }

    override fun key(key: Key) {
        used = true
        scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown))
        scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp))
    }
}

/** The scene's width, and the margin around what is filmed in it. */
internal const val WIDE = 320
internal const val EDGE = 16

/** The frames before it moves, ms: 480 in all, each as long as the kit takes whole, the first a frame of 16. */
private val warm = listOf(16.0) + List(9) { 48.0 } + 32.0

/** The most a frame may move the kit's time by, ms (B-221): said here again, so that the kit's own number is held. */
private const val MOST_MS = 50.0

/** The long frame, ms: a third of a second, as the one that composes a dialog on a phone. */
private const val LONG_MS = 300.0

/** The longest a frame waits for the builds before it, ns. */
private const val BUILD_LIMIT_NS = 5_000_000_000L

/** How long a turned movement is watched past its turn, ms. */
private const val TURN_MS = 250.0
