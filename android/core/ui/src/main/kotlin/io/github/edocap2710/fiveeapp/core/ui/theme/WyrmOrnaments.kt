package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The ornaments of the Wyrm theme. Each is drawn in "card units": dp scaled by the ornament's size, in
 * local coordinates measured from the corner or edge it hangs on (`u` along the edge inward, `v` away
 * from the card), then mapped onto the card, mirrored for the end side and for right-to-left layouts.
 * Colours come from the scheme passed in, so they follow device colours.
 */
internal object WyrmOrnaments {
    /** A horn rising from behind a top corner and sweeping outward. */
    fun horn(
        colors: ColorScheme,
        end: Boolean,
        size: Float = 1f,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = sideOutset(end, side = HORN_SIDE_REACH * size, top = HORN_TOP_REACH * size),
            pivot = TransformOrigin(if (end) 1f else 0f, 0f),
            builder = OrnamentBuilder { hornPainter(colors, end, size) },
        )

    /** A dorsal ridge of fins along the middle of the top edge, tallest in the centre. */
    fun ridge(colors: ColorScheme): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(top = RIDGE_TOP_REACH.dp),
            pivot = TransformOrigin(0.5f, 0f),
            builder = OrnamentBuilder { ridgePainter(colors) },
        )

    /**
     * Three talons gripping a corner from outside, their tips curling onto the card's edge; the toes are
     * a deeper ember in the [dark], so the pale talons stand out.
     */
    fun claw(
        colors: ColorScheme,
        dark: Boolean,
        end: Boolean,
        top: Boolean,
        size: Float = 1f,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Front,
            outset =
                if (top) {
                    OrnamentOutset(top = CLAW_OUT_REACH.dp * size)
                } else {
                    OrnamentOutset(bottom = CLAW_OUT_REACH.dp * size)
                },
            inwardReach = CLAW_IN_REACH.dp * size,
            pivot = TransformOrigin(if (end) 1f else 0f, if (top) 0f else 1f),
            builder =
                OrnamentBuilder {
                    clawPainter(colors, if (dark) colors.primaryContainer else colors.primary, end, top, size)
                },
        )

    /** A bat wing raised behind a top corner of the card, its fingers fanning up and out. */
    fun wing(
        colors: ColorScheme,
        end: Boolean,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = sideOutset(end, side = WING_SIDE_REACH, top = WING_TOP_REACH),
            pivot = TransformOrigin(if (end) 1f else 0f, WING_PIVOT_Y),
            builder = OrnamentBuilder { wingPainter(colors, end) },
        )

    /**
     * Ember light seeping from behind the card's top edge and corners, breathing slowly, with sparks
     * drifting up from the edge. For dark schemes only: on a light ground it reads as a stain.
     */
    fun emberGlow(colors: ColorScheme): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(top = GLOW_REACH.dp),
            pivot = TransformOrigin(0.5f, 0f),
            ambientPeriodMillis = EMBER_PERIOD_MILLIS,
            builder = OrnamentBuilder { emberPainter(colors) },
        )

    /** A hide of overlapping scales in the primary colour, warmer near the top in the dark. */
    fun scales(
        colors: ColorScheme,
        dark: Boolean,
    ): CardTexture {
        val scaleAlpha = if (dark) DARK_SCALE_ALPHA else LIGHT_SCALE_ALPHA
        val heatAlpha = if (dark) HEAT_ALPHA else 0f
        return CardTexture(
            ink = colors.primary.copy(alpha = scaleAlpha + heatAlpha),
            builder = OrnamentBuilder { scalesPainter(colors.primary, scaleAlpha, heatAlpha) },
        )
    }

    private fun sideOutset(
        end: Boolean,
        side: Float,
        top: Float,
    ): OrnamentOutset =
        if (end) OrnamentOutset(end = side.dp, top = top.dp) else OrnamentOutset(start = side.dp, top = top.dp)
}

/**
 * Maps local ornament coordinates (in dp at [scale]) onto the card: `u` runs from the anchor side inward,
 * `v` from the anchor edge outward (negative values are inside the card).
 */
