package io.github.youndie.mutant.surface

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import io.github.youndie.mutant.gen.BodyFrame
import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.Priming
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

private typealias Built =
    Triple<io.github.youndie.mutant.gen.Instance, FieldCache, io.github.youndie.mutant.gen.DeadPixels?>

/**
 * One surface's instance and field cache, kept across ticks and rebuilt only when what shapes the instance
 * changes (cassette, key, size, wear, profile, clean zone): a fresh cache makes a cold frame, ten times a warm
 * one (B-06).
 *
 * The first instance can be built off the frame ([buildOffFrame], B-50): on a background thread from the frame
 * that first knows the slot, and taken in the next frame — finished there, or built then if the thread is late,
 * so the body always draws from that next frame and the same picture either way. Later rebuilds (a new size, a
 * focus's wear) leave the instance held drawn until the new one is there (B-225, B-243), so no body is ever missing.
 */
internal class HeldInstance {
    private var signature: List<Any?>? = null
    private var held: Built? = null
    private var pending: List<Any?>? = null

    /** What takes the build under way. */
    private var building: Job? = null

    /** Bumped when an instance built off the frame is taken; a draw cache reads it to be invalidated. */
    var arrivals: Int by mutableIntStateOf(0)
        private set

    /** No instance held yet: the body has not drawn. */
    val isEmpty: Boolean get() = held == null

    /** What the instance held was built for, null while none is (B-156). */
    val signatureNow: List<Any?>? get() = if (held == null) null else signature

    /** The instance held, null while none is (B-162). */
    val current: Built? get() = held

    /** The instance held is the one wanted: what is still being built for another signature is let go (B-243). */
    fun settle() {
        pending = null
    }

    /** Holds [built], made earlier for [signature] (B-162). */
    fun adopt(
        signature: List<Any?>,
        built: Built,
    ) {
        this.signature = signature
        pending = null
        held = built
    }

    // B-149: the first build started for the frame, and what it was started for. B-284: with the frame it made, if any.
    private var first: SharedBuild<Pair<Built, FirstFrame?>>? = null
    private var firstFor: List<Any?>? = null

    // B-284: the cache being filled for the first build, before it is known where its clean zone is.
    private var primed: SharedFill? = null
    private var primedFor: List<Any?>? = null

    /**
     * Starts [fill] on background threads for a body of [signature], whatever its clean zone: at its first measure, which in a
     * lazy list comes some frames before it shows (B-284). For [takePrimed].
     */
    fun prime(
        signature: List<Any?>,
        scope: CoroutineScope,
        fill: () -> Priming,
    ) {
        if (held != null || first != null || primedFor?.let { sameButZone(it, signature) } == true) return
        val shared = SharedFill(fill)
        primedFor = signature
        primed = shared
        repeat(FILLERS) { scope.launch(aheadDispatcher) { shared.help() } }
    }

    /** What [prime] started for a body of [signature], once; null if nothing, or for another. */
    fun takePrimed(signature: List<Any?>): SharedFill? {
        val its = primed.takeIf { primedFor?.let { of -> sameButZone(of, signature) } == true }
        primed = null
        primedFor = null
        return its
    }

    /** Whether a first build was started and not taken yet. */
    val starting: Boolean get() = first != null

    /** Whether the first build is done or none is under way: [takeFirst] waits for nothing (B-277). */
    val firstDone: Boolean get() = first?.isDone ?: true

    /**
     * Starts [build] for [signature] on a background thread, to be taken by [takeFirst] in this frame's draw; [here], it is left
     * for that draw to make (B-284). It is given what [prime] filled for it, if anything.
     */
    fun startFirst(
        signature: List<Any?>,
        scope: CoroutineScope,
        here: Boolean = false,
        build: (FieldCache?) -> Pair<Built, FirstFrame?>,
    ) {
        if (held != null || first != null) return
        firstFor = signature
        val shared = SharedBuild(takePrimed(signature), build)
        first = shared
        if (!here) scope.launch(aheadDispatcher) { shared.run() }
    }

    /**
     * The first build started for [signature], waited for here; null if none was, or it was started for another
     * signature (the slot changed between layout and draw), which is then dropped. The frame it made goes to [memo] (B-284).
     */
    fun takeFirst(
        signature: List<Any?>,
        memo: FrameMemo,
    ): Built? {
        val f = first ?: return null
        val forNow = firstFor == signature
        first = null
        firstFor = null
        if (!forNow) {
            f.drop()
            return null
        }
        val (built, frame) = f.here()
        this.signature = signature
        pending = null
        held = built
        frame?.let { memo.keep(built.first, it) }
        return built
    }

