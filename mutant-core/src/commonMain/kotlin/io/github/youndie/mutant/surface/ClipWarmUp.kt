package io.github.youndie.mutant.surface

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.youndie.mutant.gen.DistanceField
import io.github.youndie.mutant.gen.GenPath
import io.github.youndie.mutant.gen.Slot

/**
 * B-214: whether the first body drawn in the window compiles, ahead, the GPU programs Skia draws with under a clip path.
 * In the browser only: the desktop's goldens are drawn without it.
 */
internal expect val warmsClipPrograms: Boolean

/**
 * B-214, B-227: the GPU programs Skia draws the kit with, compiled while the page loads. Every kind of draw takes a program
 * of its own, and another under each kind of clip: a rectangle off the pixel grid, a rounded box, a path, which Skia makes a
 * mask of. A program is linked in the frame that first needs it and never again: about 1 ms on a Mac that has compiled it
 * before, about 80 ms on one that has not, 100–400 ms on a loaded machine through Chrome's D3D compiler on Windows. The
 * first keyframe loss, press or venom then stops the page.
 *
 * Here the first body drawn in the window draws the kinds the gestures were found to need once, a [step][warmSteps] a frame,
 * so that no frame of the load waits for them all. They are drawn in a layer composited at 1/255 over a strip from the
 * body's corner: a level of a pixel at most. A layer out of the window is dropped by Skia with all it holds, which compiles
 * nothing: a body whose first square is not wholly in the window leaves it to one whose square is.
 *
 * The list is what `scripts/gpu-programs.mjs` counted under the motion bench's gestures, not every kind under every clip:
 * that was 46 programs nobody draws with. A new kind of drawing in a gesture shows there as a program linked inside it.
 */
internal object ProgramWarmUp {
    private var step = 0
    private var joint = 0
    private var warmer: LayoutCoordinates? = null

    /** B-234: whether there are bodies that may join: the shader they are drawn by then is warmed too, before the rest. */
    var joins = false

    // Read by the warmer alone, and moved after its step: the next frame draws it again, for the next step or for none.
    private var turn by mutableIntStateOf(0)

    /** Whether there is anything left to draw ahead. */
    val due: Boolean get() = warmsClipPrograms && (step < warmSteps.size || (joins && joint < JOINED_KINDS))

    /** Draws the next step into [ds], the body at [at], which [body] draws; [goo] is a layer to blur in. */
    fun draw(
        ds: DrawScope,
        at: LayoutCoordinates?,
        goo: GraphicsLayer?,
        body: DrawScope.() -> Unit,
    ) {
        if (!due || at == null || !at.isAttached || goo == null) return
        if (warmer !== at && warmer?.let { inWindow(it) } == true) return
        if (ds.size.width < MIN_SIDE || ds.size.height < MIN_SIDE || !inWindow(at)) return
        warmer = at
        turn
        val canvas = ds.drawContext.canvas
        canvas.saveLayer(Rect(0f, 0f, STRIP_WIDTH, WARM_SIDE), Paint().apply { alpha = WARM_ALPHA })
        if (joins && joint < JOINED_KINDS) {
            ds.joined(joint++)
        } else {
            Warmed(goo, body).apply { warmSteps[step++](ds) }
        }
        canvas.restore()
        turn++
    }

    /** Whether the square from the corner of [at] is wholly in the window: a small body warms the sizes a large one draws. */
    private fun inWindow(at: LayoutCoordinates): Boolean {
        if (!at.isAttached) return false
        val p = at.localToWindow(Offset.Zero)
        var root: LayoutCoordinates = at
        while (true) root = root.parentCoordinates ?: break
        return p.x >= 0f && p.y >= 0f && p.x + WARM_SIDE <= root.size.width && p.y + WARM_SIDE <= root.size.height
    }
}

