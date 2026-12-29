package io.github.youndie.mutant.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import io.github.youndie.mutant.clock.MutantClock
import io.github.youndie.mutant.clock.readMutantClock
import io.github.youndie.mutant.gen.MoshPlan
import io.github.youndie.mutant.gen.MoshRun
import io.github.youndie.mutant.gen.moshPlan
import io.github.youndie.mutant.theme.LocalMutantCassette
import io.github.youndie.mutant.theme.LocalMutantCleanSignal
import io.github.youndie.mutant.theme.LocalMutantReduceMotion
import io.github.youndie.mutant.theme.MutantTheme
import io.github.youndie.mutant.tokens.MutantMotion
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The keyframe loss over a screen (the engine's `data-mu-mosh`, B-48): every 9 s, 3.5 s into the window, a band of 9–18
 * rows of 16 dp breaks into blocks of 16 and 8 dp that drag the picture of the screen's bodies for 900–1400 ms, then
 * recovers from the top in 375 ms. The words stay as they are: the band lies under the content, as the engine's canvas
 * lies under the page's text, the bodies inside it giving way to it, and their clean zones are kept clean.
 *
 * The loss is made of the bodies of this screen's [MutantSurface]s and its tracking dividers ([MutantDivider][io.github.youndie.mutant.components.MutantDivider],
 * a text button's line), drawn over [ground] (the screen's colour, which this paints in the band). It stops with the
 * clock (reduce motion, a held or frozen screen) and under «Чистый сигнал». One per screen: the engine runs one loss at
 * a time.
 *
 * [screen] names the screen the content shows — a destination, a tab, an item opened over them; any value with an
 * `equals`. When it changes, a running loss ends at once, its recovery not played, so the next frame shows the new
 * screen whole; and no loss starts for 1 s after the change (B-198, the designer's answer 24). What comes or goes elsewhere on
 * the same screen while a loss runs, as a message or the button it lifts, is drawn whole over the band (B-288). Left null, as by a
 * screen that never changes, the loss runs by its own clock alone. A scroll is not a screen change: content scrolled
 * under a running loss keeps the band's picture until it recovers.
 */
@Composable
public fun MutantKeyframeLoss(
    modifier: Modifier = Modifier,
    ground: Color = MutantTheme.colors.background,
    screen: Any? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    KeyframeLossBody(modifier, ground, null, content, screen = screen)
}

/**
 * [MutantKeyframeLoss]; [frozenAt] (a fixture's `data-mu-mosh-p`) starts the [first] loss at once and stands it at that
 * share of its run: 0.45 at 45 %, 1.2 into its recovery. [probe] becomes the scene's ([MoshScene.probe]).
 */
@Composable
internal fun KeyframeLossBody(
    modifier: Modifier,
    ground: Color,
    frozenAt: Double?,
    content: @Composable BoxScope.() -> Unit,
    first: Int = 1,
    probe: ((running: Boolean) -> Unit)? = null,
    screen: Any? = null,
) {
    val scene = remember { MoshScene(first) }
    scene.probe = probe
    val clock = readMutantClock()
    // B-198: after the composition that shows another screen applies, before that frame draws: its bodies draw whole.
    SideEffect {
        scene.follow(screen, clock.nowMs)
        scene.stand()
    }
    // B-250: the loss's steps are taken before the frame draws, so its picture and the bodies go by one edge.
    DisposableEffect(scene, clock) {
        val step = { scene.step(clock.restTimeMs()) }
        clock.onRestTick += step
        onDispose { clock.onRestTick -= step }
    }
    val cassette = LocalMutantCassette.current
    val off = LocalMutantCleanSignal.current
    val reduce = LocalMutantReduceMotion.current
    scene.cassette = cassette
    scene.ground = ground
    scene.frozenAt = frozenAt
    scene.density = androidx.compose.ui.platform.LocalDensity.current.density
    scene.live = !off && frozenAt == null && !reduce && !clock.frozen && !clock.paused && clock.holds == 0
    scene.scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        modifier
            .onGloballyPositioned { scene.coords = it }
            .drawBehind { scene.drawUnder(this, clock) },
    ) {
        // The content in a layer of its own: a step of the loss redraws the band, not every body.
        Box(Modifier.graphicsLayer()) {
            CompositionLocalProvider(LocalMutantMoshScene provides if (off) null else scene) { content() }
        }
    }
}

/** The scene a [MutantSurface] gives its body to, and takes the band from: the nearest [MutantKeyframeLoss]. */
internal val LocalMutantMoshScene = staticCompositionLocalOf<MoshScene?> { null }