    // B-225: the instance being built for the size a stretched body stands at.
    private var next: Deferred<NextBuilt>? = null
    private var leaving: Deferred<FirstFrame>? = null
    private var nextFor: List<Any?>? = null
    private var nextAt = Double.NaN

    /**
     * Starts [build] for [signature] on a background thread and returns null; what it made, waited for, in a later frame than that of
     * [now], in which the body and its neighbours may all ask (B-263). The frames that later frame draws go to [memo], and to
     * [leftMemo] the one it goes over from, of the instance held, which [leave] makes on a thread of its own (B-286). Not [wait]ed
     * for, it is null until all of it is made.
     */
    fun takeNext(
        signature: List<Any?>,
        now: Double,
        scope: CoroutineScope,
        memo: FrameMemo,
        leftMemo: FrameMemo,
        wait: Boolean,
        leave: (Built) -> FirstFrame,
        build: () -> NextBuilt,
    ): Built? {
        val n = next
        if (n != null && nextFor == signature) {
            if (nextAt == now) return null
            val left = leaving
            if (!wait && !(n.isCompleted && left?.isCompleted != false)) return null
            next = null
            nextFor = null
            leaving = null
            val made = n.awaitHere()
            memo.keep(made.built.first, made.frame)
            val had = held
            if (left != null && had != null) leftMemo.keep(had.first, left.awaitHere())
            return made.built
        }
        n?.cancel()
        leaving?.cancel()
        nextFor = signature
        nextAt = now
        next = scope.async(aheadDispatcher) { build() }
        leaving = held?.let { had -> scope.async(aheadDispatcher) { leave(had) } }
        return null
    }

    fun of(
        signature: List<Any?>,
        build: () -> Built,
    ): Built {
        val h = held
        if (h != null && signature == this.signature) return h
        this.signature = signature
        pending = null
        return build().also { held = it }
    }

    /**
     * Starts [build] on a background thread for [signature], once, and takes its result in the first frame after it is
     * done (B-153: never built in a frame for being late, as the browser's one thread runs such a build between frames
     * only when the frames leave it time). What the build made beside the instance goes to [taken] with it. A build for
     * another signature takes the place of one under way; [inTurn], it waits for that one to be taken (B-249): where each
     * takes longer than a tick, a body of a new size at every tick would otherwise keep its first to the end.
     * What was built beside the instance goes through [renew] before the two are taken (B-251); the one held is let go to
     * [letGo] then (B-266).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun <X> buildOffFrame(
        signature: List<Any?>,
        scope: CoroutineScope,
        taken: (Built, X) -> Unit,
        on: CoroutineDispatcher = aheadDispatcher,
        inTurn: Boolean = false,
        renew: suspend (Built, X) -> X = { _, x -> x },
        letGo: () -> Unit = {},
        build: suspend () -> Pair<Built, X>,
    ) {
        // One whose surface left with it under way is never taken: it holds nothing up.
        if (building?.isActive == true && pending != null && (inTurn || signature == pending)) return
        pending = signature
        val off: Deferred<Pair<Built, X>> = scope.async(on) { build() }
        // Undispatched: the wait for the next frame is registered in this one, so the result is taken in the next.
        building =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                withFrameNanos { }
                if (pending != signature) return@launch off.cancel()
                // Done by now, it is taken in this frame; else when it is, and its arrival asks for the next.
                val made = off.await()
                if (pending != signature) return@launch
                val beside = renew(made.first, made.second)
                if (pending != signature) return@launch
                letGo()
                if (of(signature) { made.first } === made.first) taken(made.first, beside)
                arrivals++
            }
    }
}

/** The instance of a size or a wear the body goes over to, and the frame of it that is drawn first (B-286). */
internal class NextBuilt(
    val built: Built,
    val frame: FirstFrame,
)

/** The frame of a resting body made with its first instance, for time [at]; [paths] as [FrameMemo.of]'s (B-284). */
internal class FirstFrame(
    val frame: BodyFrame,
    val at: Double,
    val paths: Boolean,
)

/** A tick's frame built ahead, with its image when one was asked for and the inputs that image was drawn with. */
internal class Ahead(
    val frame: BodyFrame,
    val image: RasterisedBody?,
    val inputs: List<Any?>?,
    /** B-110: the shader's brush, built ahead with the frame, for a body the shader draws. */
    val shaded: androidx.compose.ui.graphics.Brush? = null,
    /** B-233: the bodies beside it that it was joined with, none for one alone, and what it draws with them. */
    val beside: List<JoinPart> = emptyList(),
    val joined: BodyPaths? = null,
    /** B-293: the pixels a dp it was made for. */
    val density: Float = 1f,
)

/**
 * The next resting tick's frame of one body, built on a background thread (B-75): [prepare] starts it for an
 * instance and a time, once; [take] hands it over only for that very instance and time, and only once it is done.
 *
 * In the browser, whose one thread is the frame's too, a frame is never built in a frame for being late (B-155):
 * [take] with `orEarlier` hands over the latest frame done for the instance, a tick or more behind the clock, while the
 * next is still waiting for the thread; the body's boil then steps when the thread has time, not on every tick.
 */
internal class FrameAhead {
    private var instance: Instance? = null
    private var at = Double.NaN
    private var job: Deferred<Ahead>? = null