private class CardMap(
    scope: CacheDrawScope,
    end: Boolean,
    private val top: Boolean,
    scale: Float = 1f,
) {
    private val unit = scope.density * scale
    private val width = scope.size.width
    private val height = scope.size.height
    private val right = end != scope.isRtl

    fun x(u: Float): Float = if (right) width - u * unit else u * unit

    fun y(v: Float): Float = if (top) -v * unit else height + v * unit

    fun at(
        u: Float,
        v: Float,
    ): Offset = Offset(x(u), y(v))

    fun len(d: Float): Float = d * unit

    fun Path.move(
        u: Float,
        v: Float,
    ) = moveTo(x(u), y(v))

    fun Path.line(
        u: Float,
        v: Float,
    ) = lineTo(x(u), y(v))

    fun Path.quad(
        cu: Float,
        cv: Float,
        u: Float,
        v: Float,
    ) = quadraticTo(x(cu), y(cv), x(u), y(v))

    fun Path.cubic(
        u1: Float,
        v1: Float,
        u2: Float,
        v2: Float,
        u: Float,
        v: Float,
    ) = cubicTo(x(u1), y(v1), x(u2), y(v2), x(u), y(v))

    fun oval(
        cu: Float,
        cv: Float,
        ru: Float,
        rv: Float,
    ): Rect {
        val a = at(cu - ru, cv - rv)
        val b = at(cu + ru, cv + rv)
        return Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
    }
}

/** A point of the cubic Bézier p0..p3 at [t], in local units. */
private fun bezier(
    p: FloatArray,
    t: Float,
): Pair<Float, Float> {
    val s = 1f - t
    val a = s * s * s
    val b = 3f * s * s * t
    val c = 3f * s * t * t
    val d = t * t * t
    return (a * p[0] + b * p[2] + c * p[4] + d * p[6]) to (a * p[1] + b * p[3] + c * p[5] + d * p[7])
}

// Horn: outer edge from the base to the tip, inner edge from the tip back to the base (u, v pairs).
private val HornOuter = floatArrayOf(8f, -8f, -6f, 6f, -16f, 22f, -6f, 36f)
private val HornInner = floatArrayOf(-6f, 36f, -9f, 26f, 4f, 14f, 36f, -8f)
private val HornRidges = floatArrayOf(0.22f, 0.4f, 0.56f, 0.7f, 0.82f)
private const val HORN_SIDE_REACH = 11f
private const val HORN_TOP_REACH = 37f

private fun CacheDrawScope.hornPainter(
    colors: ColorScheme,
    end: Boolean,
    size: Float,
): OrnamentPainter {
    val map = CardMap(this, end, top = true, scale = size)
    val o = HornOuter
    val i = HornInner
    val horn =
        Path().apply {
            with(map) {
                move(o[0], o[1])
                cubic(o[2], o[3], o[4], o[5], o[6], o[7])
                cubic(i[2], i[3], i[4], i[5], i[6], i[7])
            }
            close()
        }
    val ridges =
        Path().apply {
            HornRidges.forEach { t ->
                val (ou, ov) = bezier(o, t)
                val (iu, iv) = bezier(i, 1f - t)
                with(map) {
                    move(ou, ov)
                    // Bowed toward the base, like the growth rings of a horn.
                    quad((ou + iu) / 2f, (ov + iv) / 2f - RIDGE_BOW, iu, iv)
                }
            }
        }
    // The outer curve again, drawn darker: the shaded side that gives the horn its volume.
    val shade =
        Path().apply {
            with(map) {
                move(o[0], o[1])
                cubic(o[2], o[3], o[4], o[5], o[6], o[7])
            }
        }
    val fill =
        Brush.linearGradient(
            listOf(colors.primary, colors.primary, colors.onSurface),
            start = map.at(22f, -6f),
            end = map.at(o[6], o[7]),
        )
    val ridgeColor = colors.surface.copy(alpha = HORN_RIDGE_ALPHA)
    val ridgeStroke = Stroke(width = map.len(1.3f), cap = StrokeCap.Round)
    val shadeColor = colors.onSurface.copy(alpha = HORN_SHADE_ALPHA)
    val shadeStroke = Stroke(width = map.len(2.5f), cap = StrokeCap.Round)
    return OrnamentPainter {
        drawPath(horn, fill)
        drawPath(shade, shadeColor, style = shadeStroke)
        drawPath(ridges, ridgeColor, style = ridgeStroke)
    }
}

private const val RIDGE_BOW = 2.5f
private const val HORN_RIDGE_ALPHA = 0.5f
private const val HORN_SHADE_ALPHA = 0.4f