/** One body of the scene: where it stands, how it draws, and its clean zone (dp, its own: x, y, w, h). */
internal class MoshBody {
    var coords: LayoutCoordinates? = null
    var draw: (DrawScope.() -> Unit)? = null

    /**
     * How it draws into the scene's snapshot, where that differs from [draw]: the snapshot is a bitmap on the CPU, and a
     * body the shader draws would run it there pixel by pixel (seconds a body in the browser); it draws by paths instead.
     */
    var snapshot: (DrawScope.() -> Unit)? = null
    var zone: DoubleArray? = null

    /** What the scene's snapshot draws of it. */
    val inSnapshot: (DrawScope.() -> Unit)? get() = snapshot ?: draw
}

/** Registers a surface's body with the scene for as long as it is composed. */
@Composable
internal fun rememberMoshBody(scene: MoshScene?): MoshBody {
    val body = remember { MoshBody() }
    DisposableEffect(scene) {
        scene?.bodies?.add(body)
        onDispose { scene?.bodies?.remove(body) }
    }
    return body
}

/**
 * A body's drawing: given to the scene for its snapshot, and drawn with the band cut out while a loss runs — the
 * engine's canvas covers the bodies there, but for its cleared blocks: through them the body shows, under whatever a
 * block's drag has drawn into them since.
 */
internal fun CacheDrawScope.moshBehind(
    scene: MoshScene?,
    body: MoshBody,
    snapshot: (DrawScope.() -> Unit)? = null,
    block: DrawScope.() -> Unit,
): DrawResult {
    val goo = if (ProgramWarmUp.due) obtainGraphicsLayer() else null
    return onDrawBehind {
        // Kept with or without a scene: a body off the screen draws it again rather than build a frame (B-87).
        body.draw = block
        body.snapshot = snapshot
        // B-214: every body draws through here, the first in the window before anything clips by a path.
        ProgramWarmUp.draw(this, body.coords, goo, block)
        if (scene == null) return@onDrawBehind block()
        // B-163: the band less its holes is one path in the scene's pixels, made once while it stands; a body moves the
        // canvas to the scene's origin to clip by it, where each body combined its own copy at every frame.
        // B-288: one the band's picture does not have where it stands is not the band's to hide.
        val at = scene.originOf(body.coords)?.takeIf { scene.holds(body, it) }
        val cut = if (at == null) null else scene.cutPath()
        if (at == null || cut == null) {
            block()
        } else {
            translate(-at.x, -at.y) {
                clipPath(cut, ClipOp.Difference) { translate(at.x, at.y) { block() } }
            }
            scene.drawHolesOver(this, body.coords)
        }
    }
}

