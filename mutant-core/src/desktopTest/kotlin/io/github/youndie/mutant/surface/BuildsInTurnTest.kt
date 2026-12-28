package io.github.youndie.mutant.surface

import androidx.compose.runtime.BroadcastFrameClock
import io.github.youndie.mutant.gen.DeadPixels
import io.github.youndie.mutant.gen.FieldCache
import io.github.youndie.mutant.gen.Instance
import io.github.youndie.mutant.gen.MutantGenerator
import io.github.youndie.mutant.gen.Slot
import io.github.youndie.mutant.gen.frame
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * B-249: a body asked for at another size at every tick, each taking longer than a tick to build. The builds stand in a queue
 * run by hand, as on a page whose one thread is busy.
 */
class BuildsInTurnTest {
    private val queue = ArrayDeque<Runnable>()
    private val frames = BroadcastFrameClock()
    private val held = HeldInstance()

    private fun surface() = CoroutineScope(Dispatchers.Unconfined + frames + Job())

    private fun CoroutineScope.ask(
        width: Int,
        inTurn: Boolean = true,
    ) = held.buildOffFrame(
        signature = listOf(width),
        scope = this,
        taken = { _, _: Unit -> },
        on = ByHand(queue),
        inTurn = inTurn,
    ) { bodyOf(width) to Unit }

    /** The page's thread is free, and a frame comes. */
    private fun built() {
        frames.sendFrame(0)
        while (queue.isNotEmpty()) queue.removeFirst().run()
    }

    private val width get() =
        held.current
            ?.first
            ?.slot
            ?.w
            ?.toInt()

    @Test
    fun `sizes asked for while one is built do not take its place`() {
        val surface = surface()
        for (w in 60..70) surface.ask(w)
        built()
        assertEquals(60, width, "the one under way is taken")
        surface.ask(70)
        built()
        assertEquals(70, width, "and then the latest")
        surface.cancel()
    }

    @Test
    fun `a body that takes no turns builds the latest size alone`() {
        val surface = surface()
        for (w in 60..70) surface.ask(w, inTurn = false)
        built()
        assertEquals(70, width)
        surface.cancel()
    }

    /** B-263: a body and its neighbours all ask in one frame. */
    @Test
    fun `none who asks has it in the frame it is first asked for in`() {
        val surface = surface()

        fun of(
            body: Triple<Instance, FieldCache, DeadPixels?>,
            at: Double,
        ) = FirstFrame(MutantGenerator("mutant").frame(body.first, body.second, at, 0.0), at, true)

        fun ask(now: Double) =
            held.takeNext(listOf(60), now, surface, FrameMemo(), FrameMemo(), wait = true, leave = { of(it, now) }) {
                bodyOf(60).let { NextBuilt(it, of(it, now)) }
            }
        repeat(3) { assertNull(ask(16.0)) }
        assertNotNull(ask(32.0))
        surface.cancel()
    }

    /** B-286: a carousel's cards waited some 20 ms of a frame for theirs on a phone. */
    @Test
    fun `one that is not waited for comes in the frame after it is made`() {
        val surface = surface()
        val held = HeldInstance()
        val made = bodyOf(60)
        val frame = FirstFrame(MutantGenerator("mutant").frame(made.first, made.second, 0.0, 0.0), 0.0, true)
        val go = CountDownLatch(1)

        fun ask(now: Double) =
            held.takeNext(listOf(60), now, surface, FrameMemo(), FrameMemo(), wait = false, leave = { frame }) {
                go.await()
                NextBuilt(made, frame)
            }
        for (now in 0..3) assertNull(ask(now * 16.0))
        go.countDown()
        val until = System.nanoTime() + 5_000_000_000
        var now = 4
        var taken = ask(now * 16.0)
        while (taken == null && System.nanoTime() < until) {
            Thread.sleep(1)
            taken = ask(++now * 16.0)
        }
        assertSame(made, taken)
        surface.cancel()
    }

    @Test
    fun `a build left with its surface holds up nothing`() {
        val left = surface()
        left.ask(60)
        left.cancel()
        queue.clear()
        for (w in listOf(70, 60)) {
            val back = surface()
            back.ask(w)
            built()
            assertEquals(w, width, "asked for by a surface that took the body from the pool")
            back.cancel()
        }
    }
}

private class ByHand(
    private val queue: ArrayDeque<Runnable>,
) : CoroutineDispatcher() {
    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) = queue.addLast(block)
}

private fun bodyOf(width: Int): Triple<Instance, FieldCache, DeadPixels?> {
    val slot =
        Slot(
            ox = 0.0,
            oy = 0.0,
            w = width.toDouble(),
            h = 20.0,
            r = 5.0,
            over = 0.0,
            dripShare = 0.0,
            wobble = 1.0,
            round = false,
            calm = 1.0,
            dead = false,
            marks = false,
            edge = false,
            textZone = doubleArrayOf(-99.0, -99.0, 0.0, 0.0),
            cleanZone = doubleArrayOf(0.0, 0.0, 0.0, 0.0),
        )
    return Triple(MutantGenerator("tape").instance(slot, "in turn"), FieldCache(), null)
}