    // B-155: the latest frame handed over or done, and its instance and time.
    private var last: Ahead? = null
    private var lastFor: Instance? = null
    private var lastAt = Double.NaN

    /**
     * The frame built ahead for [g] at [t], once it is done; with [wait] (a test's [LocalMutantTickWaits], B-173), a frame
     * prepared for that very instance and time is waited for here instead of being missed while its thread is late.
     * The one handed over last is handed over again for its own time (B-286).
     * With [orEarlier], the latest frame done for a time before [t], but none from before [notBefore], the time the body
     * last drew: a frame prepared before a press waits here all through it, and would step the body back (B-220).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Suppress("ktlint:kapkan:swallowed-failure", "the wait's outcome is read from the job itself on the next line")
    fun take(
        g: Instance,
        t: Double,
        orEarlier: Boolean = false,
        wait: Boolean = false,
        notBefore: Double = Double.NEGATIVE_INFINITY,
    ): Ahead? {
        val j = job
        if (wait && j != null && !j.isCompleted && instance === g && at == t) {
            try {
                j.awaitHere()
            } catch (notWaited: Throwable) {
                // Only a wait: how the build ended is read from the job just below, and the browser, which
                // cannot wait at all, throws here by design.
            }
        }
        val done = j != null && j.isCompleted && j.getCompletionExceptionOrNull() == null
        if (done && instance === g && (at == t || (orEarlier && at <= t && at >= notBefore))) {
            // A frame cut at its grid's edge is built again in the frame, where the grid grows (B-97).
            val a = j.getCompleted().takeIf { !it.frame.field.cut } ?: return null
            last = a
            lastFor = g
            lastAt = at
            return a
        }
        // B-286: a body drawn again within its tick, as one that moves is on every frame, has that tick's frame already; by then the
        // one being built is the next tick's.
        return last.takeIf { lastFor === g && (lastAt == t || (orEarlier && lastAt <= t && lastAt >= notBefore)) }
    }

    /** A new instance is given a later frame before it is taken (B-251): the one it replaces builds no more of its own. */
    var gives = false

    /** The time of the frame [take] last handed over (B-220). */
    val takenAt: Double get() = lastAt

    private var band: Rect? = null

    /**
     * Builds the frame for [t] once, with an image of the body around [shown] (B-86); again for the same [t] only when
     * the window has moved out of the band the first build was given.
     */
    fun prepare(
        g: Instance,
        t: Double,
        shown: Rect?,
        scope: CoroutineScope,
        on: CoroutineDispatcher = aheadDispatcher,
        build: suspend (band: Rect?) -> Ahead,
    ) {
        val b = band
        val inside =
            (shown == null && b == null) ||
                (
                    shown != null && b != null && shown.left >= b.left && shown.top >= b.top &&
                        shown.right <= b.right && shown.bottom <= b.bottom
                )
        if (instance === g && at == t && inside) return
        job?.cancel()
        instance = g
        at = t
        val next = shown?.let { bandAround(it) }
        band = next
        job = scope.async(on) { build(next) }
    }

    /** The latest frame done for [g] and its time, if any (B-162). */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun latest(g: Instance): Pair<Ahead, Double>? {
        val j = job
        if (instance === g && j != null && j.isCompleted && j.getCompletionExceptionOrNull() == null) {
            return j.getCompleted() to at
        }
        val l = last ?: return null
        return if (lastFor === g) l to lastAt else null
    }