/** The scene's loss: when it runs, its plan, its picture and where its band stands. */
@Stable
internal class MoshScene(
    private var count: Int,
) {
    var coords: LayoutCoordinates? = null
    val bodies = LinkedHashSet<MoshBody>()
    var cassette = ""
    var ground = Color.Transparent
    var frozenAt: Double? = null
    var live = false
    var density = 1f

    /** Where the bodies' pieces are painted ahead of a loss (B-159). */
    var scope: kotlinx.coroutines.CoroutineScope? = null

    // B-159: each body's picture for the next loss's snapshot, painted between frames ahead of it, and the window it is for.
    private val pieces = HashMap<MoshBody, BodyPiece>()
    private val asked = HashSet<MoshBody>()
    private var piecesFor = -1L

    /** Told, at each draw under the content, whether a loss runs: for tests only, never for a consumer. */
    var probe: ((Boolean) -> Unit)? = null

    // The band in scene pixels, top and bottom; NaN while no loss runs. Bodies read it as they draw.
    private var bandTop by mutableFloatStateOf(Float.NaN)
    private var bandBottom by mutableFloatStateOf(Float.NaN)

    // Bumped to ask for another draw, while a frozen loss waits for its bodies to have drawn once.
    private var retry by mutableIntStateOf(0)
    private var window = -1L
    private var plan: MoshPlan? = null
    private var picture: LossPicture? = null
    private var clean: LossPicture? = null

    // The blocks cut out of the snapshot (`gone`), in scene pixels.
    private var holes: List<Rect> = emptyList()

    // Bumped at each step of the blocks, for the bodies that draw the band over themselves.
    private var drawn by mutableIntStateOf(0)
    private var t0 = 0.0

    // The step the loss is at, and the last one its blocks were pulled for: the first is taken before the frame draws, the
    // second as the picture is drawn.
    private var step = -1
    private var pulled = -1

    // B-295: the step whose blocks are pulled already, between frames, in a picture that does not show them yet.
    private var pulledAhead = -1
    private var frozen = false
    private var tries = 0
    private val tinted = HashSet<MoshRun>()

    // B-214: the loss window this scene's bodies were last warmed for, or that they were at its first draw.
    private var warmedFor = NEVER

    // B-288: where each body stood as the loss began, in the scene's pixels.
    private val taken = HashMap<MoshBody, Offset>()

    // B-163: the band less its holes in the scene's pixels, and the band and holes it was made for.
    private var cut: Path? = null
    private var cutFor: Triple<Float, Float, List<Rect>>? = null

    // B-198: the screen the content shows, whether one was seen yet, and the clock's time before which no loss starts.
    private var screen: Any? = null
    private var screenSeen = false
    private var quietUntil = Double.NEGATIVE_INFINITY

    /**
     * B-198: the content shows [now] the screen [key]. On a change from the one before, a running loss ends at once, its
     * recovery not played, and none starts until [KEYFRAME_LOSS_QUIET_MS] past [now] (the clock's own time, not its tick: the
     * loss starts on a tick, which never runs ahead of it). The bodies' pictures painted ahead are another screen's.
     */
    fun follow(
        key: Any?,
        now: Double,
    ) {
        if (!screenSeen) {
            screenSeen = true
            screen = key
            return
        }
        if (key == screen) return
        screen = key
        quietUntil = now + KEYFRAME_LOSS_QUIET_MS
        if (plan != null) end()
        pieces.clear()
        asked.clear()
        piecesFor = -1L
    }

    /** Where [of] stands in the scene's pixels while a loss runs, or null while none does or the scene does not draw it. */
    fun originOf(of: LayoutCoordinates?): Offset? {
        if (bandTop.isNaN() || of == null) return null
        return coords?.offsetOf(of)
    }

    /**
     * B-288: whether the loss's picture stands for [body], now at [at]: it was there as the loss began, and has not gone elsewhere
     * by itself since. One scrolled from its place is the picture's still: the band keeps what it broke until it recovers.
     */
    fun holds(
        body: MoshBody,
        at: Offset,
    ): Boolean {
        val was = taken[body] ?: return false
        return (at - was).getDistance() < MOVED_PX || body.coords?.mutantInsideScroll() == true
    }

    /**
     * What the band covers in the scene's pixels — the band less its cleared blocks, which the engine's canvas leaves
     * transparent over the bodies — or null while no loss runs. Made once for a band and its blocks (B-163).
     */
    fun cutPath(): Path? {
        val top = bandTop
        val bottom = bandBottom
        if (top.isNaN()) return null
        val key = Triple(top, bottom, holes)
        cut?.let { if (cutFor == key) return it }
        val band = Path().apply { addRect(Rect(-HUGE, top, HUGE, bottom)) }
        val made =
            if (holes.isEmpty()) {
                band
            } else {
                Path.combine(PathOperation.Difference, band, Path().apply { for (h in holes) addRect(h) })
            }
        cut = made
        cutFor = key
        return made
    }

    /**
     * Over a body drawn through the cleared blocks, what the band holds there: nothing, where the body shows as it is, or
     * what a block's drag has drawn into them, over the body as on the engine's canvas.
     */
    fun drawHolesOver(
        scope: DrawScope,
        of: LayoutCoordinates?,
    ) {
        val top = bandTop
        if (holes.isEmpty() || top.isNaN() || of == null) return
        val at = coords?.offsetOf(of) ?: return
        // Only the blocks this body may ink, its drips' reach around it (B-88): a body under none of them is not drawn
        // again at every step.
        val reach = HOLE_REACH * scope.density
        val mine = Rect(at.x - reach, at.y - reach, at.x + of.size.width + reach, at.y + of.size.height + reach)
        val open = holes.filter { it.top >= top && it.overlaps(mine) }
        if (open.isEmpty()) return
        // Read so a step's drag into a block shows over the bodies too, not only under them.
        drawn
        ready(scope)
        val pic = picture ?: return
        val path = Path().apply { for (h in open) addRect(h.translate(-at.x, -at.y)) }
        scope.clipPath(path) { translate(-at.x, -at.y) { pic.draw(this) } }
    }

    /** A loss does not outlive what lets it run: the pause, a hold, «Чистый сигнал». */
    fun stand() {
        if (!live && frozenAt == null && plan != null) end()
    }

    /**
     * B-250: the loss at the clock's tick [t], before anything of its frame draws: whether one starts, which step it is at,
     * where its band stands, and whether it is over. The picture is made and its blocks are pulled in [drawUnder].
     */
    fun step(t: Double) {
        if (!live || frozenAt != null) return
        val win = floor(t / EVERY_MS).toLong()
        if (plan == null && win != window && t - win * EVERY_MS > OFFSET_MS && t >= quietUntil) {
            window = win
            coords?.let { if (it.isAttached) begin(it.size.toSize(), density, t) }
        }
        move(((t - t0) / STEP_MS).toInt())
    }

    /** Under the content: the band's picture while a loss runs. */
    fun drawUnder(
        scope: DrawScope,
        clock: MutantClock,
    ) {
        retry
        val p = frozenAt
        if (p != null) {
            if (plan == null && !frozen) startFrozen(scope, p)
        } else {
            val t = clock.restTimeMs()
            if (live && lossBandInMemory && plan == null) {
                warmUp(scope, t)
                prepareAhead(scope, t)
            }
            ready(scope)
        }
        probe?.invoke(plan != null)
        val pic = picture ?: return
        val top = bandTop
        if (top.isNaN()) return
        scope.clipRect(0f, top, scope.size.width, scope.size.height) { pic.draw(this) }
    }

    /** Starts a loss at [now] over a scene of [size] px: its plan, its band and the blocks cut out of it. */
    private fun begin(
        size: Size,
        d: Float,
        now: Double,
    ): Boolean {
        if (coords == null || bodies.isEmpty() || bodies.any { it.draw == null }) return false
        val w = (size.width / d).toInt()
        val h = (size.height / d).toInt()
        if (w < 16 || h < 16) return false
        val plan = moshPlan(cassette, count++, w, h)
        this.plan = plan
        holes = plan.runs.filter { it.gone }.map { Rect(it.x * d, it.y * d, (it.x + it.w) * d, (it.y + it.h) * d) }
        t0 = now
        step = -1
        pulled = -1
        pulledAhead = -1
        tinted.clear()
        bandTop = plan.y0 * d
        bandBottom = (plan.y0 + plan.rows * ROW) * d
        taken.clear()
        for (b in bodies) coords?.offsetOf(b.coords)?.let { taken[b] = it }
        return true
    }

    /** The loss's picture, of the bodies as they stand in the frame it starts in. */
    private fun paint(scope: DrawScope) {
        val me = coords ?: return
        val plan = plan ?: return
        val d = scope.density
        val pw = me.size.width
        val ph = me.size.height
        // B-88: kept as strips over the band and a row under it, where the blocks pull (at most 8 dp down); the bodies
        // draw straight into them.
        val bandFrom = floor(plan.y0 * d).toInt().coerceIn(0, ph)
        val bandTo = ceil((plan.y0 + (plan.rows + 1) * ROW) * d).toInt().coerceIn(0, ph)
        // B-158: in the browser the band's pixels are kept in this module's memory and handed to Skia once a step.
        val strips: LossPicture =
            if (lossBandInMemory) {
                BandPixels(pw, bandFrom, bandTo)
            } else {
                StripPicture(pw, bandFrom, bandTo, (ROW * d).roundToInt().coerceAtLeast(1))
            }
        if (strips is BandPixels) {
            paintBand(strips, scope, plan, me)
        } else {
            paintStrips(strips, scope, plan, me, ph)
        }
        picture = strips
        clean = strips.copy()
    }

    /** The snapshot as the strips take it: every body that meets the band drawn into them (B-88, B-154). */
    private fun paintStrips(
        strips: LossPicture,
        scope: DrawScope,
        plan: MoshPlan,
        me: LayoutCoordinates,
        ph: Int,
    ) {
        val d = scope.density
        strips.paint(Density(d, scope.fontScale), scope.layoutDirection, ph) {
            val y0 = plan.y0 * d
            val y1 = (plan.y0 + plan.rows * ROW) * d
            drawRect(ground, Offset(0f, y0), Size(size.width, y1 - y0))
            // B-154: a body whose reach misses the band draws nothing the band keeps: it is not drawn into the snapshot,
            // where drawing it built its frame by paths for nothing.
            val reach = HOLE_REACH * d
            for (b in bodies) {
                val c = b.coords ?: continue
                val at = me.offsetOf(c) ?: continue
                if (at.y - reach >= y1 || at.y + c.size.height + reach <= y0) continue
                val saved = drawContext.size
                drawContext.size = c.size.toSize()
                translate(at.x, at.y) { b.inSnapshot?.invoke(this) }
                drawContext.size = saved
            }
            // Only the band is the loss's: what the bodies drew above and below it is not.
            drawRect(Color.Black, Offset.Zero, Size(size.width, y0), blendMode = BlendMode.Clear)
            drawRect(Color.Black, Offset(0f, y1), Size(size.width, size.height - y1), blendMode = BlendMode.Clear)
            for (r in plan.runs) {
                if (r.gone) {
                    drawRect(
                        Color.Black,
                        Offset(r.x * d, r.y * d),
                        Size(r.w * d, r.h * d),
                        blendMode = BlendMode.Clear,
                    )
                }
            }
        }
    }

    /**
     * The snapshot in the band's memory (B-159): the ground, then each body that meets the band from the piece painted
     * for it ahead of the loss, or drawn now where none was; then the band alone kept, its cleared blocks cleared.
     */
    private fun paintBand(
        band: BandPixels,
        scope: DrawScope,
        plan: MoshPlan,
        me: LayoutCoordinates,
    ) {
        val d = scope.density
        val ph = me.size.height
        val y0 = plan.y0 * d
        val y1 = (plan.y0 + plan.rows * ROW) * d
        val reach = HOLE_REACH * d
        val meets =
            bodies.mapNotNull { b ->
                val c = b.coords ?: return@mapNotNull null
                val at = me.offsetOf(c) ?: return@mapNotNull null
                if (at.y - reach >= y1 || at.y + c.size.height + reach <= y0) null else Triple(b, c, at)
            }
        val missing = meets.filter { (b, _, _) -> pieces[b] == null }
        // B-163: the ground filled in the band's memory; Skia paints only a body that has no piece, and then is read out.
        band.fill(0f, y0, me.size.width.toFloat(), y1, ground)
        if (missing.isNotEmpty()) {
            band.paint(Density(d, scope.fontScale), scope.layoutDirection, ph) {
                for ((b, c, at) in missing) {
                    val saved = drawContext.size
                    drawContext.size = c.size.toSize()
                    translate(at.x, at.y) { b.inSnapshot?.invoke(this) }
                    drawContext.size = saved
                }
            }
        }
        for ((b, _, at) in meets) {
            val piece = pieces[b] ?: continue
            band.overlay(
                piece.px,
                piece.width,
                piece.height,
                at.x.roundToInt() - piece.reach,
                at.y.roundToInt() - piece.reach,
            )
        }
        pieces.clear()
        val clear =
            androidx.compose.ui.graphics
                .Paint()
                .apply { blendMode = BlendMode.Clear }
        band.drawRect(0f, 0f, me.size.width.toFloat(), y0, clear)
        band.drawRect(0f, y1, me.size.width.toFloat(), me.size.height.toFloat(), clear)
        for (r in plan.runs) if (r.gone) band.drawRect(r.x * d, r.y * d, (r.x + r.w) * d, (r.y + r.h) * d, clear)
    }

    /**
     * B-159: from [LEAD_MS] before the next loss, the bodies its band may meet (with room for a scroll meanwhile) paint
     * their pictures for its snapshot, each a task of its own between frames, so the loss's first frame only lays them in.
     */
    private fun prepareAhead(
        ds: DrawScope,
        t: Double,
    ) {
        val win = floor(t / EVERY_MS).toLong()
        val next = if (win != window && t - win * EVERY_MS <= OFFSET_MS) win else win + 1
        if (next * EVERY_MS + OFFSET_MS - t > LEAD_MS) return
        val sc = scope ?: return
        val me = coords ?: return
        val d = ds.density
        val w = (ds.size.width / d).toInt()
        val h = (ds.size.height / d).toInt()
        if (w < 16 || h < 16) return
        if (piecesFor != next) {
            piecesFor = next
            pieces.clear()
            asked.clear()
        }
        val plan = moshPlan(cassette, count, w, h)
        val y0 = plan.y0 * d
        val y1 = (plan.y0 + plan.rows * ROW) * d
        val margin = (HOLE_REACH + SCROLL_ROOM) * d
        val density = Density(d, ds.fontScale)
        val direction = ds.layoutDirection
        // Asked again at every tick until the loss for a body that had nothing to draw yet (a screen just composed, its
        // bodies still stand-ins): the first loss of a page found none of its pieces painted (B-163).
        for (b in bodies.toList()) {
            if (b in asked || b.inSnapshot == null) continue
            asked += b
            sc.launch(aheadDispatcher) {
                if (piecesFor != next || b !in bodies) return@launch
                val c = b.coords ?: return@launch
                val at = me.offsetOf(c) ?: return@launch
                if (at.y - margin >= y1 || at.y + c.size.height + margin <= y0) return@launch
                paintPiece(b, c, density, direction)?.let { pieces[b] = it }
            }
        }
    }

    /**
     * B-214: the GPU programs this scene's loss draws its bodies with, compiled ahead of it. While a loss runs each body
     * that meets the band is drawn under [cutPath], a band as wide as 10⁵ px less its blocks, which Skia masks on the CPU:
     * a body drawn by the shader (B-131) and its still layers' image take programs of their own there, four on the Library
     * screen, compiled in the loss's first frame and never again. [ProgramWarmUp] cannot draw them for it: they are the
     * bodies'. Here the bodies that meet the next loss's band are drawn under its cut, with the band drawn as the loss draws
     * it, into a layer composited at 1/255 — at the first draw where every body has drawn, and again as the pieces are
     * asked for (bodies drawn by then for the first time); only while the scene is in the window, where Skia draws it: a
     * layer out of the window is dropped with everything in it, and a loss there compiles nothing either.
     */
    private fun warmUp(
        ds: DrawScope,
        t: Double,
    ) {
        if (!warmsClipPrograms) return
        val win = floor(t / EVERY_MS).toLong()
        val next = if (win != window && t - win * EVERY_MS <= OFFSET_MS) win else win + 1
        val inLead = next * EVERY_MS + OFFSET_MS - t <= LEAD_MS
        val due = if (inLead) warmedFor != next else warmedFor == NEVER
        if (!due) return
        val me = coords ?: return
        if (bodies.isEmpty() || bodies.any { it.draw == null }) return
        val d = ds.density
        val w = (ds.size.width / d).toInt()
        val h = (ds.size.height / d).toInt()
        if (w < 16 || h < 16) return
        val inWindow = me.localToWindow(Offset.Zero)
        val root = rootOf(me).size
        if (inWindow.x >= root.width || inWindow.x + ds.size.width <= 0f) return
        if (inWindow.y >= root.height || inWindow.y + ds.size.height <= 0f) return
        warmedFor = if (inLead) next else WARMED_AT_FIRST_DRAW
        val plan = moshPlan(cassette, count, w, h)
        val y0 = plan.y0 * d
        val y1 = (plan.y0 + plan.rows * ROW) * d
        // At least one block, as a loss's cut has: a band with none is a rectangle, which Skia clips without a mask.
        val holesPath =
            Path().apply {
                val gone = plan.runs.filter { it.gone }
                if (gone.isEmpty()) addRect(Rect(0f, y0, ROW * d, y0 + ROW * d))
                for (r in gone) addRect(Rect(r.x * d, r.y * d, (r.x + r.w) * d, (r.y + r.h) * d))
            }
        val cut = Path.combine(PathOperation.Difference, Path().apply { addRect(Rect(-HUGE, y0, HUGE, y1)) }, holesPath)
        // Left transparent: the program that draws it does not read its pixels.
        val band = BandPixels(ds.size.width.roundToInt(), floor(y0).toInt(), ceil(y1).toInt())
        val reach = HOLE_REACH * d
        val canvas = ds.drawContext.canvas
        canvas.saveLayer(
            Rect(Offset.Zero, ds.size),
            androidx.compose.ui.graphics
                .Paint()
                .apply { alpha = WARM_ALPHA },
        )
        ds.clipRect(0f, y0, ds.size.width, ds.size.height) { band.draw(this) }
        for (b in bodies) {
            val draw = b.draw ?: continue
            val c = b.coords ?: continue
            val at = me.offsetOf(c) ?: continue
            if (at.y - reach >= y1 || at.y + c.size.height + reach <= y0) continue
            val saved = ds.drawContext.size
            ds.drawContext.size = c.size.toSize()
            ds.clipPath(cut, ClipOp.Difference) { translate(at.x, at.y) { draw() } }
            ds.drawContext.size = saved
        }
        ds.clipPath(holesPath) { band.draw(this) }
        canvas.restore()
    }

    /**
     * The picture as the step the loss is at has it: whoever draws first in a frame, the band or a body through a cleared block,
     * has it made. What the bodies read as they are drawn into it is theirs, not the caller's.
     */
    private fun ready(scope: DrawScope) {
        if (frozenAt != null || plan == null) return
        Snapshot.withoutReadObservation {
            if (picture == null) paint(scope)
            pull(scope)
        }
    }

    private fun startFrozen(
        scope: DrawScope,
        p: Double,
    ) {
        if (!begin(scope.size, scope.density, 0.0)) {
            // Its bodies have not drawn yet: ask for another frame, a few times at most (a scene with none waits on).
            if (tries++ < MAX_TRIES) retry++
            return
        }
        paint(scope)
        val plan = plan ?: return
        val last = floor(p * plan.durationMs / STEP_MS).toInt()
        for (k in 0..last) {
            if (this.plan == null) break
            move(k)
            pull(scope)
        }
        frozen = true
    }

    /** Takes the loss to step [n] (125 ms each): its blocks are to pull while it runs, then the band recovers from the top. */
    private fun move(n: Int) {
        val plan = plan ?: return
        if (n == step) return
        step = n
        val el = n * STEP_MS
        if (el < plan.durationMs) {
            drawn++
            return
        }
        val k = ceil(plan.rows * min(1.0, (el - plan.durationMs + 1) / RECOVER_MS)).toInt()
        if (k >= plan.rows) end() else bandTop = (plan.y0 + k * ROW) * density
    }

    /** Pulls the blocks in the picture for the step the loss is at, once. */
    private fun pull(scope: DrawScope) {
        val plan = plan ?: return
        val pic = picture ?: return
        val ref = clean ?: return
        if (step == pulled) return
        pulled = step
        if (step * STEP_MS >= plan.durationMs) return
        val d = scope.density
        val band = pic as? BandPixels
        band?.turn()
        if (pulledAhead != step) drag(pic, plan, step, d)
        // Where the words stand is this frame's to say: a scroll moves them.
        restoreCleanZones(pic, ref, d, plan)
        if (band != null && frozenAt == null) dragAhead(band, plan, step + 1, d)
    }

    /**
     * B-295: step [n]'s blocks pulled, and the band handed to Skia, between the frame before it and its own. A step falls on the
     * tick all the bodies take their next frame at, and in WebKit the two did not fit in a frame. One that is late is pulled in
     * its frame, as the first is.
     */
    private fun dragAhead(
        pic: BandPixels,
        plan: MoshPlan,
        n: Int,
        d: Float,
    ) {
        if (n * STEP_MS >= plan.durationMs) return
        val sc = scope ?: return

        fun due() = this.plan === plan && picture === pic && step == n - 1
        sc.launch(aheadDispatcher) {
            if (!due() || !pic.goAhead()) return@launch
            drag(pic, plan, n, d)
            pulledAhead = n
            // A task of its own: a frame may come between the two.
            sc.launch(aheadDispatcher) { if (due()) pic.handOver() }
        }
    }

    /** The blocks of step [n] pulled in [pic], and those tinted that are to be once. */
    private fun drag(
        pic: LossPicture,
        plan: MoshPlan,
        n: Int,
        d: Float,
    ) {
        val u = n * STEP_MS / plan.durationMs
        val paint =
            androidx.compose.ui.graphics
                .Paint()
        for (r in plan.runs) {
            if (r.gone || u < r.start) continue
            pic.drawPart(
                pic,
                IntOffset((r.x * d).roundToInt(), (r.y * d).roundToInt()),
                IntSize((r.w * d).roundToInt(), (r.h * d).roundToInt()),
                IntOffset(((r.x + r.vx) * d).roundToInt(), ((r.y + r.vy) * d).roundToInt()),
                paint,
            )
            if (r.tint >= 0 && tinted.add(r)) {
                val tp =
                    androidx.compose.ui.graphics.Paint().apply {
                        color = TINTS[r.tint].copy(alpha = TINT_ALPHA)
                        blendMode = BlendMode.Screen
                    }
                pic.drawRect(r.x * d, r.y * d, (r.x + r.w) * d, (r.y + r.h) * d, tp)
            }
        }
    }

    /** The bodies' clean zones (and 3 dp around them) inside the band are the clean snapshot's, as the engine's are. */
    private fun restoreCleanZones(
        pic: LossPicture,
        ref: LossPicture,
        d: Float,
        plan: MoshPlan,
    ) {
        val me = coords ?: return
        val y0 = plan.y0 * d
        val y1 = (plan.y0 + plan.rows * ROW) * d
        val clear =
            androidx.compose.ui.graphics
                .Paint()
                .apply { blendMode = BlendMode.Clear }
        val copy =
            androidx.compose.ui.graphics
                .Paint()
        for (b in bodies) {
            val z = b.zone ?: continue
            if (z[2] <= 0) continue
            val c = b.coords ?: continue
            val at = me.offsetOf(c) ?: continue
            val x = at.x + ((z[0] - ZONE_MARGIN) * d).toFloat()
            val y = at.y + ((z[1] - ZONE_MARGIN) * d).toFloat()
            val w = ((z[2] + 2 * ZONE_MARGIN) * d).toFloat()
            val h = ((z[3] + 2 * ZONE_MARGIN) * d).toFloat()
            if (y + h <= y0 || y >= y1) continue
            pic.drawRect(x, y, x + w, y + h, clear)
            val off = IntOffset(x.roundToInt().coerceAtLeast(0), y.roundToInt().coerceAtLeast(0))
            val sz =
                IntSize(
                    w.roundToInt().coerceAtMost(ref.width - off.x),
                    h.roundToInt(),
                )
            if (sz.width > 0 && sz.height > 0) pic.drawPart(ref, off, sz, off, copy)
        }
    }

    private fun end() {
        plan = null
        picture = null
        clean = null
        holes = emptyList()
        taken.clear()
        bandTop = Float.NaN
        bandBottom = Float.NaN
    }
}