private const val RIDGE_TOP_REACH = 19f
private const val FIN_PITCH = 15f
private const val FIN_WIDTH = 12f
private const val FIN_MIN_HEIGHT = 5f
private const val FIN_EXTRA_HEIGHT = 13f
private const val RIDGE_SPAN = 0.42f

private fun CacheDrawScope.ridgePainter(colors: ColorScheme): OrnamentPainter {
    val map = CardMap(this, end = false, top = true)
    val pitch = map.len(FIN_PITCH)
    val count = max(0, floor(size.width * RIDGE_SPAN / pitch).toInt())
    val startU = (size.width - count * pitch) / 2f / density
    val fins =
        Path().apply {
            for (k in 0 until count) {
                val u0 = startU + k * FIN_PITCH
                val h = FIN_MIN_HEIGHT + FIN_EXTRA_HEIGHT * sin(PI * (k + 0.5) / count).toFloat()
                // Fins lean away from the centre, swept back like a dragon's.
                val lean = if (k < count / 2f) -2.5f else 2.5f
                val tipU = u0 + FIN_WIDTH / 2f + lean
                with(map) {
                    move(u0, -4f)
                    quad(u0 + 2f, h * 0.5f, tipU, h)
                    quad(u0 + FIN_WIDTH - 2f, h * 0.35f, u0 + FIN_WIDTH, -4f)
                }
                close()
            }
        }
    val fill =
        Brush.verticalGradient(
            listOf(colors.secondary, colors.primary),
            startY = map.y(RIDGE_TOP_REACH),
            endY = map.y(0f),
        )
    return OrnamentPainter { drawPath(fins, fill) }
}

private const val CLAW_OUT_REACH = 14f
private const val CLAW_IN_REACH = 11f
private val ToeCentres = floatArrayOf(20f, 34f, 48f)
private val TalonReach = floatArrayOf(9.5f, 11f, 9.5f)

private fun CacheDrawScope.clawPainter(
    colors: ColorScheme,
    toeColor: Color,
    end: Boolean,
    top: Boolean,
    size: Float,
): OrnamentPainter {
    val map = CardMap(this, end, top, size)
    // The toes as one silhouette, so the outline traces the foot and not each oval.
    val toes =
        ToeCentres.fold(Path()) { foot, c ->
            Path.combine(PathOperation.Union, foot, Path().apply { addOval(map.oval(c, 7.5f, 8f, 6.5f)) })
        }
    val toeScales = Path()
    val talons = Path()
    val gleams = Path()
    ToeCentres.forEachIndexed { index, c ->
        val tip = -TalonReach[index]
        with(map) {
            // Two scale rims across each toe.
            toeScales.move(c - 5f, 9f)
            toeScales.quad(c, 12.5f, c + 5f, 9f)
            toeScales.move(c - 3.5f, 5.5f)
            toeScales.quad(c, 8.5f, c + 3.5f, 5.5f)
            // A hooked talon: from under the toe, over the edge, curling toward the card's centre.
            talons.move(c - 5f, 6f)
            talons.cubic(c - 5.5f, -4f, c - 1f, tip + 0.5f, c + 7f, tip)
            talons.cubic(c + 2f, tip + 3.5f, c + 5f, -3f, c + 5f, 6f)
            talons.close()
            gleams.move(c - 3.8f, 2f)
            gleams.cubic(c - 4.1f, -4f, c - 0.5f, tip + 1.5f, c + 4.5f, tip + 0.8f)
        }
    }
    val talonFill =
        Brush.linearGradient(
            listOf(colors.onSurface, colors.onSurfaceVariant),
            start = map.at(0f, 6f),
            end = map.at(0f, -CLAW_IN_REACH),
        )
    val toeOutline = colors.onSurface.copy(alpha = TOE_OUTLINE_ALPHA)
    val outlineStroke = Stroke(width = map.len(1f))
    val scaleColor = colors.surface.copy(alpha = HORN_RIDGE_ALPHA)
    val thinStroke = Stroke(width = map.len(0.9f), cap = StrokeCap.Round)
    val gleamColor = colors.surface.copy(alpha = GLEAM_ALPHA)
    return OrnamentPainter {
        drawPath(toes, toeColor)
        drawPath(toeScales, scaleColor, style = thinStroke)
        drawPath(toes, toeOutline, style = outlineStroke)
        drawPath(talons, talonFill)
        drawPath(gleams, gleamColor, style = thinStroke)
    }
}

