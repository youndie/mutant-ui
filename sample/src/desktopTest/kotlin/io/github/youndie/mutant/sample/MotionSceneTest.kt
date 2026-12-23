package io.github.youndie.mutant.sample

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.youndie.mutant.sample.motion.MotionHost
import io.github.youndie.mutant.sample.motion.MotionKind
import io.github.youndie.mutant.sample.motion.MotionScene
import io.github.youndie.mutant.sample.motion.MotionTarget
import io.github.youndie.mutant.sample.motion.Touch
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** B-216: the motion bench plays what it says it plays. What it measures is no matter of a test. */
@OptIn(ExperimentalTestApi::class)
class MotionSceneTest {
    /** Every touch of a visit changes what it is to change, on the test's own clock, so a page that moved is noticed here. */
    @Test
    fun every_gesture_of_a_visit_lands() =
        runComposeUiTest(ComposeUiTestConfig(testTimeout = 5.minutes)) {
            mainClock.autoAdvance = false
            val host = TestHost { mainClock.currentTime * 1_000_000 }
            setContent { MotionScene(host, visits = 1) }
            repeat(MOST_FRAMES) {
                if (host.frames != null) return@repeat
                mainClock.advanceTimeByFrame()
                runOnIdle { host.drain() }
            }
            val gestures =
                assertNotNull(host.frames, "the visit never ended").lines().filter { it.startsWith("g,") }.drop(1)
            assertEquals(emptyList(), gestures.filter { it.split(",")[4] == "no" }, "gestures that changed nothing")
            assertEquals(MotionKind.entries.map { it.name }.toSet(), gestures.map { it.split(",")[2] }.toSet())
        }

    /** Research D27: a kind added to the continuity gate's list is added to this one. */
    @Test
    fun the_kinds_are_the_continuity_gates() {
        val gate =
            File("../mutant-core/src/desktopTest/kotlin/io/github/youndie/mutant/continuity/Movements.kt")
                .readText()
                .substringAfter("enum class Gesture {")
                .substringBefore("}")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        assertTrue(gate.size > 1)
        assertEquals(gate, MotionKind.entries.map { it.name } - listOf("Blank", "Late"))
    }

    private class TestHost(
        private val now: () -> Long,
    ) : MotionHost {
        private val due = ArrayDeque<() -> Unit>()
        private var burning = 0L
        var frames: String? = null

        override val about = listOf("host test")

        // The control waits for a time to come, and the test's stands still inside a frame.
        override fun nowNs() = now() + burning.also { burning += 1_000 }

        override fun afterFrame(block: () -> Unit) {
            due += block
        }

        fun drain() {
            while (true) (due.removeFirstOrNull() ?: return)()
        }

        override fun collectorNs() = MotionHost.UNKNOWN

        override fun pin(target: MotionTarget): Modifier = SkikoTouches.pin(target)

        override fun touch(
            target: MotionTarget,
            touch: Touch,
            at: Offset,
            ms: Long,
        ) = SkikoTouches.touch(target, touch, at, ms)

        override fun say(line: String) = Unit

        override fun finished(frames: String) {
            this.frames = frames
        }
    }

    private companion object {
        const val MOST_FRAMES = 8_000
    }
}