/** Every 9 s, 3.5 s into the window (`t / 9000`, `> 3500`); a step each 125 ms; the recovery 375 ms. */
private const val EVERY_MS = MutantMotion.KEYFRAME_LOSS_EVERY_MS
private const val OFFSET_MS = 3500.0
private const val STEP_MS = 125.0
private const val RECOVER_MS = MutantMotion.KEYFRAME_LOSS_RECOVER_MS

/** B-198, the designer's answer 24: no loss starts for 1 s after a screen change. */
internal const val KEYFRAME_LOSS_QUIET_MS = 1000.0

/** B-159: how long before a loss its bodies' pieces are painted, and how far a scroll may move them meanwhile, dp. */
private const val LEAD_MS = 1500.0
private const val SCROLL_ROOM = 400f

/** A body's picture for a loss's snapshot, painted ahead (B-159): its box and [reach] px around it. */
private class BodyPiece(
    val px: IntArray,
    val width: Int,
    val height: Int,
    val reach: Int,
)

private fun paintPiece(
    b: MoshBody,
    c: LayoutCoordinates,
    density: Density,
    direction: androidx.compose.ui.unit.LayoutDirection,
): BodyPiece? {
    val draw = b.inSnapshot ?: return null
    val reach = (HOLE_REACH * density.density).roundToInt()
    val w = c.size.width + 2 * reach
    val h = c.size.height + 2 * reach
    val image = ImageBitmap(w, h)
    CanvasDrawScope().draw(
        density,
        direction,
        androidx.compose.ui.graphics
            .Canvas(image),
        Size(w.toFloat(), h.toFloat()),
    ) {
        translate(reach.toFloat(), reach.toFloat()) {
            val saved = drawContext.size
            drawContext.size = c.size.toSize()
            draw()
            drawContext.size = saved
        }
    }
    return BodyPiece(IntArray(w * h).also { readImagePixels(image, it) }, w, h, reach)
}

