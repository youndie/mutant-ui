package io.github.youndie.mutant.gen

import kotlin.math.ceil
import kotlin.math.floor

/** One drawn frame of a body: the outline, the highlight line and the flow lines, with what made them. */
internal class BodyFrame(
    val contour: GenPath,
    val highlight: GenPath,
    val flowLines: GenPath,
    val primitives: List<Primitive>,
    val field: DistanceField,
    val boilPhase: Int,
    val boil: Double,
    /** Whether the boil's tremble was damped in the webs (B-84). */
    val steadyWebs: Boolean = false,
)

/** The kit's resting boil and edge roughness (`props.boil`, `props.rough`; tokens `genome.boil`, `genome.noise`). */
internal const val REST_BOIL: Double = .8
internal const val REST_ROUGH: Double = .35

/** The resting tick and the pressed one is 1.5 times faster (tokens `motion.tick`, `motion.tick-hot`). */
internal const val TICK_MS: Double = 125.0

/** The highlight's level in the field, dp inside the outline (`march(F, -3.4)`). */
internal const val HIGHLIGHT: Double = -3.4

/** Points of the outline and of the highlight nearer than this, dp, are one (`pathBuf`). */
internal const val OUTLINE_STEP: Double = .9
internal const val HIGHLIGHT_STEP: Double = 1.1

/** A hole narrower than this, dp, is not drawn (`pathBuf`): in a still, and in a body that may be joined (B-231, B-267). */
internal const val MIN_HOLE: Double = 5.0

/** The widest ink line of the tokens' bodies, dp: a hole narrower than it is all ink (B-267). */
internal const val INK_LINE: Double = 3.0

/**
 * The frame the engine's `drawItem` draws at time [t] with heat [heat]: the boil phase from the tick,
 * boil' = boil · (1 + 2·heat) + 0.6·heat, drops held and bubbles added while hot, the field, then the
 * outline at 0, the highlight at −3.4 dp and the flow lines with boil'. [pressed] keeps the hot tick and
 * the held drops with no heat yet, as the engine does between press and the first heat. [steadyWebs] damps the
 * boil's tremble where the field is flat, so the webs between drips do not flip with the boil phase (B-84): a running
 * body's departure from the engine; a still keeps the engine's field. Such a body also shows the holes narrower than
 * [MIN_HOLE], which the engine leaves out: a web that breaks under one would be a gap at once (B-267). [pressHeat] is the
 * part of [heat] a press brings: the bubbles and the held drops follow it, the tremble follows [heat]; a hover's heat
 * trembles the outline with neither (B-193). Equal to [heat], the frame is the engine's.
 */
internal fun MutantGenerator.frame(
    g: Instance,
    cache: FieldCache,
    t: Double,
    heat: Double = 0.0,
    pressed: Boolean = false,
    steadyWebs: Boolean = false,
    grow: Boolean = true,
    /** B-110: false leaves the outline and highlight empty, for a body a shader draws from the field; not the flow lines (B-131). */
    paths: Boolean = true,
    pressHeat: Double = heat,
    /** B-225: the field keeps its [FieldLayers] whatever its cache was made for, on the same grid. */
    layers: Boolean = false,
): BodyFrame {
    val steps = frameSteps(g, cache, t, heat, pressed, steadyWebs, grow, paths, pressHeat, layers)
    var done = false
    while (!done) done = steps.columns(Int.MAX_VALUE)
    return steps.frame()
}

/** [frame] a few of its field's columns at a time (B-161): [FrameSteps.columns] until true, then [FrameSteps.frame]. */
internal fun MutantGenerator.frameSteps(
    g: Instance,
    cache: FieldCache,
    t: Double,
    heat: Double = 0.0,
    pressed: Boolean = false,
    steadyWebs: Boolean = false,
    grow: Boolean = true,
    paths: Boolean = true,
    pressHeat: Double = heat,
    layers: Boolean = false,
): FrameSteps {
    val el = g.slot
    val hot = heat > 0 || pressed
    val boilPhase = boilPhase(t, hot)
    val boil0 = REST_BOIL * el.calm
    val boil = boil0 * (1 + 2 * heat) + .6 * heat
    val prims = primitives(g, t, pressHeat > 0 || pressed)
    if (pressHeat > 0) prims += bubbles(g, t, pressHeat)
    val field =
        FieldSteps(g, cache, prims, t, REST_ROUGH * el.calm, boilPhase, boil, heat, boil0, steadyWebs, grow, layers)
    // B-267: a running body shows every hole of its field; one that may be joined has none a neighbour could open (B-231).
    val minHole = if (steadyWebs && cache.joinRadius == 0.0) 0.0 else MIN_HOLE
    return FrameSteps(this, g, t, prims, field, boilPhase, boil, steadyWebs, paths, minHole)
}

/** The outline of [lines] without the holes narrower than [minHole]; with them all, where it is 0, the thin ones inked whole. */
internal fun bodyOutline(
    lines: IsoLines,
    minHole: Double,
): GenPath = smoothPath(lines, OUTLINE_STEP, minHole, line = if (minHole > 0) 0.0 else INK_LINE)

/** A frame being built ([frameSteps]): its field a few columns at a time, then its lines. */
internal class FrameSteps(
    private val gen: MutantGenerator,
    private val g: Instance,
    private val t: Double,
    private val prims: List<Primitive>,
    private val field: FieldSteps,
    private val boilPhase: Int,
    private val boil: Double,
    private val steadyWebs: Boolean,
    private val paths: Boolean,
    private val minHole: Double,
) {
    /** Computes up to [count] more of the field's columns; true once it is whole. */
    fun columns(count: Int): Boolean = field.columns(count)

    fun frame(): BodyFrame {
        val el = g.slot
        val fd = field.field()
        val flow = if (g.flowLines.isEmpty()) GenPath.Empty else gen.flowLinePath(g, t, boilPhase, boil)
        val shuts = fd.layers != null && minHole > 0
        val contour =
            if (paths || shuts) {
                marched(fd, 0.0) { lines ->
                    val outline = if (paths) bodyOutline(lines, minHole) else GenPath.Empty
                    if (shuts) lines.shutHoles(minHole)
                    outline
                }
            } else {
                GenPath.Empty
            }
        if (!paths) return BodyFrame(contour, GenPath.Empty, flow, prims, fd, boilPhase, boil, steadyWebs)
        val highlight =
            marched(
                fd,
                HIGHLIGHT,
                ceil((el.r + 19) / fd.step).toInt() + fd.pad,
                floor((el.h + 7) / fd.step).toInt() + fd.pad,
            ) { smoothPath(it, HIGHLIGHT_STEP) }
        return BodyFrame(contour, highlight, flow, prims, fd, boilPhase, boil, steadyWebs)
    }
}

/**
 * The boil phase 0…3 a body trembles in at [ms] (the engine's `drawItem`): `floor(t / 125 + 0.001) mod 4`
 * at rest, every 83⅓ ms when [hot], whatever the resting tick's rate. The 0.001 makes a time a hair short
 * of a boundary count as past it, as the tick does not: at 83.333333 ms the hot phase is already 1 while
 * the hot tick is still 0.
 */
internal fun boilPhase(
    ms: Double,
    hot: Boolean,
): Int = (floor(ms / (if (hot) TICK_MS / 1.5 else TICK_MS) + .001) % 4).toInt()
