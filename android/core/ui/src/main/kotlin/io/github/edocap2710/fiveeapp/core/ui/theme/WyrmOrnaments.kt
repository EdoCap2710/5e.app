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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The ornaments of the Wyrm theme. The showpiece is one dragon per header card: its head grips the
 * top-start corner, its body weaves along the top edge (over the frame in places, diving behind the
 * card in others) and its tail wraps the top-end corner; see WyrmDragon.kt. The other cards carry its
 * smaller kin: a wyrmling curled on the dice roll, a tail and a talon on the browse groups, a talon on
 * insets, and a hide of scales everywhere.
 *
 * Everything is drawn in "card units" (dp scaled by the ornament's size) from the corner or edge it
 * hangs on, then mapped onto the card, mirrored for the end side and for right-to-left layouts. Colours
 * come from the scheme passed in, so they follow device colours.
 */
internal object WyrmOrnaments {
    /** The header dragon's body where it lies behind the card, and where it passes over the frame. */
    fun dragonBody(
        colors: DragonColors,
        layer: OrnamentLayer,
    ): CardOrnament =
        CardOrnament(
            layer = layer,
            outset = OrnamentOutset(top = DRAGON_TOP_REACH.dp, end = TAIL_END_REACH.dp),
            inwardReach = if (layer == OrnamentLayer.Front) DRAGON_FRONT_REACH.dp else 0.dp,
            pivot = TransformOrigin(0f, 0f),
            popStep = 0,
            builder =
                OrnamentBuilder {
                    val map = WyrmMap(this, end = false, top = true)
                    val spine = headerSpine(map.widthUnits)
                    bodyPainter(spine, map, colors, front = layer == OrnamentLayer.Front, foreleg = true)
                },
        )

    /** The header dragon's head on the top-start corner; in the dark it breathes embers. */
    fun dragonHead(colors: DragonColors): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Front,
            outset = OrnamentOutset(start = DRAGON_START_REACH.dp, top = DRAGON_TOP_REACH.dp),
            inwardReach = DRAGON_FRONT_REACH.dp,
            pivot = TransformOrigin(0f, 0f),
            popStep = 0,
            ambientPeriodMillis = if (colors.dark) BREATH_PERIOD_MILLIS else 0,
            builder = OrnamentBuilder { headPainter(WyrmMap(this, end = false, top = true), colors) },
        )

    /**
     * A wyrmling curled on the top edge from the top-start corner, wing folded, at [WYRMLING] of the
     * header dragon's size: its head and the trough lying over the frame are the [OrnamentLayer.Front]
     * part, the rest lies behind the card.
     */
    fun wyrmling(
        colors: DragonColors,
        layer: OrnamentLayer,
    ): CardOrnament =
        CardOrnament(
            layer = layer,
            outset =
                OrnamentOutset(start = DRAGON_START_REACH.dp * WYRMLING, top = WYRMLING_TOP_REACH.dp * WYRMLING),
            inwardReach = if (layer == OrnamentLayer.Front) DRAGON_FRONT_REACH.dp * WYRMLING else 0.dp,
            pivot = TransformOrigin(0f, 0f),
            popStep = 0,
            ambientPeriodMillis = if (colors.dark && layer == OrnamentLayer.Front) BREATH_PERIOD_MILLIS else 0,
            builder =
                OrnamentBuilder {
                    val map = WyrmMap(this, end = false, top = true, scale = WYRMLING)
                    val spine = wyrmlingSpine(WYRMLING_WAVES)
                    val front = layer == OrnamentLayer.Front
                    val body = bodyPainter(spine, map, colors, front = front, foreleg = true, wing = !front)
                    if (front) {
                        val head = headPainter(map, colors)
                        OrnamentPainter { phase ->
                            with(body) { paint(phase) }
                            with(head) { paint(phase) }
                        }
                    } else {
                        body
                    }
                },
        )

    /**
     * The tail of a dragon resting behind the card: it rises from behind the top edge, crests and wraps
     * the top-end corner, at [size] of the header dragon's.
     */
    fun tail(
        colors: DragonColors,
        layer: OrnamentLayer,
        size: Float,
    ): CardOrnament =
        CardOrnament(
            layer = layer,
            outset = OrnamentOutset(top = TAIL_TOP_REACH.dp * size, end = TAIL_END_REACH.dp * size),
            inwardReach = if (layer == OrnamentLayer.Front) DRAGON_FRONT_REACH.dp * size else 0.dp,
            pivot = TransformOrigin(1f, 0f),
            popStep = 0,
            builder =
                OrnamentBuilder {
                    val map = WyrmMap(this, end = false, top = true, scale = size)
                    val spine = tailSpine(map.widthUnits, min(TAIL_LENGTH, map.widthUnits * TAIL_SHARE))
                    bodyPainter(spine, map, colors, front = layer == OrnamentLayer.Front, foreleg = false)
                },
        )

    /**
     * Three talons gripping a corner from outside, their tips curling onto the card's edge, in the hide
     * colour of the dragon so they read as its feet.
     */
    fun claw(
        colors: DragonColors,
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
            builder = OrnamentBuilder { clawPainter(colors, end, top, size) },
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
}

/** The wyrmling on the dice roll is drawn at this fraction of the header dragon's size. */
internal const val WYRMLING = 0.6f
private const val WYRMLING_WAVES = 1

/** How far the head and horns rise above the top edge, and reach past the start side, in units. */
internal const val DRAGON_TOP_REACH = 48f
internal const val DRAGON_START_REACH = 20f

/** The wyrmling's folded wing rises a little higher than the horns. */
internal const val WYRMLING_TOP_REACH = 52f

/** The deepest any front part of a dragon reaches into the card, in units. */
internal const val DRAGON_FRONT_REACH = 12f

internal const val TAIL_LENGTH = 170f

/** On a narrow card the tail takes at most this share of its width. */
internal const val TAIL_SHARE = 0.6f
internal const val TAIL_TOP_REACH = 20f

/** One breath of the dragon in the dark, in and out. */
private const val BREATH_PERIOD_MILLIS = 3800

/**
 * The colours of a dragon in one scheme: in the light a crimson hide with char spines, bone belly and
 * char horns; in the dark a smouldering ember hide lit along its back, with pale horns and a glowing eye.
 */
internal class DragonColors(
    colors: ColorScheme,
    val dark: Boolean,
) {
    val hide: Color = if (dark) colors.primaryContainer else colors.primary
    val spines: Color = if (dark) colors.primary else colors.onPrimaryContainer
    val rim: Color = if (dark) colors.primary.copy(alpha = 0.8f) else colors.primaryContainer.copy(alpha = 0.5f)
    val belly: Color = if (dark) colors.secondary.copy(alpha = 0.5f) else colors.secondaryContainer
    val plates: Color = hide.copy(alpha = 0.55f)
    val ink: Color = if (dark) colors.surfaceContainerLowest else colors.onSurface
    val horn: Color = if (dark) colors.onSurfaceVariant else colors.onSurface
    val hornTip: Color = if (dark) colors.onSurface else colors.onSurfaceVariant
    val hornRings: Color = if (dark) colors.outline else colors.onSurfaceVariant
    val eye: Color = if (dark) colors.secondary else colors.secondaryContainer
    val maw: Color = if (dark) colors.primary else colors.onPrimaryContainer
    val fangs: Color = if (dark) colors.onSurface else colors.surfaceContainerLowest
    val ember: Color = colors.secondary
    val shadow: Color = Color.Black.copy(alpha = if (dark) 0.45f else 0.2f)
}

/**
 * Maps local ornament coordinates (in dp at [scale]) onto the card: `u` runs from the anchor side inward,
 * `v` from the anchor edge outward (negative values are inside the card).
 */
internal class WyrmMap(
    scope: CacheDrawScope,
    end: Boolean,
    private val top: Boolean,
    scale: Float = 1f,
) {
    private val unit = scope.density * scale
    private val width = scope.size.width
    private val height = scope.size.height

    /** Whether `u` grows to the left on screen, so drawn turns go the other way. */
    val mirrored = end != scope.isRtl

    /** The card's width in units. */
    val widthUnits: Float = width / unit

    fun x(u: Float): Float = if (mirrored) width - u * unit else u * unit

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

private const val CLAW_OUT_REACH = 14f
private const val CLAW_IN_REACH = 11f
private val ToeCentres = floatArrayOf(20f, 34f, 48f)
private val TalonReach = floatArrayOf(9.5f, 11f, 9.5f)

private fun CacheDrawScope.clawPainter(
    colors: DragonColors,
    end: Boolean,
    top: Boolean,
    size: Float,
): OrnamentPainter {
    val map = WyrmMap(this, end, top, size)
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
            listOf(colors.horn, colors.hornTip),
            start = map.at(0f, 6f),
            end = map.at(0f, -CLAW_IN_REACH),
        )
    val outlineStroke = Stroke(width = map.len(1f))
    val scaleColor = colors.rim
    val thinStroke = Stroke(width = map.len(0.9f), cap = StrokeCap.Round)
    val gleamColor = colors.fangs.copy(alpha = GLEAM_ALPHA)
    return OrnamentPainter {
        drawPath(toes, colors.hide)
        drawPath(toeScales, scaleColor, style = thinStroke)
        drawPath(toes, colors.ink, style = outlineStroke)
        drawPath(talons, talonFill)
        drawPath(talons, colors.ink, style = thinStroke)
        drawPath(gleams, gleamColor, style = thinStroke)
    }
}

private const val GLEAM_ALPHA = 0.45f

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
