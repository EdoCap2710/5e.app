package io.github.edocap2710.fiveeapp.core.ui.theme

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The serpentine bodies of the Wyrm theme, as plain geometry: no Compose types, so the rules they keep
 * (how deep the parts lying over a card reach into it) are unit-tested on the JVM.
 *
 * Coordinates are "card units" (dp before the ornament's scale) measured from the corner the figure
 * starts at: `u` along the top edge, inward from the start side; `v` up, away from the card, so negative
 * values lie over (or behind) the card.
 */

/**
 * One stretch of a spine: a cubic Bézier from the previous knot to ([u], [v]), with the body's half
 * thickness [half] at its end. A [front] stretch lies over the card (its Front ornament draws it); any
 * other is drawn only behind the card, so where it dips below the top edge it seems to dive under the card.
 */
internal class SpineSegment(
    val c1u: Float,
    val c1v: Float,
    val c2u: Float,
    val c2v: Float,
    val u: Float,
    val v: Float,
    val half: Float,
    val front: Boolean,
)

/** Builds a spine stretch by stretch, from a first knot. */
internal class SpineBuilder(
    private val startU: Float,
    private val startV: Float,
    private val startHalf: Float,
) {
    private val segments = ArrayList<SpineSegment>()
    private var lastU = startU
    private var lastV = startV

    /** A stretch leaving and reaching its knots level, as along the crests and troughs of a wave. */
    fun wave(
        u: Float,
        v: Float,
        half: Float,
        front: Boolean,
    ) {
        val pull = (u - lastU) * WAVE_PULL
        curve(lastU + pull, lastV, u - pull, v, u, v, half, front)
    }

    /** A stretch with explicit control points. */
    fun curve(
        c1u: Float,
        c1v: Float,
        c2u: Float,
        c2v: Float,
        u: Float,
        v: Float,
        half: Float,
        front: Boolean,
    ) {
        segments += SpineSegment(c1u, c1v, c2u, c2v, u, v, half, front)
        lastU = u
        lastV = v
    }

    fun build(): DragonSpine = DragonSpine(startU, startV, startHalf, segments)

    private companion object {
        /** How far the level control points reach along a stretch: close to a sine wave. */
        const val WAVE_PULL = 0.42f
    }
}

/**
 * A spine sampled densely enough to be drawn as polygons: the centre line, its unit tangent and left
 * normal (pointing away from the card along a level stretch, the dragon's back), the half thickness and
 * whether each sample lies on a [SpineSegment.front] stretch.
 */
internal class DragonSpine(
    startU: Float,
    startV: Float,
    startHalf: Float,
    segments: List<SpineSegment>,
) {
    val count: Int = segments.size * SAMPLES + 1
    val u = FloatArray(count)
    val v = FloatArray(count)
    val tu = FloatArray(count)
    val tv = FloatArray(count)
    val half = FloatArray(count)
    val front = BooleanArray(count)

    /** Arc length from the first knot, in units. */
    val length = FloatArray(count)

    /**
     * The `u` ranges, as start/end pairs, holding every front stretch. Each run of front stretches
     * starts and ends on a crest clear of the card, so clipping the body to these ranges cuts it where
     * both layers draw the same pixels.
     */
    val frontRanges: FloatArray

    init {
        var pu = startU
        var pv = startV
        var ph = startHalf
        u[0] = startU
        v[0] = startV
        half[0] = startHalf
        segments.forEachIndexed { s, seg ->
            for (i in 1..SAMPLES) {
                val t = i.toFloat() / SAMPLES
                val k = s * SAMPLES + i
                u[k] = cubic(pu, seg.c1u, seg.c2u, seg.u, t)
                v[k] = cubic(pv, seg.c1v, seg.c2v, seg.v, t)
                half[k] = ph + (seg.half - ph) * t
                front[k] = seg.front
            }
            if (seg.front) front[s * SAMPLES] = true
            pu = seg.u
            pv = seg.v
            ph = seg.half
        }
        for (k in 0 until count) {
            val a = max(0, k - 1)
            val b = min(count - 1, k + 1)
            val du = u[b] - u[a]
            val dv = v[b] - v[a]
            val len = hypot(du, dv).takeIf { it > 0f } ?: 1f
            tu[k] = du / len
            tv[k] = dv / len
            if (k > 0) length[k] = length[k - 1] + hypot(u[k] - u[k - 1], v[k] - v[k - 1])
        }
        frontRanges = frontRanges(segments)
    }

    /** The left normal (the back) at sample [k]: the tangent turned a quarter anticlockwise. */
    fun nu(k: Int): Float = -tv[k]

    fun nv(k: Int): Float = tu[k]

    /**
     * How far the front stretches reach into a card [width] units wide, from its nearest edge, counting
     * their thickness and a shadow [drop] below them. The tail curling outside the end edge counts only
     * where it crosses the card.
     */
    fun frontReach(
        width: Float,
        drop: Float,
    ): Float {
        var reach = 0f
        for (k in 0 until count) {
            if (!front[k]) continue
            val depth = half[k] - v[k] + drop
            val fromStart = u[k] + half[k]
            val fromEnd = width - (u[k] - half[k])
            reach = max(reach, min(depth, min(fromStart, fromEnd)))
        }
        return reach
    }

    /** The first sample at or after [fraction] of the spine's length. */
    fun sampleAt(fraction: Float): Int {
        val target = length[count - 1] * fraction
        for (k in 0 until count) if (length[k] >= target) return k
        return count - 1
    }

    private fun frontRanges(segments: List<SpineSegment>): FloatArray {
        val ranges = ArrayList<Float>()
        var runStart = -1
        for (s in 0..segments.size) {
            val isFront = s < segments.size && segments[s].front
            if (isFront && runStart < 0) runStart = s
            if (!isFront && runStart >= 0) {
                var lo = Float.MAX_VALUE
                var hi = -Float.MAX_VALUE
                for (k in runStart * SAMPLES..s * SAMPLES) {
                    lo = min(lo, u[k])
                    hi = max(hi, u[k])
                }
                ranges += lo
                // The last run holds the tail: keep its range open past the curl.
                ranges += if (s == segments.size) Float.MAX_VALUE else hi
                runStart = -1
            }
        }
        return ranges.toFloatArray()
    }

    companion object {
        /** Samples per stretch: chords of 2 to 4 dp, smooth at any density. */
        const val SAMPLES = 20

        private fun cubic(
            p0: Float,
            p1: Float,
            p2: Float,
            p3: Float,
            t: Float,
        ): Float {
            val s = 1f - t
            return s * s * s * p0 + 3f * s * s * t * p1 + 3f * s * t * t * p2 + t * t * t * p3
        }
    }
}

/*
 * The spines the theme draws. Front troughs are placed so the body's underside reaches FRONT_BOTTOM
 * below the edge: with the shadow it casts on the card, still inside CardOrnament.MaxInwardReach.
 */

/** Depth of the underside of a front trough below the top edge, in units. */
internal const val FRONT_BOTTOM = 10.2f

/** How far below the body a front stretch's shadow falls on the card, in units. */
internal const val BODY_SHADOW = 1.4f

/** Where a behind trough dives: deep enough that none of the body shows above the edge. */
private const val BEHIND_TROUGH = -16f

/** The neck leaves the back of the head here (see the head in WyrmDragon.kt). */
internal const val NECK_U = 24f
internal const val NECK_V = 16f
internal const val SHOULDER_U = 50f
internal const val SHOULDER_V = 20f
private const val NECK_HALF = 4.6f
private const val SHOULDER_HALF = 6.2f
private const val TAIL_ROOT_HALF = 3.4f
private const val WAVE_LENGTH = 74f
private const val CREST_HIGH = 19f
private const val CREST_FALL = 6f

/** Where the last crest sits before the tail wraps the end corner, from the end edge. */
private const val TAIL_CREST_FROM_END = 34f

/** Half thickness along the body from the shoulder (0) to the root of the tail (1). */
private fun bodyHalf(f: Float): Float = SHOULDER_HALF + (TAIL_ROOT_HALF - SHOULDER_HALF) * f

/**
 * The header dragon: from the back of its head (at the top-start corner) over the shoulder, then an odd
 * number of waves along the top edge (the first and last diving behind the card, every other one lying
 * over the frame), then the tail wrapping the top-end corner of a card [width] units wide.
 */
internal fun headerSpine(width: Float): DragonSpine {
    val b = SpineBuilder(NECK_U, NECK_V, NECK_HALF)
    b.curve(NECK_U + 5.5f, NECK_V + 8.5f, SHOULDER_U - 12f, SHOULDER_V, SHOULDER_U, SHOULDER_V, SHOULDER_HALF, false)
    val end =
        waves(b, SHOULDER_U, width - TAIL_CREST_FROM_END, (width - TAIL_CREST_FROM_END - SHOULDER_U) / WAVE_LENGTH)
    cornerTail(b, end, width)
    return b.build()
}

/**
 * A wyrmling curled on a card: the header dragon's head, shoulder and [waves] waves, then a tail curling
 * up into a loop above the edge instead of wrapping the corner.
 */
internal fun wyrmlingSpine(waves: Int): DragonSpine {
    val b = SpineBuilder(NECK_U, NECK_V, NECK_HALF)
    b.curve(NECK_U + 5.5f, NECK_V + 8.5f, SHOULDER_U - 12f, SHOULDER_V, SHOULDER_U, SHOULDER_V, SHOULDER_HALF, false)
    val c = waves(b, SHOULDER_U, SHOULDER_U + waves * WAVE_LENGTH, waves.toFloat())
    b.curve(c + 14f, 13f, c + 26f, 4f, c + 34f, 14f, 2.6f, false)
    b.curve(c + 40f, 24f, c + 28f, 34f, c + 18f, 28f, 1.6f, false)
    b.curve(c + 10f, 22f, c + 17f, 13f, c + 26f, 19f, 0.7f, false)
    return b.build()
}

/**
 * The tail of a dragon lying behind the card: it rises from behind the top edge [length] units before the
 * end corner, crests, lies over the frame once, crests again and wraps the corner of a card [width] units
 * wide.
 */
internal fun tailSpine(
    width: Float,
    length: Float,
): DragonSpine {
    val start = width - length
    val b = SpineBuilder(start, BEHIND_TROUGH, TAIL_ROOT_HALF)
    val last = width - TAIL_CREST_FROM_END
    val step = (last - start) / TAIL_STEPS
    b.wave(start + step, CREST_HIGH - CREST_FALL / 2f, TAIL_ROOT_HALF, false)
    b.wave(start + step * 2f, -(FRONT_BOTTOM - TAIL_ROOT_HALF), TAIL_ROOT_HALF, true)
    b.wave(last, CREST_HIGH - CREST_FALL, TAIL_CREST_HALF, true)
    cornerTail(b, last, width)
    return b.build()
}

/** The stretches of a resting tail before it wraps the corner: rise, trough over the frame, crest. */
private const val TAIL_STEPS = 3f
private const val TAIL_CREST_HALF = 3f

/**
 * Adds about [humps] waves (rounded to an odd count, at least one) from the crest at [from] to the crest at
 * [to]; returns the `u` of the last crest. Troughs alternate behind and over the card, starting behind.
 */
private fun waves(
    b: SpineBuilder,
    from: Float,
    to: Float,
    humps: Float,
): Float {
    var n = max(1, humps.roundToInt())
    if (n % 2 == 0) n += if (humps > n) 1 else -1
    n = max(1, n)
    val length = (to - from) / n
    for (k in 0 until n) {
        val front = k % 2 == 1
        val troughHalf = bodyHalf((k + 0.5f) / n)
        val troughV = if (front) -(FRONT_BOTTOM - troughHalf) else BEHIND_TROUGH
        b.wave(from + length * (k + 0.5f), troughV, troughHalf, front)
        val f = (k + 1f) / n
        b.wave(from + length * (k + 1), CREST_HIGH - CREST_FALL * f, bodyHalf(f), front)
    }
    return to
}

/** The tail from the crest at [crest]: over the top-end corner, down the outside of the end edge, curling. */
private fun cornerTail(
    b: SpineBuilder,
    crest: Float,
    width: Float,
) {
    val w = width
    b.curve(crest + 14f, CREST_HIGH - CREST_FALL, w - 2f, 4f, w + 6f, -12f, 2.3f, true)
    b.curve(w + 13f, -22f, w + 14f, -32f, w + 6f, -34f, 1.3f, true)
    b.curve(w + 1f, -36f, w - 1.5f, -31f, w + 1f, -27f, 0.7f, true)
}

/** How far the corner tail reaches past the end edge, in units (curl plus the spade at its tip). */
internal const val TAIL_END_REACH = 16f

/** How far the corner tail reaches below the top edge, outside the card, in units. */
internal const val TAIL_DROP = 37f

/**
 * One outline of the dragon's head: subpaths of cubic Béziers in head coordinates (x toward the back of
 * the head, so the snout points to negative x; y up). Each subpath is `x0, y0` then six numbers per curve.
 */
internal class HeadPath(
    val closed: Boolean,
    val subpaths: List<FloatArray>,
)

/** Writes one subpath of a [HeadPath]; straight lines and quadratics are stored as cubics. */
internal class HeadPathBuilder(
    x: Float,
    y: Float,
) {
    private val points = arrayListOf(x, y)
    private var lastX = x
    private var lastY = y

    fun c(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x: Float,
        y: Float,
    ) {
        points.addAll(listOf(x1, y1, x2, y2, x, y))
        lastX = x
        lastY = y
    }

    fun l(
        x: Float,
        y: Float,
    ) = c(lastX, lastY, x, y, x, y)

    fun q(
        cx: Float,
        cy: Float,
        x: Float,
        y: Float,
    ) = c(
        lastX + (cx - lastX) * 2f / 3f,
        lastY + (cy - lastY) * 2f / 3f,
        x + (cx - x) * 2f / 3f,
        y + (cy - y) * 2f / 3f,
        x,
        y,
    )

    fun build(): FloatArray = points.toFloatArray()
}

private fun sub(
    x: Float,
    y: Float,
    block: HeadPathBuilder.() -> Unit,
): FloatArray = HeadPathBuilder(x, y).apply(block).build()

/**
 * The dragon's head in profile, looking out past the start side and down over the corner: a wedge of a
 * skull with a nasal horn and a brow spike, a half-open jaw with fangs, a slit-pupil eye, two swept-back
 * horns and a webbed frill behind the cheek. [place] maps head coordinates onto card units.
 */
internal object DragonHead {
    /** Where the head's origin (behind the eye) sits on the card, in card units, and how it is turned. */
    private const val AT_U = 18f
    private const val AT_V = 10f
    private const val ANGLE_DEGREES = -38f
    private const val SCALE = 1.05f
    private val cos = kotlin.math.cos(Math.toRadians(ANGLE_DEGREES.toDouble())).toFloat() * SCALE
    private val sin = kotlin.math.sin(Math.toRadians(ANGLE_DEGREES.toDouble())).toFloat() * SCALE

    fun placeU(
        x: Float,
        y: Float,
    ): Float = AT_U + x * cos + y * sin

    fun placeV(
        x: Float,
        y: Float,
    ): Float = AT_V - x * sin + y * cos

    val skull =
        HeadPath(
            closed = true,
            listOf(
                sub(-40f, 1f) {
                    c(-40f, 4.5f, -37f, 6f, -34f, 6.2f)
                    l(-31f, 9.5f) // nasal horn
                    l(-29f, 6.6f)
                    c(-23f, 7f, -18f, 8f, -13f, 10.5f)
                    l(-6f, 15.5f) // brow spike
                    l(-4f, 12f)
                    c(2f, 13f, 8f, 12f, 13f, 9f)
                    l(15f, 2f)
                    l(23f, -5f) // cheek spike
                    l(13f, -5f)
                    c(12f, -9f, 9f, -11.5f, 4f, -12f)
                    c(-6f, -13f, -16f, -11f, -26f, -9f)
                    c(-31f, -8f, -35f, -7f, -36f, -5f)
                    c(-30f, -4.5f, -20f, -3f, -8f, -2.5f)
                    c(-18f, -1.5f, -30f, -1f, -38.5f, -1f)
                },
            ),
        )

    /** The open mouth between the jaws. */
    val maw =
        HeadPath(
            closed = true,
            listOf(
                sub(-36f, -5f) {
                    c(-30f, -4.5f, -20f, -3f, -8f, -2.5f)
                    c(-18f, -1.5f, -30f, -1f, -38.5f, -1f)
                },
            ),
        )

    val fangs =
        HeadPath(
            closed = true,
            listOf(-35f to 2.4f, -30f to 3.8f, -25f to 2.4f, -20f to 2f).map { (x, len) ->
                sub(x, -1.2f) {
                    l(x + 1f, -1.2f - len)
                    l(x + 2.2f, -1.2f)
                }
            } +
                listOf(-33f, -27f, -21f).map { x ->
                    sub(x, -4.2f) {
                        l(x + 1f, -2.1f)
                        l(x + 2f, -4f)
                    }
                },
        )

    /** Folds of hide: under the brow, along the cheek and the jaw. */
    val creases =
        HeadPath(
            closed = false,
            listOf(
                sub(-4f, -5f) { c(2f, -3f, 8f, -4f, 12f, -8f) },
                sub(0f, 2f) { c(5f, 3f, 10f, 2f, 14f, -1f) },
                sub(-24f, -6.5f) { c(-18f, -6f, -12f, -6f, -6f, -7.5f) },
            ),
        )

    val brow = HeadPath(closed = false, listOf(sub(-19f, 8.2f) { c(-14f, 10f, -10f, 11.5f, -6f, 13.5f) }))

    val nostril = HeadPath(closed = false, listOf(sub(-36.5f, 4.6f) { c(-35f, 6f, -33f, 6f, -32f, 4.8f) }))

    val eye =
        HeadPath(
            closed = true,
            listOf(
                sub(-15f, 6.5f) {
                    c(-12f, 9.2f, -8f, 9f, -5.5f, 7f)
                    c(-8.5f, 5.6f, -12f, 5.4f, -15f, 6.5f)
                },
            ),
        )

    val pupil =
        HeadPath(
            closed = true,
            listOf(
                sub(-9.6f, 8.6f) {
                    c(-9f, 7.6f, -9f, 6.5f, -9.6f, 5.6f)
                    c(-10.2f, 6.5f, -10.2f, 7.6f, -9.6f, 8.6f)
                },
            ),
        )

    /** The long horn, swept back from the crown: outer edge out to the tip, inner edge back. */
    val hornOuter = floatArrayOf(0f, 13.5f, 7f, 21f, 19f, 24f, 34f, 18f)
    val hornInner = floatArrayOf(34f, 18f, 23f, 19f, 15f, 15f, 10f, 11f)

    /** The short horn under it. */
    val lowerHornOuter = floatArrayOf(10f, 8f, 18f, 14f, 28f, 14f, 36f, 9f)
    val lowerHornInner = floatArrayOf(36f, 9f, 26f, 9.5f, 19f, 7f, 15f, 3f)

    /** Where the frill's spines meet, behind the jaw, and their tips. */
    const val FRILL_ROOT_X = 10f
    const val FRILL_ROOT_Y = -3f
    val frillTips = floatArrayOf(30f, 8f, 32f, -2f, 28f, -12f, 19f, -18f)

    /** The frill's web: scalloped between the spine tips, each panel sagging toward the root. */
    val frill =
        HeadPath(
            closed = true,
            listOf(
                sub(13f, 9f) {
                    var px = 13f
                    var py = 9f
                    for (i in frillTips.indices step 2) {
                        val tx = frillTips[i]
                        val ty = frillTips[i + 1]
                        val mx = (px + tx) / 2f
                        val my = (py + ty) / 2f
                        q(mx + (FRILL_ROOT_X - mx) * FRILL_SAG, my + (FRILL_ROOT_Y - my) * FRILL_SAG, tx, ty)
                        px = tx
                        py = ty
                    }
                    q(10f, -14f, 4f, -11f)
                },
            ),
        )

    /** Head points the painter needs: the eye, the nostril, the mouth and the neck it turns about. */
    const val EYE_X = -10f
    const val EYE_Y = 7.2f
    const val NOSTRIL_X = -34.5f
    const val NOSTRIL_Y = 5.2f
    const val MOUTH_X = -34f
    const val MOUTH_Y = -3f
    const val NECK_X = 15f
    const val NECK_Y = 2f

    /** Every outline, for checking the head's reach. */
    val outlines: List<FloatArray>
        get() =
            listOf(skull, maw, fangs, frill).flatMap { it.subpaths } +
                listOf(hornOuter, hornInner, lowerHornOuter, lowerHornInner)

    private const val FRILL_SAG = 0.35f
}