/** What the steps draw with. */
private class Warmed(
    val goo: GraphicsLayer,
    val body: DrawScope.() -> Unit,
) {
    private val box = Rect(0f, 0f, WARM_SIDE, WARM_SIDE)
    val image = ImageBitmap(IMAGE_SIDE, IMAGE_SIDE)
    val alpha8 = ImageBitmap(IMAGE_SIDE, IMAGE_SIDE, ImageBitmapConfig.Alpha8)

    // A drip's size and one across a small body, drawn through the path atlas; and a card's contour, which the atlas does not
    // take and Skia masks on the CPU. Only what is in the strip is drawn.
    val small = blob(Rect(0f, 0f, SMALL_PATH, SMALL_PATH))
    val large = blob(box)
    val card by lazy(LazyThreadSafetyMode.NONE) { jagged(CARD_PATH) }

    private val blocks =
        Path().apply {
            addRect(Rect(WARM_SIDE * .1f, WARM_SIDE * .2f, WARM_SIDE * .3f, WARM_SIDE * .5f))
            addRect(Rect(WARM_SIDE * .5f, WARM_SIDE * .4f, WARM_SIDE * .8f, WARM_SIDE * .7f))
        }

    /** A rectangle less two blocks, as a body's contour less its mosaic's squares is, which Skia masks through its atlas. */
    val cut by lazy(LazyThreadSafetyMode.NONE) {
        Path.combine(PathOperation.Difference, Path().apply { addRect(box) }, blocks)
    }

    /** A band as wide as the keyframe loss's (B-163's cut, 10⁵ px either way) less the same blocks, masked on the CPU. */
    val band by lazy(LazyThreadSafetyMode.NONE) {
        Path.combine(PathOperation.Difference, Path().apply { addRect(Rect(-BAND, 0f, BAND, WARM_SIDE)) }, blocks)
    }

    val round = Path().apply { addRoundRect(RoundRect(box, CornerRadius(ROUND))) }

    /** A pill on its way, whose corners are neither a circle's nor each other's. */
    val pill =
        Path().apply {
            addRoundRect(
                RoundRect(
                    box,
                    topLeft = CornerRadius(ROUND, ROUND - 2f),
                    topRight = CornerRadius(ROUND - 4f, ROUND - 2f),
                    bottomRight = CornerRadius(ROUND - 4f, ROUND - 6f),
                    bottomLeft = CornerRadius(ROUND, ROUND - 6f),
                ),
            )
        }

    /** A circle, as a radio's body and a switch's thumb are cut (B-226). */
    val circle = Path().apply { addOval(box) }

    /** What a loss or a mosaic cuts, on the pixel grid: a fill, an image as it is and stretched. */
    fun DrawScope.onGrid() {
        drawRect(Color.White)
        drawImage(image)
        val whole = IntSize(IMAGE_SIDE, IMAGE_SIDE)
        drawImage(image, IntOffset.Zero, whole, IntOffset.Zero, IntSize(WARM_SIDE.toInt(), WARM_SIDE.toInt()))
    }

    /** And off it. In a step of its own: together with the others Skia draws both fills by the one program. */
    fun DrawScope.offGrid() {
        drawRect(Color.White, Offset(.5f, .5f), Size(WARM_SIDE - 1f, WARM_SIDE - 1f))
        translate(.5f, .5f) { drawImage(image) }
    }

    /** And its paths, through the atlas, and a line. */
    fun DrawScope.drips() {
        drawPath(small, Color.White)
        drawPath(large, Color.White)
        drawLine(Color.White, Offset(4.3f, 20.3f), Offset(90f, 20.3f), strokeWidth = 1f)
    }

    /**
     * An oval that is no circle, filled and stroked: a round part of a body stretched on its way. Moved, as the kit's
     * drawing is: Skia's programs for ovals differ where the canvas stands at its origin.
     */
    fun DrawScope.ovals() =
        translate(1f, 1f) {
            val size = Size(WARM_SIDE - 2f, WARM_SIDE * .7f)
            drawOval(Color.White, Offset.Zero, size)
            drawOval(Color.White, Offset.Zero, size, style = Stroke(LINE))
        }

    /** An alpha-only image in a colour, as a body's still layers are. */
    fun DrawScope.tinted() = drawImage(alpha8, colorFilter = ColorFilter.tint(Color.White))
}

/**
 * A joined body of nothing by its shader (B-234), in the four programs Skia makes of it: with flow lines and without, its edges on the
 * pixel grid and between pixels, where they are smoothed.
 */