    /** Hands over a frame built with the body's first instance, for [t] (B-83). */
    fun preset(
        g: Instance,
        t: Double,
        built: Ahead,
    ) {
        job?.cancel()
        instance = g
        at = t
        band = null
        job = CompletableDeferred(built)
        last = null
        lastFor = null
    }
}

/**
 * What one surface keeps of its body across ticks: its instance, its frame ahead and its still layers. When the
 * surface leaves the composition (a tab left, a list item scrolled out and disposed) they go to [BodyPool], and a
 * surface composed later for the very same signature takes them back in its first draw: a screen visited again draws
 * its bodies at once, from their last frame, with nothing to build (B-156).
 */
internal class BodyKeep : androidx.compose.runtime.RememberObserver {
    var held = HeldInstance()
        private set
    var ahead = FrameAhead()
        private set
    var stillLayers = StillLayers()
        private set

    /** The pixels a dp its instance was drawn at first: what it was made for was measured there (B-293). */
    var madeAt = Float.NaN
        private set
    private var madeOf: Instance? = null

    /** [g] is drawn, at [density] pixels a dp. */
    fun drawnAt(
        g: Instance,
        density: Float,
    ) {
        if (madeOf === g) return
        madeOf = g
        madeAt = density
    }

    /** Whether this surface's body goes to the pool when it leaves (set by the surface at each composition). */
    var pooled = false

    // B-162: the instances this surface held before, by signature, each with its latest frame done: at most RECENT.
    private val recent = LinkedHashMap<List<Any?>, Pair<Built, Pair<Ahead, Double>?>>()

    /**
     * The instance for [signature]: the one held, or one this surface held before for it (B-162) — a navigation bar's
     * clean zone, which its pill widens at either end, takes three signatures as the pill moves — with its latest frame
     * done; else [build]'s.
     */
    fun of(
        signature: List<Any?>,
        build: () -> Built,
    ): Built {
        val h = held.current
        if (h != null && signature == held.signatureNow) {
            held.settle()
            return h
        }
        val back = recent.remove(signature)
        putBy()
        if (back == null) return held.of(signature, build)
        held.adopt(signature, back.first)
        back.second?.let { (a, at) -> ahead.preset(back.first.first, at, a) }
        return back.first
    }

    /** Puts the instance held by, among the recent, for another to take its place. */
    private fun putBy() {
        val h = held.current ?: return
        val was = held.signatureNow ?: return
        recent.remove(was)
        recent[was] = h to ahead.latest(h.first)
        while (recent.size > RECENT) recent.remove(recent.keys.first())
    }

    /** The instance this surface held for [signature] before, if it keeps it (B-162). */
    fun recentOf(signature: List<Any?>): Built? = recent[signature]?.first

    /**
     * Has the instance for [signature] take the place of the one held, between frames as [HeldInstance.buildOffFrame] does, with a
     * frame of the tick [at], or later if it comes late ([renew]): one this surface held before, if it keeps it, and else [build]'s
     * (B-266). [picture] builds a frame of either, null for none. The one it replaces is put by.
     */
    fun buildOffFrame(
        signature: List<Any?>,
        scope: CoroutineScope,
        at: Double,
        on: CoroutineDispatcher,
        inTurn: Boolean = false,
        renew: suspend (Built, Ahead, Double) -> Pair<Ahead, Double>,
        picture: suspend (Built, Double) -> Ahead?,
        build: () -> Built,
    ) {
        val back = recent[signature]
        held.buildOffFrame(
            signature,
            scope,
            on = on,
            inTurn = inTurn,
            taken = { built, first: Pair<Ahead, Double>? ->
                first?.let { (frame, its) -> ahead.preset(built.first, its, frame) }
            },
            renew = { built, first -> first?.let { (frame, its) -> renew(built, frame, its) } },
            letGo = {
                if (held.signatureNow != signature) {
                    recent.remove(signature)
                    putBy()
                }
            },
        ) {
            val built = back?.first ?: build()
            built to (back?.second ?: picture(built, at)?.let { it to at })
        }
    }

    /** Takes back what a surface of [signature] left in the pool; false if there is none, or this one has its own. */
    fun restore(signature: List<Any?>): Boolean {
        if (!pooled || !held.isEmpty || held.starting) return false
        val k = BodyPool.take(signature) ?: return false
        held = k.held
        ahead = k.ahead
        stillLayers = k.stillLayers
        madeAt = k.madeAt
        madeOf = k.madeOf
        return true
    }

    override fun onRemembered() {}

    override fun onForgotten() {
        if (pooled) held.signatureNow?.let { BodyPool.give(it, this) }
    }

