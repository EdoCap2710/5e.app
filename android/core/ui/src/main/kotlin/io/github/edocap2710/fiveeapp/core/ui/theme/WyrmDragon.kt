package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The Wyrm dragon, drawn from the geometry of WyrmGeometry.kt. Its body is one set of paths drawn by two
 * ornaments: behind the card whole (the card hides what dives under it), and over the card only within
 * the front ranges of its spine, each of those casting a soft shadow on the card.
 */

/** Arc length between belly plates, dorsal spines, and the scale rows on the back, in units. */
private const val PLATE_STEP = 3.6f
private const val SPINE_STEP = 7f

/** Below this half thickness the body is tail: no more dorsal spines. */
private const val SPINE_MIN_HALF = 1.8f

/** Ink outline widths, in units. */
private const val OUTLINE = 0.8f
private const val FINE = 0.6f

/**
 * Draws a dragon's body along [spine]: the whole of it when it is behind the card, only its front
 * ranges (with their shadows on the card) when [front]. With [foreleg], a clawed foreleg reaches from the
 * shoulder down over the frame (front only); with [wing], a folded wing rises from the shoulder (behind).
 */
internal fun CacheDrawScope.bodyPainter(
    spine: DragonSpine,
    map: WyrmMap,
    colors: DragonColors,
    front: Boolean,
    foreleg: Boolean,
    wing: Boolean = false,
): OrnamentPainter {
    // The spade is drawn by the layer holding the tip of the tail.
    val body = bodyPaths(spine, map, spade = spine.front[spine.count - 1] == front)
    val strokes = DragonStrokes(map)
    // The front ranges in pixels, ordered left to right whatever the layout direction.
    val ranges = FloatArray(spine.frontRanges.size)
    for (i in spine.frontRanges.indices step 2) {
        val lo = map.x(spine.frontRanges[i])
        val hi = map.x(min(spine.frontRanges[i + 1], map.widthUnits + OPEN_RANGE))
        ranges[i] = min(lo, hi)
        ranges[i + 1] = max(lo, hi)
    }
    val shadowDrop = map.len(BODY_SHADOW)
    val limb = if (front && foreleg) forelegPaths(map, colors) else null
    val wingPaths = if (!front && wing) wingPaths(map) else null
    val far = size.height + size.width
    return OrnamentPainter {
        wingPaths?.draw(this, colors, strokes)
        if (front) {
            for (i in ranges.indices step 2) {
                clipRect(left = ranges[i], top = -far, right = ranges[i + 1], bottom = far) {
                    // The shadow falls only on the card, below its top edge.
                    clipRect(top = 0f, bottom = far) {
                        translate(top = shadowDrop) { drawPath(body.outline, colors.shadow) }
                    }
                    body.draw(this, colors, strokes)
                }
            }
            limb?.draw(this, colors, strokes)
        } else {
            body.draw(this, colors, strokes)
        }
    }
}

/** How far past the card's end edge the open last front range (the tail) reaches, in units. */
private const val OPEN_RANGE = 60f
private const val SCALE_INK_ALPHA = 0.45f

