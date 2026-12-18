package io.github.youndie.mutant.surface

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * B-214: whether the first body drawn in the window compiles, ahead, the GPU programs Skia draws with under a clip path.
 * In the browser only: the desktop's goldens are drawn without it.
 */
internal expect val warmsClipPrograms: Boolean

// Once a page: Skia keeps the programs for as long as its context lives, the page's.
private var clipProgramsWarmed = false

/**
 * B-214: the programs Skia draws with under a clip path, compiled while the page loads. A clip that is not a rectangle
 * Skia makes a mask of, and every kind of draw under it — a fill, an image, a path through the path atlas — takes a GPU
 * program of its own, besides the one that draws the mask: six or seven, compiled in the frame that first clips by a path
 * and never again. A body's mosaic (its contour less its squares) and the keyframe loss (a band less its blocks) clip by
 * paths; on the sheet seven compiled in one frame 4.5 s after it loaded, as the first loss is due. A Mac compiles one in
 * about 2 ms; a loaded machine, through Chrome's D3D compiler on Windows, in 100–400 ms, which stops the page for up to a
 * second. The programs a loss draws its own bodies with are [MoshScene]'s to warm: they are the bodies' drawing.
 *
 * Here the first body drawn in the window draws those kinds once, under a path clip as the loss's and the mosaic's are, in
 * a layer composited at 1/255 over a 128 px square from its corner: a level of a pixel at most, in a frame of the page's
 * load, which is slow already. A layer out of the window is dropped by Skia with all it holds, which compiles nothing: a
 * body whose square is not wholly in the window waits for one whose square is.
 */
internal fun DrawScope.warmClipPrograms(at: LayoutCoordinates?) {
    if (clipProgramsWarmed || !warmsClipPrograms || at == null || !at.isAttached) return
    if (size.width < MIN_SIDE || size.height < MIN_SIDE) return
    // A square of its own from the body's corner, so a small body warms the sizes a large one draws.
    val w = WARM_SIDE
    val h = WARM_SIDE
    val p = at.localToWindow(Offset.Zero)
    var root: LayoutCoordinates = at
    while (true) root = root.parentCoordinates ?: break
    if (p.x + w > root.size.width || p.y + h > root.size.height || p.x < 0f || p.y < 0f) return
    clipProgramsWarmed = true
    val box = Rect(0f, 0f, w, h)
    // A rectangle less two blocks, as a body's contour less its mosaic's squares is, which Skia masks through its atlas;
    // and a band as wide as the keyframe loss's (B-163's cut, 10⁵ px either way) less the same blocks, too wide for the
    // atlas, which it masks on the CPU, with programs of their own.
    val blocks =
        Path().apply {
            addRect(Rect(w * .1f, h * .2f, w * .3f, h * .5f))
            addRect(Rect(w * .5f, h * .4f, w * .8f, h * .7f))
        }
    val clips =
        listOf(
            Path.combine(PathOperation.Difference, Path().apply { addRect(box) }, blocks),
            Path.combine(PathOperation.Difference, Path().apply { addRect(Rect(-WIDE, 0f, WIDE, h)) }, blocks),
        )
    // A drip's size, drawn through the path atlas, and one across the body, drawn without it.
    val small = blob(Rect(0f, 0f, SMALL_PATH, SMALL_PATH))
    val large = blob(box)
    val image = ImageBitmap(IMAGE_SIDE, IMAGE_SIDE)
    val alpha8 = ImageBitmap(IMAGE_SIDE, IMAGE_SIDE, ImageBitmapConfig.Alpha8)
    val canvas = drawContext.canvas
    canvas.saveLayer(box, Paint().apply { alpha = WARM_ALPHA })
    // The loss's band, an image drawn as it is under a rectangle's clip; and an alpha-only image in a colour.
    val strip = imageOfPixels(IntArray(WARM_SIDE.toInt() * STRIP_ROWS), WARM_SIDE.toInt(), STRIP_ROWS)
    drawImage(image)
    clipRect(0f, h * .25f + .5f, w, h) { strip.let { drawImage(it, Offset(0f, h * .25f)) } }
    drawImage(alpha8)
    drawImage(alpha8, colorFilter = ColorFilter.tint(Color.White))
    for (clip in clips) {
        for (op in listOf(ClipOp.Difference, ClipOp.Intersect)) {
            clipPath(clip, op) {
                drawRect(Color.White)
                drawImage(image)
                drawImage(
                    image,
                    IntOffset.Zero,
                    IntSize(IMAGE_SIDE, IMAGE_SIDE),
                    IntOffset.Zero,
                    IntSize(w.toInt(), h.toInt()),
                )
                drawPath(small, Color.White)
                drawPath(large, Color.White)
            }
        }
    }
    drawPath(small, Color.White)
    drawPath(large, Color.White)
    // A path too large for the atlas, as the Tape's tracking band is, which Skia masks on the CPU: in a colour and in an
    // image's pixels. Only its corner in the square is drawn.
    val huge = blob(Rect(0f, 0f, HUGE_PATH, HUGE_PATH))
    drawPath(huge, Color.White)
    drawPath(huge, ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated)))
    canvas.restore()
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
private const val WARM_SIDE = 128f
private const val SMALL_PATH = 48f
private const val HUGE_PATH = 1600f
private const val WIDE = 1e5f
private const val IMAGE_SIDE = 4
private const val STRIP_ROWS = 32

/** Composited at this alpha, the warm-up changes a pixel by a level at most, once. */
private const val WARM_ALPHA = 1f / 255f