private fun DrawScope.joined(kind: Int) {
    val side = 4
    val none = ByteArray(side * side * 2)
    val at = if (kind % 2 == 0) .5f else 0f
    val brush =
        bodyShaderBrush(
            DistanceField(FloatArray(side * side) { 1f }, side, side, 0.0, 0.0, 1.5),
            Slot(0.0, 0.0, 8.0, 8.0, 2.0, 2.0, .5, 1.0, false, 1.0, false, false, false, NOWHERE, NOWHERE),
            BodyLook(Color.White, Color.White, Color.White, 3f, shadow = Color.White),
            density,
            StillImage(ImageBitmap(IMAGE_SIDE, IMAGE_SIDE), 0f, 0f, IntOffset.Zero),
            if (kind >= 2) GenPath(listOf(intArrayOf(10, 10, 40, 10, 40, 40, 10, 40, 10, 10))) else GenPath.Empty,
            JoinTexels(side, side, none, none, none, none, 0f),
        ) ?: return
    translate(at, at) { drawRect(brush, Offset.Zero, Size(WARM_SIDE - 1f, WARM_SIDE - 1f)) }
}

private const val JOINED_KINDS = 4
private val NOWHERE = doubleArrayOf(0.0, 0.0, 0.0, 0.0)

/** What is drawn ahead, a frame each, in the order the gestures are likely to come: four programs a step at most. */
private val warmSteps: List<Warmed.(DrawScope) -> Unit> =
    buildList {
        // B-214: a loss's and a mosaic's.
        add { ds ->
            // The loss's band, an image drawn as it is under a rectangle's clip.
            val strip = imageOfPixels(IntArray(WARM_SIDE.toInt() * STRIP_ROWS), WARM_SIDE.toInt(), STRIP_ROWS)
            ds.drawImage(image)
            ds.clipRect(0f, WARM_SIDE * .25f + .5f, WARM_SIDE, WARM_SIDE) {
                drawImage(strip, Offset(0f, WARM_SIDE * .25f))
            }
            ds.drawImage(alpha8)
            ds.tinted()
        }
        // Under a path a draw takes one program whether it is kept inside the path or out of it.
        for (clip in listOf<Warmed.() -> Path>({ cut }, { band })) {
            add { ds -> ds.clipPath(clip()) { onGrid() } }
            add { ds -> ds.clipPath(clip()) { drips() } }
            add { ds -> ds.clipPath(clip()) { offGrid() } }
        }
        add { ds ->
            ds.drawPath(small, Color.White)
            ds.drawPath(large, Color.White)
            // As large as the Tape's tracking band is, in a colour and in an image's pixels.
            val huge = blob(Rect(0f, 0f, HUGE_PATH, HUGE_PATH))
            ds.drawPath(huge, Color.White)
            ds.drawPath(huge, ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated)))
        }
        // B-227: the body itself off the pixel grid, as a pill on its way is: the dearest program, so the first.
        add { ds -> ds.translate(.5f, .5f) { body() } }
        // A press. Contours that fill the atlas, whose insides Skia then draws apart; a card's, and under a card's.
        add { ds ->
            for (k in 0 until ATLAS_PATHS) ds.drawPath(jagged(WARM_SIDE - k), Color.White)
        }
        add { ds ->
            ds.drawPath(card, Color.White)
            ds.clipPath(card) { drawPath(card, Color.White) }
        }
        // B-279: a path inside a large body's contour and out of a small one's, two clips at once, the first masked on the CPU and the
        // second through the atlas. It reaches past the second, which takes a program of its own.
        add { ds -> ds.clipPath(card) { clipPath(small, ClipOp.Difference) { drawPath(large, Color.White) } } }
        // The choices' melting and the switch's slide: their round parts, whole and, below, under the melting's rectangle,
        // whose edge falls between pixels, with the tape's rectangles of a pixel or two. And a round box of the venom's: its
        // place is in whole numbers: about a body's own middle the circle's width and
        // height may differ in a float's last bit, and Skia draws an oval, by another program.
        add { ds ->
            ds.ovals()
            ds.drawCircle(Color.White, WARM_SIDE / 4, Offset(WARM_SIDE / 2, WARM_SIDE / 2))
        }
        add { ds ->
            ds.clipRect(.5f, 30.5f, WARM_SIDE - .5f, 60.5f) { ovals() }
            ds.clipRect(10.3f, 10.3f, 17.7f, 11.6f) {
                for (k in 0..4) drawRect(Color.White, Offset(8f + k * 2, 10f), Size(3f, 1f))
                for (k in 0..4) drawRect(Color.White, Offset(8.2f, 9.2f + k), Size(20f, 1f))
            }
        }
        add { ds -> ds.translate(.5f, .5f) { tinted() } }
        // What stands in a rounded box: the icons under the navigation's pill and out of it, a card that tunes in.
        add { ds ->
            ds.clipPath(round) { tinted() }
            ds.clipPath(round, ClipOp.Difference) { tinted() }
        }
        add { ds ->
            ds.clipPath(round) {
                drawPath(small, Color.White)
                drawPath(card, Color.White)
            }
        }
        add { ds ->
            ds.clipPath(pill) {
                tinted()
                translate(1f, 1f) { drawCircle(Color.White, WARM_SIDE / 2, Offset(WARM_SIDE / 2, WARM_SIDE / 2)) }
            }
            ds.clipPath(pill, ClipOp.Difference) { tinted() }
        }
        // B-226: under a circle. The first screen with a radio or a switch linked both in its first frame.
        add { ds ->
            ds.clipPath(circle) {
                drawRect(Color.White)
                drawPath(small, Color.White)
            }
        }
        // Outlines: a box's, a convex contour's, and one thinner than a pixel.
        add { ds ->
            ds.drawRect(Color.White, Offset(2f, 2f), Size(50f, 50f), style = Stroke(2f))
            val bent =
                Path().apply {
                    moveTo(1.5f, 1.2f)
                    lineTo(30f, 10f)
                    lineTo(20f, 30f)
                }
            ds.drawPath(bent, Color.White, style = Stroke(.7f))
            ds.drawPath(bent.apply { close() }, Color.White, style = Stroke(LINE))
        }
        // The venom's goo: a blur, then the alpha drawn hard again. Skia blurs the inside of a wide layer apart.
        add { ds ->
            gooLayer(goo, ds.density)
            goo.record(ds, ds.layoutDirection, IntSize(STRIP_WIDTH.toInt(), WARM_SIDE.toInt())) {
                drawPath(small, Color.White)
                drawPath(large, Color.White)
            }
            ds.drawLayer(goo)
        }
        // B-285: a few small contours with nothing beside them, as a press on a page at rest draws. Skia fills a path atlas of fifty
        // verbs or fewer by a program of its own, and while a page opens its bodies are in the atlas too: so one is drawn until
        // there has been a frame with nothing else in it.
        repeat(QUIET_WITHIN) { add { ds -> ds.drawPath(small, Color.White) } }
    }