private const val GLEAM_ALPHA = 0.4f
private const val TOE_OUTLINE_ALPHA = 0.45f

private const val WING_SIDE_REACH = 24f
private const val WING_TOP_REACH = 56f
private const val WING_PIVOT_Y = 0f
private const val MEMBRANE_PULL = 0.35f

// The raised wing, in (u, v) with u inward from the side and v outward from the top edge (up).
private const val SHOULDER_U = 20f
private const val SHOULDER_V = -20f
private const val WRIST_U = -12f
private const val WRIST_V = 24f

/** Where the membrane meets the card's top edge, its finger tips, and where it meets the side edge. */
private val WingOutline = floatArrayOf(48f, -2f, 34f, 40f, 6f, 54f, -20f, 36f, -20f, -10f, 2f, -44f)

private fun CacheDrawScope.wingPainter(
    colors: ColorScheme,
    end: Boolean,
): OrnamentPainter {
    val map = CardMap(this, end, top = true)
    val w = WingOutline
    val points = w.size / 2
    val membrane =
        Path().apply {
            with(map) {
                move(w[0], w[1])
                for (k in 1 until points) {
                    val au = w[2 * k - 2]
                    val av = w[2 * k - 1]
                    val bu = w[2 * k]
                    val bv = w[2 * k + 1]
                    // Scalloped trailing edge: each panel between two fingers sags toward the wrist.
                    val cu = (au + bu) / 2f + (WRIST_U - (au + bu) / 2f) * MEMBRANE_PULL
                    val cv = (av + bv) / 2f + (WRIST_V - (av + bv) / 2f) * MEMBRANE_PULL
                    quad(cu, cv, bu, bv)
                }
            }
            close()
        }
    val bones =
        Path().apply {
            with(map) {
                move(SHOULDER_U, SHOULDER_V)
                quad(-2f, 4f, WRIST_U, WRIST_V)
                // One finger to each tip between the two edge roots.
                for (k in 1 until points - 1) {
                    move(WRIST_U, WRIST_V)
                    line(w[2 * k], w[2 * k + 1])
                }
            }
        }
    val thumb =
        Path().apply {
            with(map) {
                move(WRIST_U + 3f, WRIST_V - 1f)
                cubic(WRIST_U - 1f, WRIST_V + 5f, WRIST_U - 6f, WRIST_V + 8f, WRIST_U - 11f, WRIST_V + 7f)
                cubic(WRIST_U - 7f, WRIST_V + 4f, WRIST_U - 4f, WRIST_V, WRIST_U - 2f, WRIST_V - 4f)
            }
            close()
        }
    val membraneFill =
        Brush.radialGradient(
            listOf(colors.primary, colors.primaryContainer),
            center = map.at(WRIST_U, WRIST_V),
            radius = map.len(WING_TOP_REACH),
        )
    val boneStroke = Stroke(width = map.len(2.2f), cap = StrokeCap.Round)
    return OrnamentPainter {
        drawPath(membrane, membraneFill)
        drawPath(bones, colors.onSurface, style = boneStroke)
        drawPath(thumb, colors.onSurface)
    }
}

private const val GLOW_REACH = 30f
private const val CORNER_GLOW_RADIUS = 34f
private const val GLOW_ALPHA = 0.55f
private const val GLOW_REST = 0.7f
private const val GLOW_SWING = 0.3f
private const val EMBER_PERIOD_MILLIS = 4200
private const val SPARK_SPACING = 34f
private const val SPARK_RISE = 26f
private const val SPARK_RADIUS = 1.9f
private const val SPARK_HALO = 2.6f
private const val SPARK_HALO_ALPHA = 0.3f
private const val SPARK_SWAY = 3f
private const val SPARK_FADE_IN = 5f
private const val TWO_PI = (2 * PI).toFloat()

