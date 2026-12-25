package io.github.youndie.mutant.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.LocalMutantBodyAsImage
import io.github.youndie.mutant.surface.LocalMutantTickWaits
import io.github.youndie.mutant.surface.MutantAppear
import io.github.youndie.mutant.surface.MutantScreen
import io.github.youndie.mutant.surface.onUiThread
import io.github.youndie.mutant.theme.MutantScreenClock
import io.github.youndie.mutant.theme.MutantTheme
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-221: a long frame delays a movement and does not eat it. Every kind of movement is run on frames given by hand, with one
 * frame of 100, 300 or 1000 ms right after it starts or in its middle, and draws from that frame on exactly what it draws
 * where the frame took 50 ms: it has moved by 50 ms of its curve and no further.
 */
class LongFrameTest {
    private class Kind(
        val name: String,
        /** Starts the movement by a press here, where a state does not start it. */
        val press: Offset? = null,
        val content: @Composable (on: Boolean) -> Unit,
    )

    private val kinds =
        listOf(
            Kind("a press") { on ->
                val source = remember { MutableInteractionSource() }
                LaunchedEffect(on) { if (on) source.emit(PressInteraction.Press(Offset(40f, 20f))) }
                MutantCard(Modifier.width(200.dp), onClick = {}, key = "press", interactionSource = source) {
                    MutantCardTitle("№3")
                }
            },
            Kind("chip pour") { on -> MutantChip("Шум", on, {}) },
            Kind("switch") { on -> MutantSwitch(on, {}, label = "Чистый сигнал") },
            Kind("checkbox melt") { on -> MutantCheckbox(on, {}, label = "Шум головки") },
            Kind("slider") { on -> MutantSlider(if (on) 8 else -8, {}, Modifier.width(300.dp)) },
            Kind("segmented venom") { on -> MutantSegmentedButton(listOf("SP", "LP", "EP"), if (on) 2 else 0, {}) },
            Kind("menu venom") { on -> MutantMenu(true, {}, listOf("SP", "LP", "EP"), if (on) 2 else 0, {}) },
            Kind("navigation pill") { on ->
                MutantNavigationBar(
                    listOf(
                        MutantNavigationItem("Эфир", MutantIcons.Home),
                        MutantNavigationItem("Очередь", MutantIcons.Schedule),
                        MutantNavigationItem("Поиск", MutantIcons.Search),
                    ),
                    if (on) 2 else 0,
                    {},
                    windowInsets = WindowInsets(0),
                )
            },
            Kind("tabs bar") { on ->
                MutantTabs(listOf(MutantTab("Дорожки"), MutantTab("Заметки"), MutantTab("Копии")), if (on) 2 else 0, {})
            },
            Kind("date drop") { on -> MutantDatePicker(2026, 11, if (on) 18 else 5, {}, { _, _ -> }) },
            Kind("dialog") { on -> MutantDialog(on, "Стереть запись?", {}) { MutantDialogAction("Да", {}) } },
            Kind("sheet") { on ->
                MutantBottomSheet(on, {}, windowInsets = WindowInsets(0)) { MutantButton("Готово", {}) }
            },
            Kind("drawer") { on ->
                MutantNavigationDrawer(on, {}, listOf(MutantDrawerItem("CH 01", "Эфир")), 0, {})
            },
            Kind("snackbar") { on ->
                Box(Modifier.fillMaxWidth().padding(top = 300.dp)) { MutantSnackbar("Добавлено", visible = on) }
            },
            Kind("pull to refresh") { on -> MutantPullToRefresh(on, {}) { Box(Modifier.size(300.dp, 200.dp)) } },
            tuneIn,
            Kind("a card leaving") { on ->
                MutantAppear(!on) { MutantCard(Modifier.width(200.dp), key = "out") { MutantCardTitle("№3") } }
            },
            Kind("a screen change") { on ->
                MutantScreen(on) {
                    MutantCard(Modifier.width(200.dp).height(if (on) 90.dp else 60.dp), key = "s$on") {
                        MutantCardTitle("$on")
                    }
                }
            },
            // The one movement on Compose's own animation.
            Kind("carousel", press = Offset(380f, 80f)) { _ ->
                MutantCarousel(
                    List(3) { MutantCarouselItem("Кассета $it", "Сторона A") },
                    Modifier.width(400.dp),
                    rememberPagerState(initialPage = 1) { 3 },
                )
            },
        )