/** A contour of over 50 verbs, as a body's is with its drips and its mosaic, in a square of [side]. */
private fun jagged(side: Float): Path =
    Path().apply {
        moveTo(0f, 0f)
        lineTo(side, 0f)
        for (i in TEETH downTo 0) {
            val x = side * i / TEETH
            quadraticTo(x + 4f, side, x, if (i % 2 == 0) side else side - 8f)
        }
        close()
    }

/**
 * A closed curve inside [r] with a dent, as a drip's outline is: Skia draws a concave path through its path atlas when it is
 * small, and a convex one, an oval or a rectangle by other programs.
 */
private fun blob(r: Rect): Path =
    Path().apply {
        moveTo(r.left, r.top)
        lineTo(r.right, r.top)
        cubicTo(r.right, r.top + r.height * .6f, r.left + r.width * .7f, r.bottom, r.left + r.width * .6f, r.bottom)
        // The dent: back up into the shape before going down again.
        cubicTo(
            r.left + r.width * .55f,
            r.top + r.height * .3f,
            r.left + r.width * .45f,
            r.top + r.height * .3f,
            r.left + r.width * .4f,
            r.bottom,
        )
        cubicTo(r.left + r.width * .3f, r.bottom, r.left, r.top + r.height * .6f, r.left, r.top)
        close()
    }

private const val MIN_SIDE = 8f

/** The square of a body that has to be in the window, and the strip the steps draw in: past the window it is cut. */
private const val WARM_SIDE = 128f
private const val STRIP_WIDTH = 320f
private const val SMALL_PATH = 48f
private const val CARD_PATH = 600f
private const val HUGE_PATH = 1600f
private const val BAND = 1e5f
private const val TEETH = 60

/** So many contours of [WARM_SIDE] px that the atlas holds over 256² of them, where Skia draws their insides apart. */
private const val ATLAS_PATHS = 12

/** Frames in which a page that opens comes to rest: on the M1 its atlas was its own again some ten after the other steps. */
private const val QUIET_WITHIN = 30
private const val ROUND = 24f
private const val LINE = 3f
private const val IMAGE_SIDE = 4
private const val STRIP_ROWS = 32

/** Composited at this alpha, a step changes a pixel by a level at most, for its frame. */
private const val WARM_ALPHA = 1f / 255f