/** The strokes every part of a dragon shares, sized for its map. */
private class DragonStrokes(
    map: WyrmMap,
) {
    val outline = Stroke(width = map.len(OUTLINE), join = StrokeJoin.Round)
    val fine = Stroke(width = map.len(FINE), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val rim = Stroke(width = map.len(1f), cap = StrokeCap.Round)
    val bone = Stroke(width = map.len(1.6f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val arm = Stroke(width = map.len(ARM_WIDTH), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val armInk = Stroke(width = map.len(ARM_INK), cap = StrokeCap.Round, join = StrokeJoin.Round)
}

private class BodyPaths(
    val outline: Path,
    val belly: Path,
    val rim: Path,
    val plates: Path,
    val spines: Path,
    val scales: Path,
    val spade: Path?,
) {
    fun draw(
        scope: DrawScope,
        colors: DragonColors,
        strokes: DragonStrokes,
    ) = with(scope) {
        drawPath(spines, colors.spines)
        drawPath(spines, colors.ink, style = strokes.fine)
        drawPath(outline, colors.hide)
        drawPath(belly, colors.belly)
        drawPath(plates, colors.plates, style = strokes.fine)
        drawPath(scales, colors.ink.copy(alpha = SCALE_INK_ALPHA), style = strokes.fine)
        drawPath(rim, colors.rim, style = strokes.rim)
        drawPath(outline, colors.ink, style = strokes.outline)
        if (spade != null) {
            drawPath(spade, colors.spines)
            drawPath(spade, colors.ink, style = strokes.fine)
        }
    }
}

private fun bodyPaths(
    spine: DragonSpine,
    map: WyrmMap,
    spade: Boolean,
): BodyPaths {
    val n = spine.count
    val outline = Path()
    val belly = Path()
    val rim = Path()
    with(map) {
        for (k in 0 until n) {
            val h = spine.half[k]
            val u = spine.u[k] + spine.nu(k) * h
            val v = spine.v[k] + spine.nv(k) * h
            if (k == 0) outline.move(u, v) else outline.line(u, v)
            // The belly: from just under the centre line to the underside.
            val bu = spine.u[k] - spine.nu(k) * h * BELLY_FROM
            val bv = spine.v[k] - spine.nv(k) * h * BELLY_FROM
            if (k == 0) belly.move(bu, bv) else belly.line(bu, bv)
            val ru = spine.u[k] + spine.nu(k) * h * RIM_AT
            val rv = spine.v[k] + spine.nv(k) * h * RIM_AT
            if (k == 0) rim.move(ru, rv) else rim.line(ru, rv)
        }
        for (k in n - 1 downTo 0) {
            val h = spine.half[k]
            val u = spine.u[k] - spine.nu(k) * h
            val v = spine.v[k] - spine.nv(k) * h
            outline.line(u, v)
            belly.line(u, v)
        }
    }
    outline.close()
    belly.close()
    val plates = Path()
    val spines = Path()
    val scales = Path()
    var nextPlate = PLATE_STEP
    var nextSpine = SPINE_STEP * 0.6f
    with(map) {
        for (k in 1 until n) {
            val h = spine.half[k]
            val cu = spine.u[k]
            val cv = spine.v[k]
            val nu = spine.nu(k)
            val nv = spine.nv(k)
            val tu = spine.tu[k]
            val tv = spine.tv[k]
            if (spine.length[k] >= nextPlate) {
                nextPlate += PLATE_STEP * sqrt(h / MAX_HALF)
                // A belly plate's edge, slightly swept back.
                plates.move(cu - nu * h * 0.1f, cv - nv * h * 0.1f)
                plates.line(cu - nu * h * 0.95f - tu * 0.6f, cv - nv * h * 0.95f - tv * 0.6f)
            }
            if (spine.length[k] >= nextSpine && h >= SPINE_MIN_HALF) {
                nextSpine += SPINE_STEP * sqrt(h / MAX_HALF)
                // A dorsal spine leaning back toward the tail.
                val height = h * 0.95f
                val bu = cu + nu * h * 0.8f
                val bv = cv + nv * h * 0.8f
                val w = h * 0.55f
                val au = bu - tu * w
                val av = bv - tv * w
                val eu = bu + tu * w
                val ev = bv + tv * w
                val tipU = bu + nu * height + tu * height * 0.55f
                val tipV = bv + nv * height + tv * height * 0.55f
                spines.move(au, av)
                spines.quad(au + nu * height * 0.6f, av + nv * height * 0.6f, tipU, tipV)
                spines.quad(eu + nu * height * 0.2f, ev + nv * height * 0.2f, eu, ev)
                spines.close()
                // A scale on the back between two spines: a chevron opening toward the tail.
                val mu = cu + nu * h * 0.3f + tu * 2f
                val mv = cv + nv * h * 0.3f + tv * 2f
                scales.move(mu - tu * h * 0.45f + nu * h * 0.3f, mv - tv * h * 0.45f + nv * h * 0.3f)
                scales.quad(mu, mv, mu - tu * h * 0.45f - nu * h * 0.3f, mv - tv * h * 0.45f - nv * h * 0.3f)
            }
        }
    }
    return BodyPaths(outline, belly, rim, plates, spines, scales, if (spade) spadePath(spine, map) else null)
}

private const val BELLY_FROM = 0.05f
private const val RIM_AT = 0.55f

/** The thickest half thickness of a body, for spacing details by size. */
private const val MAX_HALF = 6.2f

/** A barbed spade at the tip of the tail, pointing on along it. */
private fun spadePath(
    spine: DragonSpine,
    map: WyrmMap,
): Path {
    val k = spine.count - 1
    val pu = spine.u[k]
    val pv = spine.v[k]
    val tu = spine.tu[k]
    val tv = spine.tv[k]
    val nu = spine.nu(k)
    val nv = spine.nv(k)
    return Path().apply {
        with(map) {
            move(pu + nu * 0.7f - tu, pv + nv * 0.7f - tv)
            line(pu + nu * 2.8f - tu * 1.6f, pv + nv * 2.8f - tv * 1.6f)
            quad(pu + nu * 2.6f + tu * 2.2f, pv + nv * 2.6f + tv * 2.2f, pu + tu * 5f, pv + tv * 5f)
            quad(
                pu - nu * 2.6f + tu * 2.2f,
                pv - nv * 2.6f + tv * 2.2f,
                pu - nu * 2.8f - tu * 1.6f,
                pv - nv * 2.8f - tv * 1.6f,
            )
            line(pu - nu * 0.7f - tu, pv - nv * 0.7f - tv)
        }
        close()
    }
}

/** The foreleg: an arm bent at the elbow, three toes on the frame, talons hooked over it. */
private class ForelegPaths(
    val arm: Path,
    val spur: Path,
    val toes: Path,
    val knuckles: Path,
    val talons: Path,
    val talonFill: Brush,
) {
    fun draw(
        scope: DrawScope,
        colors: DragonColors,
        strokes: DragonStrokes,
    ) = with(scope) {
        drawPath(spur, colors.horn)
        drawPath(spur, colors.ink, style = strokes.fine)
        drawPath(arm, colors.ink, style = strokes.armInk)
        drawPath(arm, colors.hide, style = strokes.arm)
        drawPath(toes, colors.hide)
        drawPath(knuckles, colors.rim, style = strokes.fine)
        drawPath(toes, colors.ink, style = strokes.outline)
        drawPath(talons, talonFill)
        drawPath(talons, colors.ink, style = strokes.fine)
    }
}

private const val ARM_WIDTH = 5.8f
private const val ARM_INK = 7.4f

/** The longest talon of the foreleg reaches this far below the top edge, in units. */
internal const val FORELEG_TALON_REACH = 9f
private val ForelegTalons = floatArrayOf(7f, FORELEG_TALON_REACH - 0.5f, 7f)

private fun forelegPaths(
    map: WyrmMap,
    colors: DragonColors,
): ForelegPaths {
    val shoulderU = SHOULDER_U + 1f
    val shoulderV = SHOULDER_V - 2f
    val elbowU = SHOULDER_U + 7f
    val elbowV = 8f
    val wristU = SHOULDER_U - 3f
    val wristV = 2f
    val arm =
        Path().apply {
            with(map) {
                move(shoulderU, shoulderV)
                quad(shoulderU + 6f, shoulderV - 4f, elbowU, elbowV)
                quad(elbowU - 2f, 3f, wristU, wristV)
            }
        }
    val spur =
        Path().apply {
            with(map) {
                move(elbowU - 1f, elbowV + 2f)
                line(elbowU + 6f, elbowV + 1f)
                line(elbowU + 1f, elbowV - 2f)
            }
            close()
        }
    val toeAt = floatArrayOf(wristU - 5.5f, wristU, wristU + 5.5f)
    val toes =
        toeAt.fold(Path()) { foot, c ->
            Path.combine(PathOperation.Union, foot, Path().apply { addOval(map.oval(c, 1.8f, 3f, 3.2f)) })
        }
    val knuckles = Path()
    val talons = Path()
    toeAt.forEachIndexed { i, c ->
        val tip = -ForelegTalons[i]
        with(map) {
            knuckles.move(c - 1.8f, 3.2f)
            knuckles.quad(c, 4.6f, c + 1.8f, 3.2f)
            // From under the toe, over the frame, hooking toward the head.
            talons.move(c - 2.2f, -0.5f)
            talons.cubic(c - 2.6f, -4.5f, c - 1f, tip, c + 2.5f, tip - 0.5f)
            talons.cubic(c + 0.5f, tip + 2.5f, c + 1.8f, -3.5f, c + 2.2f, -0.5f)
            talons.close()
        }
    }
    val talonFill =
        Brush.linearGradient(
            listOf(colors.horn, colors.hornTip),
            start = map.at(0f, 0f),
            end = map.at(0f, -FORELEG_TALON_REACH),
        )
    return ForelegPaths(arm, spur, toes, knuckles, talons, talonFill)
}

/** A folded bat wing rising from the shoulder: a leading bone to the wrist, three fingers, webbed. */
private class WingPaths(
    val membrane: Path,
    val bones: Path,
) {
    fun draw(
        scope: DrawScope,
        colors: DragonColors,
        strokes: DragonStrokes,
    ) = with(scope) {
        drawPath(membrane, colors.hide)
        drawPath(membrane, colors.belly, alpha = WING_WEB_ALPHA)
        drawPath(membrane, colors.ink, style = strokes.outline)
        drawPath(bones, colors.spines, style = strokes.bone)
    }
}

private const val WING_WEB_ALPHA = 0.4f
private const val WING_SAG = 0.3f

/** The wing in units: root on the shoulder, the wrist above it, three finger tips fanning back. */
private val WingTips = floatArrayOf(66f, 51f, 82f, 46f, 92f, 33f)
private const val WING_ROOT_U = 46f
private const val WING_ROOT_V = 23f
private const val WING_WRIST_U = 56f
private const val WING_WRIST_V = 48f
private const val WING_BACK_U = 80f
private const val WING_BACK_V = 22f

private fun wingPaths(map: WyrmMap): WingPaths {
    val membrane =
        Path().apply {
            with(map) {
                move(WING_ROOT_U, WING_ROOT_V)
                line(WING_WRIST_U, WING_WRIST_V)
                var pu = WING_WRIST_U
                var pv = WING_WRIST_V
                for (i in WingTips.indices step 2) {
                    val tu = WingTips[i]
                    val tv = WingTips[i + 1]
                    if (i == 0) {
                        line(tu, tv)
                    } else {
                        // Each panel between two fingers sags toward the wrist.
                        val mu = (pu + tu) / 2f
                        val mv = (pv + tv) / 2f
                        quad(mu + (WING_WRIST_U - mu) * WING_SAG, mv + (WING_WRIST_V - mv) * WING_SAG, tu, tv)
                    }
                    pu = tu
                    pv = tv
                }
                val mu = (pu + WING_BACK_U) / 2f
                val mv = (pv + WING_BACK_V) / 2f
                quad(mu + (WING_WRIST_U - mu) * WING_SAG, mv + (WING_WRIST_V - mv) * WING_SAG, WING_BACK_U, WING_BACK_V)
            }
            close()
        }
    val bones =
        Path().apply {
            with(map) {
                move(WING_ROOT_U, WING_ROOT_V)
                line(WING_WRIST_U, WING_WRIST_V)
                for (i in WingTips.indices step 2) {
                    move(WING_WRIST_U, WING_WRIST_V)
                    line(WingTips[i], WingTips[i + 1])
                }
            }
        }
    return WingPaths(membrane, bones)
}

// ---------------------------------------------------------------- head

/** How far the head turns with each breath, and how the ember glow swells. */
private const val BREATH_DEGREES = 1.4f
private const val GLOW_REST = 0.55f
private const val GLOW_SWING = 0.45f
internal const val NOSTRIL_GLOW_RADIUS = 6f
private const val EYE_GLOW_RADIUS = 5.5f
private const val SPARKS = 3
internal const val SPARK_RISE = 16f

/** How far the embers drift away from the card for each unit they rise. */
internal const val SPARK_DRIFT = 0.2f
private const val SPARK_RADIUS = 0.9f
private const val TWO_PI = (2 * PI).toFloat()

/**
 * The dragon's head on the top-start corner (see [DragonHead]). In the dark its eye and nostrils glow,
 * swelling with each breath, embers drift up from its nostrils and the head rises a little as it breathes
 * in; phase 0 is the head at rest.
 */
internal fun CacheDrawScope.headPainter(
    map: WyrmMap,
    colors: DragonColors,
): OrnamentPainter {
    fun Path.head(points: FloatArray) {
        val h = DragonHead
        moveTo(map.x(h.placeU(points[0], points[1])), map.y(h.placeV(points[0], points[1])))
        var i = 2
        while (i + 5 < points.size) {
            cubicTo(
                map.x(h.placeU(points[i], points[i + 1])),
                map.y(h.placeV(points[i], points[i + 1])),
                map.x(h.placeU(points[i + 2], points[i + 3])),
                map.y(h.placeV(points[i + 2], points[i + 3])),
                map.x(h.placeU(points[i + 4], points[i + 5])),
                map.y(h.placeV(points[i + 4], points[i + 5])),
            )
            i += 6
        }
    }

    fun path(shape: HeadPath): Path =
        Path().apply {
            shape.subpaths.forEach {
                head(it)
                if (shape.closed) close()
            }
        }

    fun point(
        x: Float,
        y: Float,
    ): Offset = map.at(DragonHead.placeU(x, y), DragonHead.placeV(x, y))

    fun horn(
        outer: FloatArray,
        inner: FloatArray,
    ): Path =
        Path().apply {
            head(outer)
            val c1 = point(inner[2], inner[3])
            val c2 = point(inner[4], inner[5])
            val tip = point(inner[6], inner[7])
            cubicTo(c1.x, c1.y, c2.x, c2.y, tip.x, tip.y)
            close()
        }

    fun rings(
        outer: FloatArray,
        inner: FloatArray,
    ): Path =
        Path().apply {
            HornRings.forEach { t ->
                val a = bezierPoint(outer, t)
                val b = bezierPoint(inner, 1f - t)
                val pa = point(a.x, a.y)
                val pb = point(b.x, b.y)
                moveTo(pa.x, pa.y)
                lineTo(pb.x, pb.y)
            }
        }

    val skull = path(DragonHead.skull)
    val maw = path(DragonHead.maw)
    val fangs = path(DragonHead.fangs)
    val creases = path(DragonHead.creases)
    val brow = path(DragonHead.brow)
    val nostril = path(DragonHead.nostril)
    val eye = path(DragonHead.eye)
    val pupil = path(DragonHead.pupil)
    val frill = path(DragonHead.frill)
    val frillBones =
        Path().apply {
            val root = point(DragonHead.FRILL_ROOT_X, DragonHead.FRILL_ROOT_Y)
            val tips = DragonHead.frillTips
            for (i in tips.indices step 2) {
                val tip = point(tips[i], tips[i + 1])
                moveTo(root.x, root.y)
                lineTo(tip.x, tip.y)
            }
        }
    val horn = horn(DragonHead.hornOuter, DragonHead.hornInner)
    val hornRings = rings(DragonHead.hornOuter, DragonHead.hornInner)
    val lowerHorn = horn(DragonHead.lowerHornOuter, DragonHead.lowerHornInner)
    val hornFill =
        Brush.linearGradient(
            listOf(colors.horn, colors.horn, colors.hornTip),
            start = point(4f, 12f),
            end = point(34f, 18f),
        )
    val lowerHornFill =
        Brush.linearGradient(
            listOf(colors.horn, colors.hornTip),
            start = point(14f, 6f),
            end = point(36f, 9f),
        )

    val outline = Stroke(width = map.len(OUTLINE * 1.1f), join = StrokeJoin.Round)
    val fine = Stroke(width = map.len(FINE), cap = StrokeCap.Round)
    val browStroke = Stroke(width = map.len(1.6f), cap = StrokeCap.Round)
    val nostrilStroke = Stroke(width = map.len(1f), cap = StrokeCap.Round)
    val boneStroke = Stroke(width = map.len(1.2f), cap = StrokeCap.Round)

    val neck = point(DragonHead.NECK_X, DragonHead.NECK_Y)
    val turn = if (map.mirrored) -BREATH_DEGREES else BREATH_DEGREES
    val eyeAt = point(DragonHead.EYE_X, DragonHead.EYE_Y)
    val glint = point(DragonHead.EYE_X - 1.6f, DragonHead.EYE_Y + 0.9f)
    val glintRadius = map.len(0.7f)
    val nostrilAt = point(DragonHead.NOSTRIL_X, DragonHead.NOSTRIL_Y)
    val mouthAt = point(DragonHead.MOUTH_X, DragonHead.MOUTH_Y)
    val glowColors = listOf(colors.ember.copy(alpha = 0.7f), Color.Transparent)
    val glowRadius = map.len(NOSTRIL_GLOW_RADIUS)
    val eyeGlowRadius = map.len(EYE_GLOW_RADIUS)
    val nostrilGlow = Brush.radialGradient(glowColors, nostrilAt, glowRadius)
    val mouthGlow = Brush.radialGradient(glowColors, mouthAt, glowRadius)
    val eyeGlow = Brush.radialGradient(glowColors, eyeAt, eyeGlowRadius)
    // Embers rise from the nostril up and away from the card.
    val riseX = (map.x(-SPARK_RISE * SPARK_DRIFT) - map.x(0f))
    val riseY = (map.y(SPARK_RISE) - map.y(0f))
    val sway = map.len(1.6f)
    val sparkRadius = map.len(SPARK_RADIUS)
    val sparkOffset = FloatArray(SPARKS) { it / SPARKS.toFloat() }
    return OrnamentPainter { phase ->
        // 0 at rest, 1 at the top of the breath.
        val breath = 0.5f - 0.5f * cos(TWO_PI * phase)
        if (colors.dark) {
            val glow = GLOW_REST + GLOW_SWING * breath
            drawCircle(nostrilGlow, glowRadius, nostrilAt, alpha = glow)
            drawCircle(mouthGlow, glowRadius, mouthAt, alpha = glow * 0.8f)
        }
        rotate(turn * breath, neck) {
            drawPath(frill, colors.belly)
            drawPath(frillBones, colors.spines, style = boneStroke)
            drawPath(frill, colors.ink, style = fine)
            drawPath(lowerHorn, lowerHornFill)
            drawPath(lowerHorn, colors.ink, style = fine)
            drawPath(skull, colors.hide)
            drawPath(maw, colors.maw)
            drawPath(fangs, colors.fangs)
            drawPath(creases, colors.ink.copy(alpha = CREASE_ALPHA), style = fine)
            drawPath(skull, colors.ink, style = outline)
            drawPath(brow, colors.ink, style = browStroke)
            drawPath(horn, hornFill)
            drawPath(hornRings, colors.hornRings, style = fine)
            drawPath(horn, colors.ink, style = fine)
            if (colors.dark) {
                drawCircle(
                    eyeGlow,
                    eyeGlowRadius,
                    eyeAt,
                    alpha =
                        GLOW_REST + GLOW_SWING * breath,
                )
            }
            drawPath(eye, colors.eye)
            drawPath(pupil, colors.ink)
            drawCircle(colors.fangs, glintRadius, glint)
            drawPath(nostril, colors.ink, style = nostrilStroke)
        }
        if (colors.dark) {
            for (s in 0 until SPARKS) {
                val t = (phase + sparkOffset[s]) % 1f
                val fade = (1f - t) * min(1f, t * 5f)
                val x = nostrilAt.x + riseX * t + sway * sin(TWO_PI * (t + sparkOffset[s]))
                val y = nostrilAt.y + riseY * t
                drawCircle(colors.ember, sparkRadius * (1f - 0.5f * t), Offset(x, y), alpha = fade)
            }
        }
    }
}

private const val CREASE_ALPHA = 0.55f
private val HornRings = floatArrayOf(0.2f, 0.36f, 0.5f, 0.63f, 0.75f, 0.85f)

/** A point of the cubic Bézier p0..p3 (as x, y pairs) at [t]. */
private fun bezierPoint(
    p: FloatArray,
    t: Float,
): Offset {
    val s = 1f - t
    val a = s * s * s
    val b = 3f * s * s * t
    val c = 3f * s * t * t
    val d = t * t * t
    return Offset(a * p[0] + b * p[2] + c * p[4] + d * p[6], a * p[1] + b * p[3] + c * p[5] + d * p[7])
}