    override fun onAbandoned() {}
}

/** B-284: the threads that fill what a first build needs, beside the frame's own. */
private const val FILLERS = 2

/** B-162: the instances a surface keeps besides the one it holds. */
private const val RECENT = 3

/**
 * Bodies whose surfaces left the composition, by signature, the most recently left last, at most [MAX] of them: a
 * body is some 0.3 to 1 MB of field and frame, so the pool holds about four screens of them (B-156).
 */
internal object BodyPool {
    private const val MAX = 48
    private val kept = LinkedHashMap<List<Any?>, BodyKeep>()

    /** Whether a body of [cassette] and [key] is kept, of whatever size (a signature's first two entries). */
    fun holds(
        cassette: String,
        key: String,
    ): Boolean = kept.keys.any { it[0] == cassette && it[1] == key }

    fun take(signature: List<Any?>): BodyKeep? = kept.remove(signature)

    fun give(
        signature: List<Any?>,
        keep: BodyKeep,
    ) {
        kept.remove(signature)
        kept[signature] = keep
        while (kept.size > MAX) kept.remove(kept.keys.first())
    }

    /** For tests: the pool emptied, as at a fresh start. */
    fun clear() = kept.clear()
}

/**
 * The last frame built in a frame, for its instance, time, heat (the tremble's and the press's, B-193) and
 * whether it has paths (B-160). A body redrawn on every
 * frame — sliding home, pouring a new fill, boiling — asked the generator for the same tick's frame each time; between
 * two ticks the frame is the same, and is taken from here.
 *
 * It also knows the time the body last drew ([drawn]), whoever built that frame and of whichever instance, so that a body
 * never draws an earlier one while its clock runs on (B-220), nor as another instance takes the place of its last (B-251).
 */
internal class FrameMemo(
    private val builtHere: (() -> Unit)? = null,
) {
    private var instance: Instance? = null
    private var at = Double.NaN
    private var heat = Double.NaN
    private var pressHeat = Double.NaN
    private var pressed = false
    private var paths = false
    private var frame: BodyFrame? = null

    private var drawnTime = Double.NEGATIVE_INFINITY

    /** The body drew its frame of time [t]. */
    fun drawn(t: Double) {
        drawnTime = t
    }

    /** The time the body was last drawn at; before all time if it was not, or if the clock was since set back past it. */
    fun drawnAt(now: Double): Double = if (drawnTime <= now) drawnTime else Double.NEGATIVE_INFINITY

    /** The frame built in the frame for [g] at [t], at whatever heat, if it is the last one built. */
    fun builtAt(
        g: Instance,
        t: Double,
    ): BodyFrame? = frame.takeIf { instance === g && at == t }

    /** Keeps [first], made on another thread for [g] at rest, as the frame built last (B-284). */
    fun keep(
        g: Instance,
        first: FirstFrame,
    ) {
        frame = first.frame
        instance = g
        at = first.at
        heat = 0.0
        pressHeat = 0.0
        pressed = false
        paths = first.paths
    }

    fun of(
        g: Instance,
        t: Double,
        k: Double,
        pressK: Double,
        pressed: Boolean,
        paths: Boolean,
        build: () -> BodyFrame,
    ): BodyFrame {
        val f = frame
        if (f != null && instance === g && at == t && heat == k && pressHeat == pressK && this.pressed == pressed &&
            this.paths == paths
        ) {
            return f
        }
        builtHere?.invoke()
        return build().also {
            frame = it
            instance = g
            at = t
            heat = k
            pressHeat = pressK
            this.pressed = pressed
            this.paths = paths
        }
    }
}

/**
 * Runs [step] (a count of columns in, whether done out) until it is done, letting the thread go to the page's frames
 * every [BUILD_STEP_MS] (B-161): each resumption is a task of its own on the browser's [aheadDispatcher].
 */
internal suspend inline fun inSteps(step: (Int) -> Boolean) {
    var since =
        kotlin.time.TimeSource.Monotonic
            .markNow()
    while (!step(COLUMNS_A_STEP)) {
        if (since.elapsedNow().inWholeMicroseconds >= BUILD_STEP_MS * 1000) {
            kotlinx.coroutines.yield()
            since =
                kotlin.time.TimeSource.Monotonic
                    .markNow()
        }
    }
}

/** B-161: a build's columns between two looks at the time, and the time it holds the thread before letting it go, ms. */
internal const val COLUMNS_A_STEP = 8
internal const val BUILD_STEP_MS = 4

/** B-251: how many times a new instance that came late is given a later frame before it is taken. */
internal const val LATER_FRAMES = 2