private fun CacheDrawScope.emberPainter(colors: ColorScheme): OrnamentPainter {
    val map = CardMap(this, end = false, top = true)
    val ember = colors.primary
    val band =
        Brush.verticalGradient(
            listOf(Color.Transparent, ember.copy(alpha = GLOW_ALPHA * 0.6f)),
            startY = map.y(GLOW_REACH * 0.8f),
            endY = map.y(0f),
        )
    val radius = map.len(CORNER_GLOW_RADIUS)
    val startCorner = Offset(0f, 0f)
    val endCorner = Offset(size.width, 0f)
    val glowColors = listOf(ember.copy(alpha = GLOW_ALPHA), Color.Transparent)
    val glowStart = Brush.radialGradient(glowColors, startCorner, radius)
    val glowEnd = Brush.radialGradient(glowColors, endCorner, radius)
    val bandHeight = map.len(GLOW_REACH * 0.8f)
    val count = max(1, (size.width / map.len(SPARK_SPACING)).roundToInt())
    // Fixed pseudo-random layout, so every card's sparks look the same frame to frame.
    val sparkX = FloatArray(count) { k -> size.width * (k + 0.5f + 0.35f * sin(k * 12.9898f)) / count }
    val sparkOffset = FloatArray(count) { k -> (sin(k * 78.233f) * 0.5f + 0.5f) }
    val sparkSpeed = IntArray(count) { k -> 1 + k % 2 }
    val sparkColor = Array(count) { k -> if (k % 3 == 0) colors.secondary else ember }
    val rise = map.len(SPARK_RISE)
    val sway = map.len(SPARK_SWAY)
    val sparkRadius = map.len(SPARK_RADIUS)
    return OrnamentPainter { phase ->
        val pulse = GLOW_REST + GLOW_SWING * sin(TWO_PI * phase)
        drawRect(band, topLeft = Offset(0f, -bandHeight), size = Size(size.width, bandHeight), alpha = pulse)
        drawCircle(glowStart, radius, startCorner, alpha = pulse)
        drawCircle(glowEnd, radius, endCorner, alpha = pulse)
        for (k in 0 until count) {
            val t = (phase * sparkSpeed[k] + sparkOffset[k]) % 1f
            val fade = (1f - t) * (t * SPARK_FADE_IN).coerceAtMost(1f)
            val center = Offset(sparkX[k] + sway * sin(TWO_PI * (t + sparkOffset[k])), -rise * t)
            val r = sparkRadius * (1f - 0.5f * t)
            drawCircle(sparkColor[k], r * SPARK_HALO, center, alpha = fade * SPARK_HALO_ALPHA)
            drawCircle(sparkColor[k], r, center, alpha = fade)
        }
    }
}

private const val SCALE_RADIUS = 7f
private const val LIGHT_SCALE_ALPHA = 0.09f
private const val DARK_SCALE_ALPHA = 0.11f
private const val HEAT_ALPHA = 0.07f
private const val HEAT_DEPTH = 160f
private const val INNER_SCALE = 0.55f

private fun CacheDrawScope.scalesPainter(
    ink: Color,
    scaleAlpha: Float,
    heatAlpha: Float,
): OrnamentPainter {
    val r = SCALE_RADIUS * density
    val tile = max(2, (2 * r).roundToInt())
    val bitmap = ImageBitmap(tile, tile)
    val stroke = Stroke(width = density)
    val inner = Stroke(width = 0.75f * density)
    CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), Size(tile.toFloat(), tile.toFloat())) {
        val step = tile / 2f
        // Rows of scales, each row shifted by half a scale; only the lower rims are drawn, so each row
        // seems to overlap the one below. Neighbouring centres are included so the tile wraps cleanly.
        for (row in -1..2) {
            val shift = if (row % 2 == 0) 0f else step
            for (col in -1..2) {
                val center = Offset(col * tile + shift, row * step)
                val full = Size(tile.toFloat(), tile.toFloat())
                drawArc(ink, 0f, 180f, false, center - Offset(step, step), full, style = stroke)
                val ir = step * INNER_SCALE
                drawArc(ink, 20f, 140f, false, center - Offset(ir, ir), Size(2 * ir, 2 * ir), style = inner)
            }
        }
    }
    val hide = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
    val heat =
        if (heatAlpha > 0f) {
            Brush.verticalGradient(listOf(ink.copy(alpha = heatAlpha), Color.Transparent), endY = HEAT_DEPTH * density)
        } else {
            null
        }
    return OrnamentPainter {
        drawRect(hide, alpha = scaleAlpha)
        if (heat != null) drawRect(heat)
    }
}