/** How far past its box a body may ink, dp, for the cleared blocks drawn over it (as B-87's reach off the screen). */
private const val HOLE_REACH = 64f

/** A band's row (16 dp) and the margin kept around a clean zone (3 dp). */
private const val ROW = 16
private const val ZONE_MARGIN = 3.0

/** The tints a block may take once (`#ff2e93`, `#b6ff1a`, `#19e3ff`), screened at 0.3. */
private val TINTS = listOf(Color(0xFFFF2E93), Color(0xFFB6FF1A), Color(0xFF19E3FF))
private const val TINT_ALPHA = .3f

/** How far a body is from where the loss found it to have moved, px: more than a rounding, less than anyone sees. */
private const val MOVED_PX = 1f

/** How many frames a frozen loss waits for its bodies to draw. */
private const val MAX_TRIES = 8

/** B-214: [MoshScene.warmUp] not run yet, or run at the scene's first draw, as windows are counted from 0. */
private const val NEVER = Long.MIN_VALUE
private const val WARMED_AT_FIRST_DRAW = Long.MIN_VALUE + 1

/** B-214: the warm-up's layer is composited at this alpha, a level of a pixel at most, once. */
private const val WARM_ALPHA = 1f / 255f

/** Far enough to cut the band across any body. */
private const val HUGE = 1e5f

/**
 * Where [of] stands in this scene's pixels, or null when the scene does not draw it: detached, or in another layout
 * hierarchy — a popup's (a menu, a tooltip), which reads the scene through the composition but floats over the screen
 * the loss covers (B-98).
 */
private fun LayoutCoordinates.offsetOf(of: LayoutCoordinates?): Offset? {
    if (of == null || !isAttached || !of.isAttached || rootOf(this) !== rootOf(of)) return null
    return localPositionOf(of, Offset.Zero)
}

private fun rootOf(c: LayoutCoordinates): LayoutCoordinates {
    var root = c
    while (true) root = root.parentCoordinates ?: return root
}