    private val tuneIn get() =
        Kind("a card appearing") { on ->
            MutantAppear(on) { MutantCard(Modifier.width(200.dp), key = "in") { MutantCardTitle("№3") } }
        }

    /** The frames drawn after the movement starts, 16 ms apart but for the one numbered [longAt], which takes [longMs]. */
    private fun frames(
        kind: Kind,
        count: Int,
        longAt: Int = -1,
        longMs: Long = 16,
        start: Boolean = true,
    ): List<List<Int>> =
        onUiThread {
            var on by mutableStateOf(false)
            val scene =
                ImageComposeScene(420, 420, Density(1f)) {
                    // The picture of a tick must not depend on how fast the thread building it ran.
                    CompositionLocalProvider(
                        LocalMutantTickWaits provides true,
                        LocalMutantBodyAsImage provides false,
                    ) {
                        MutantTheme(reduceMotion = false) {
                            MutantScreenClock {
                                Box(Modifier.size(420.dp).background(MutantTheme.colors.background).padding(16.dp)) {
                                    kind.content(on)
                                }
                            }
                        }
                    }
                }
            try {
                var now = 0L

                fun frame(ms: Long): List<Int> {
                    now += ms * 1_000_000
                    val image = scene.render(now)
                    val bitmap = Bitmap.makeFromImage(image)
                    val bytes = checkNotNull(bitmap.readPixels())
                    return List(bytes.size / 4) { i ->
                        (bytes[4 * i].toInt() and 255) or ((bytes[4 * i + 1].toInt() and 255) shl 8) or
                            ((bytes[4 * i + 2].toInt() and 255) shl 16)
                    }
                }
                repeat(24) { scene.render(now + 16_000_000L * (it + 1)) }
                now += 16_000_000L * 24
                on = start
                kind.press?.takeIf { start }?.let {
                    scene.sendPointerEvent(PointerEventType.Press, it, type = PointerType.Touch)
                    scene.sendPointerEvent(PointerEventType.Release, it, type = PointerType.Touch)
                }
                return@onUiThread List(count) { frame(if (it == longAt) longMs else 16) }
            } finally {
                scene.close()
            }
        }

    private fun assertDelayed(longAt: Int) {
        val wrong = ArrayList<String>()
        for (kind in kinds) {
            val asked = frames(kind, longAt + 8, longAt, 50)
            // Against the same frames with nothing started: a body boils at rest too.
            val rest = frames(kind, longAt + 8, longAt, 50, start = false)
            if (asked.last() == rest.last()) wrong += "${kind.name}: nothing moves, so nothing is told"
            for (ms in listOf(100L, 300L, 1_000L)) {
                val got = frames(kind, longAt + 8, longAt, ms)
                for (i in asked.indices) {
                    val off = asked[i].indices.count { asked[i][it] != got[i][it] }
                    if (off > 0) {
                        wrong += "${kind.name}: a $ms ms frame leaves frame $i $off pixels from where a 50 ms one does"
                        break
                    }
                }
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    @Test
    fun `a long frame right after a movement starts moves it by 50 ms at most`() = assertDelayed(longAt = 1)

    @Test
    fun `a long frame in the middle of a movement moves it by 50 ms at most`() = assertDelayed(longAt = 7)

    @Test
    fun `a body appearing shows both of its mosaics after a first frame of 300 ms`() {
        // Within 213 ms, before the finished body, every picture is a step of the tune-in.
        val steps = frames(tuneIn, 13).drop(1).distinct()
        assertTrue(steps.size >= 2, "the two mosaics seen on even frames: ${steps.size}")
        val got = frames(tuneIn, 16, longAt = 1, longMs = 300)
        for ((i, step) in steps.withIndex()) assertTrue(step in got, "step $i of ${steps.size} was not shown")
    }
}
