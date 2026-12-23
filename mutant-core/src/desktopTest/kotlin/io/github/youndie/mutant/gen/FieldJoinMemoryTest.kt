package io.github.youndie.mutant.gen

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/** B-231: a pair that moves makes nothing on its frames once [FieldJoin] has its arrays: a march of its own made 1.7 MB. */
class FieldJoinMemoryTest {
    @Test
    fun `a moving pair allocates nothing to speak of`() {
        val k = 16.0
        val a = JoinScene.body(JoinScene.slots[0], "m/a", k)
        val b = JoinScene.body(JoinScene.slots[1], "m/b", k)
        val bodies = listOf(a, b)
        val join = FieldJoin()
        val parts = List(2) { JoinedBody() }

        fun frames(n: Int) =
            repeat(n) { q ->
                JoinScene.place(a, b, 1 to 0, 14 - q % 60 * .25)
                for (i in 0..1) join.join(bodies, i, k, parts[i])
            }
        frames(120)
        val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean
        val before = threads.currentThreadAllocatedBytes
        frames(600)
        val each = (threads.currentThreadAllocatedBytes - before) / 600
        assertTrue(each < 1000, "$each bytes a frame")
    }
}
