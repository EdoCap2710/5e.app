package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The ornaments of the Tavern Board theme. Lengths are in dp, converted with the card's density in the
 * builders; x is measured from the start edge and mirrored in right-to-left layouts. Colours come from the
 * scheme passed in, so they follow device colours: wood from the variant surfaces, brass from secondary,
 * sealing wax from tertiary, iron from the outline and text colours.
 */
internal object TavernOrnaments {
    /** Where a tack or nail goes through the paper. */
    enum class Pin { TopStart, TopCenter, TopEnd }

    /**
     * A board of planks showing [margin] dp around the card, with grain, knots and bevelled edges, and
     * with [nails] at its corners. It is what the card hangs on, so it does not lean with it.
     */
    fun board(
        colors: ColorScheme,
        dark: Boolean,
        margin: Float,
        nails: Boolean,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset.symmetric(margin.dp, margin.dp),
            tilted = false,
            builder = OrnamentBuilder { boardPainter(colors, dark, margin, nails) },
        )

    /** A rope from two eye screws in the top of the board, over an iron peg above its middle. */
    fun hangingRope(
        colors: ColorScheme,
        dark: Boolean,
        margin: Float,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(top = (margin + ROPE_RISE + PEG_RADIUS + ROPE_WIDTH).dp),
            pivot = TransformOrigin(0.5f, 0f),
            tilted = false,
            builder = OrnamentBuilder { ropePainter(colors, dark, margin) },
        )

    /**
     * A candle stub in an iron dish on the top of the board (whose [margin] is given), guttering: its flame
     * sways and its light flickers over the wood. For dark schemes: by day it is not lit.
     */
    fun candle(
        colors: ColorScheme,
        margin: Float = 14f,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(top = (margin + CANDLE_HEIGHT + FLAME_HEIGHT + 2f).dp),
            pivot = TransformOrigin(0f, 0f),
            ambientPeriodMillis = FLICKER_PERIOD_MILLIS,
            tilted = false,
            builder = OrnamentBuilder { candlePainter(colors, margin) },
        )

    /** The shadow a sheet of [shape] casts on the board: a dark rim all round, deeper below. */
    fun shadow(
        shape: Shape,
        dark: Boolean,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(start = 1.dp, top = 1.dp, end = 1.dp, bottom = SHADOW_DROP.dp),
            builder = OrnamentBuilder { shadowPainter(shape, dark) },
        )

    /** A domed brass tack pushed through the paper, which puckers around it. */
    fun tack(
        colors: ColorScheme,
        dark: Boolean,
        pin: Pin,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Front,
            inwardReach = CardOrnament.MaxInwardReach,
            pivot = pivotOf(pin),
            builder = OrnamentBuilder { tackPainter(colors, dark, pin) },
        )

    /** A hand-forged iron nail with a hammered square head and a touch of rust. */
    fun nail(
        colors: ColorScheme,
        dark: Boolean,
        pin: Pin,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Front,
            inwardReach = CardOrnament.MaxInwardReach,
            pivot = pivotOf(pin),
            builder = OrnamentBuilder { nailPainter(colors, dark, pin) },
        )

    /**
     * A blob of sealing wax pressed over the bottom-end corner, stamped with a rosette, two ends of twine
     * hanging from under it.
     */
    fun seal(
        colors: ColorScheme,
        dark: Boolean,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Front,
            outset =
                OrnamentOutset(
                    end = (CardOrnament.MaxInwardReach.value - 2f * SEAL_CORNER_INSET).dp,
                    bottom =
                        (
                            TWINE_DROP -
                                SEAL_CORNER_INSET
                        ).dp,
                ),
            inwardReach = CardOrnament.MaxInwardReach,
            pivot = TransformOrigin(1f, 1f),
            builder = OrnamentBuilder { sealPainter(colors, dark) },
        )

    /**
     * Laid paper with fibres and specks, its edges browned (by sun in the light, by smoke at night) and, at
     * night, warmed by the candle from the top.
     */
    fun paper(
        colors: ColorScheme,
        dark: Boolean,
    ): CardTexture {
        val edge = colors.secondary
        val edgeAlpha = if (dark) DARK_EDGE_ALPHA else LIGHT_EDGE_ALPHA
        val fibre = colors.onSurfaceVariant
        val fibreAlpha = if (dark) DARK_FIBRE_ALPHA else LIGHT_FIBRE_ALPHA
        return CardTexture(
            ink = edge.copy(alpha = edgeAlpha + fibreAlpha),
            builder = OrnamentBuilder { paperPainter(edge, edgeAlpha, fibre, fibreAlpha) },
        )
    }

    private fun pivotOf(pin: Pin): TransformOrigin =
        when (pin) {
            Pin.TopStart -> TransformOrigin(0f, 0f)
            Pin.TopCenter -> TransformOrigin(0.5f, 0f)
            Pin.TopEnd -> TransformOrigin(1f, 0f)
        }
}

/** The centre of a pin's head on a card of the scope's size. */
private fun CacheDrawScope.pinCentre(pin: TavernOrnaments.Pin): Offset {
    val inset = PIN_INSET * density
    val startX = if (isRtl) size.width - inset else inset
    val endX = if (isRtl) inset else size.width - inset
    val x =
        when (pin) {
            TavernOrnaments.Pin.TopStart -> startX
            TavernOrnaments.Pin.TopCenter -> size.width / 2f
            TavernOrnaments.Pin.TopEnd -> endX
        }
    return Offset(x, inset)
}

/** From the start edge, mirrored in right-to-left layouts. */
private fun CacheDrawScope.fromStart(x: Float): Float = if (isRtl) size.width - x else x

// The pins sit this far inside both edges; with their puckers they stay within MaxInwardReach.
private const val PIN_INSET = 6.5f

// ---------------------------------------------------------------------------------------------------------
// Board

private const val PLANK_HEIGHT = 84f
private const val GRAIN_PER_PLANK = 7
private const val GRAIN_STEP = 6f
private const val GRAIN_AMPLITUDE = 1.6f
private const val BOARD_CORNER = 3f
private const val SEAM_WIDTH = 1.3f
private const val BOARD_NAIL_RADIUS = 2.1f
private const val KNOT_RX = 4.5f
private const val KNOT_RY = 2f

private class BoardColors(
    val wood: Color,
    val grainDark: Color,
    val grainLight: Color,
    val seam: Color,
    val bevelLight: Color,
    val bevelDark: Color,
)

private fun boardColors(
    colors: ColorScheme,
    dark: Boolean,
): BoardColors =
    if (dark) {
        BoardColors(
            wood = lerp(colors.surface, colors.surfaceVariant, DARK_WOOD_MIX),
            grainDark = Color.Black.copy(alpha = 0.45f),
            grainLight = lerp(colors.surfaceVariant, colors.secondary, 0.25f).copy(alpha = 0.75f),
            seam = Color.Black.copy(alpha = 0.7f),
            bevelLight = colors.onSurfaceVariant.copy(alpha = 0.16f),
            bevelDark = Color.Black.copy(alpha = 0.6f),
        )
    } else {
        BoardColors(
            wood = lerp(colors.onSurfaceVariant, colors.secondaryContainer, LIGHT_WOOD_MIX),
            grainDark = colors.onSurfaceVariant.copy(alpha = 0.55f),
            grainLight = colors.surfaceContainerLowest.copy(alpha = 0.22f),
            seam = colors.onSurface.copy(alpha = 0.6f),
            bevelLight = colors.surfaceContainerLowest.copy(alpha = 0.4f),
            bevelDark = colors.onSurface.copy(alpha = 0.5f),
        )
    }

private const val DARK_WOOD_MIX = 0.3f
private const val LIGHT_WOOD_MIX = 0.35f

private fun CacheDrawScope.boardPainter(
    colors: ColorScheme,
    dark: Boolean,
    margin: Float,
    nails: Boolean,
): OrnamentPainter {
    val d = density
    val m = margin * d
    val board = Rect(-m, -m, size.width + m, size.height + m)
    val palette = boardColors(colors, dark)
    // Wide planks laid across, so the side margins show a seam every plank, not a ladder of them.
    val plank = PLANK_HEIGHT * d
    val planks = max(1, (board.height / plank).roundToInt())
    val pitch = board.height / planks
    val seams = Path()
    val seamLights = Path()
    for (k in 1 until planks) {
        val y = board.top + k * pitch
        seams.moveTo(board.left, y)
        seams.lineTo(board.right, y)
        seamLights.moveTo(board.left, y + SEAM_WIDTH * d)
        seamLights.lineTo(board.right, y + SEAM_WIDTH * d)
    }
    // Grain is laid only where the wood shows: whole lengths along the top and bottom margins, short runs
    // in the side margins, so a tall board costs little to draw.
    val darkGrain = Path()
    val lightGrain = Path()
    val step = GRAIN_STEP * d
    for (k in 0 until planks) {
        val top = board.top + k * pitch
        for (g in 0 until GRAIN_PER_PLANK) {
            val salt = k * GRAIN_PER_PLANK + g
            val y0 = top + pitch * (g + 0.4f + noise(salt, 3) * 0.6f) / (GRAIN_PER_PLANK + 0.4f)
            val wave = (50f + 70f * noise(salt, 5)) * d
            val phase = noise(salt, 7) * 2f * PI.toFloat()
            val amplitude = GRAIN_AMPLITUDE * d * (0.4f + noise(salt, 11))
            val target = if (noise(salt, 9) < 0.6f) darkGrain else lightGrain
            val shows = y0 - amplitude < 0f || y0 + amplitude > size.height

            fun runGrain(
                from: Float,
                to: Float,
            ) {
                var x = from
                target.moveTo(x, y0 + amplitude * sin(x / wave + phase))
                while (x < to) {
                    x = minOf(x + step, to)
                    target.lineTo(x, y0 + amplitude * sin(x / wave + phase))
                }
            }
            if (shows) {
                runGrain(board.left, board.right)
            } else {
                runGrain(board.left, 2f * d)
                runGrain(size.width - 2f * d, board.right)
            }
        }
    }
    val knots = Path()
    val knotRings = Path()
    val knotSpots =
        listOf(
            Offset(size.width * 0.31f, -m * 0.5f),
            Offset(size.width * 0.77f, size.height + m * 0.5f),
        )
    knotSpots.forEach { c ->
        val rx = KNOT_RX * d
        val ry = KNOT_RY * d
        knots.addOval(Rect(c.x - rx, c.y - ry, c.x + rx, c.y + ry))
        knotRings.addOval(Rect(c.x - rx * 1.5f, c.y - ry * 1.6f, c.x + rx * 1.5f, c.y + ry * 1.6f))
        knotRings.addOval(Rect(c.x - rx * 2f, c.y - ry * 2.2f, c.x + rx * 2f, c.y + ry * 2.2f))
    }
    val outline = Path().apply { addRoundRect(RoundRect(board, CornerRadius(BOARD_CORNER * d))) }
    val sunOrShade =
        if (dark) {
            Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)),
                startY = board.top,
                endY = board.bottom,
            )
        } else {
            Brush.linearGradient(
                listOf(colors.surfaceContainerLowest.copy(alpha = 0.28f), Color.Transparent),
                start = Offset(fromStart(board.left), board.top),
                end = Offset(fromStart(board.left + board.width * 0.6f), board.top + board.width * 0.5f),
            )
        }
    val nailSpots =
        if (nails) {
            listOf(
                Offset(board.left + m / 2f, board.top + m / 2f),
                Offset(board.right - m / 2f, board.top + m / 2f),
                Offset(board.left + m / 2f, board.bottom - m / 2f),
                Offset(board.right - m / 2f, board.bottom - m / 2f),
            )
        } else {
            listOf(
                Offset(board.left + m / 2f, board.bottom - m / 2f),
                Offset(board.right - m / 2f, board.bottom - m / 2f),
            )
        }
    val iron = ironColors(colors, dark)
    val nailRadius = BOARD_NAIL_RADIUS * d
    val seamStroke = Stroke(width = SEAM_WIDTH * d)
    val thin = Stroke(width = 0.6f * d)
    val grainStroke = Stroke(width = 0.8f * d, cap = StrokeCap.Round)
    val bevel = Stroke(width = 1.2f * d)
    val bevelStart = Offset(board.left + BOARD_CORNER * d, board.top + 1.2f * d)
    val bevelEnd = Offset(board.right - BOARD_CORNER * d, board.top + 1.2f * d)
    return OrnamentPainter {
        drawPath(outline, palette.wood)
        drawPath(darkGrain, palette.grainDark, style = grainStroke)
        drawPath(lightGrain, palette.grainLight, style = grainStroke)
        drawPath(knots, palette.grainDark)
        drawPath(knotRings, palette.grainDark, style = thin)
        drawPath(seams, palette.seam, style = seamStroke)
        drawPath(seamLights, palette.bevelLight, style = thin)
        drawPath(outline, sunOrShade)
        // Bevel: lit along the top edge, a dark line all round.
        drawLine(palette.bevelLight, bevelStart, bevelEnd, strokeWidth = bevel.width)
        drawPath(outline, palette.bevelDark, style = bevel)
        nailSpots.forEach { drawIronHead(it, nailRadius, iron) }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Iron

private class IronColors(
    val body: Color,
    val light: Color,
    val dark: Color,
    val rust: Color,
)

private fun ironColors(
    colors: ColorScheme,
    dark: Boolean,
): IronColors =
    if (dark) {
        IronColors(
            body = lerp(colors.surface, colors.outline, 0.45f),
            light = colors.outline,
            dark = Color.Black,
            rust = lerp(colors.secondaryContainer, colors.error, 0.25f),
        )
    } else {
        IronColors(
            body = lerp(colors.onSurface, colors.outline, 0.3f),
            light = colors.outline,
            dark = colors.onSurface,
            rust = lerp(colors.secondary, colors.error, 0.3f),
        )
    }

/** A round iron nail head with a highlight; draws only, allocates nothing. */
private fun DrawScope.drawIronHead(
    centre: Offset,
    radius: Float,
    iron: IronColors,
) {
    drawCircle(Color.Black.copy(alpha = 0.4f), radius, centre + Offset(radius * 0.25f, radius * 0.45f))
    drawCircle(iron.body, radius, centre)
    drawCircle(iron.light, radius * 0.45f, centre - Offset(radius * 0.3f, radius * 0.3f), alpha = 0.7f)
}

// ---------------------------------------------------------------------------------------------------------
// Rope

private const val ROPE_RISE = 22f
private const val ROPE_WIDTH = 3f
private const val ROPE_EYE_INSET = 34f
private const val PEG_RADIUS = 3f
private const val EYE_RADIUS = 2.6f
private const val TWIST_PITCH = 2.6f

private fun ropeColors(
    colors: ColorScheme,
    dark: Boolean,
): Pair<Color, Color> =
    if (dark) {
        lerp(colors.secondary, colors.surfaceVariant, 0.45f) to Color.Black.copy(alpha = 0.5f)
    } else {
        lerp(colors.secondaryContainer, colors.onSurfaceVariant, 0.4f) to colors.onSurfaceVariant.copy(alpha = 0.7f)
    }

/** Adds a twisted-rope look to a straight run: short slanted ticks every [TWIST_PITCH] dp. */
private fun addTwists(
    ticks: Path,
    from: Offset,
    to: Offset,
    width: Float,
    pitch: Float,
) {
    val delta = to - from
    val length = delta.getDistance()
    if (length <= 0f) return
    val ux = delta.x / length
    val uy = delta.y / length
    val nx = -uy
    val ny = ux
    var t = pitch / 2f
    while (t < length) {
        val c = from + Offset(ux * t, uy * t)
        val half = width / 2f
        // Slanted across the strand, like the lay of a three-strand rope.
        ticks.moveTo(c.x - nx * half - ux * half * 0.8f, c.y - ny * half - uy * half * 0.8f)
        ticks.lineTo(c.x + nx * half + ux * half * 0.8f, c.y + ny * half + uy * half * 0.8f)
        t += pitch
    }
}

private fun CacheDrawScope.ropePainter(
    colors: ColorScheme,
    dark: Boolean,
    margin: Float,
): OrnamentPainter {
    val d = density
    val boardTop = -margin * d
    val peg = Offset(size.width / 2f, boardTop - ROPE_RISE * d)
    val eyeY = boardTop + 1.5f * d
    val eyes = listOf(Offset(ROPE_EYE_INSET * d, eyeY), Offset(size.width - ROPE_EYE_INSET * d, eyeY))
    val wrap = (PEG_RADIUS + ROPE_WIDTH / 2f) * d
    val leftTop = peg + Offset(-wrap, 0f)
    val rightTop = peg + Offset(wrap, 0f)
    val rope =
        Path().apply {
            moveTo(eyes[0].x, eyes[0].y - EYE_RADIUS * d)
            lineTo(leftTop.x, leftTop.y)
            // Over the top of the peg.
            arcTo(Rect(peg.x - wrap, peg.y - wrap, peg.x + wrap, peg.y + wrap), 180f, 180f, false)
            lineTo(eyes[1].x, eyes[1].y - EYE_RADIUS * d)
        }
    val ticks = Path()
    addTwists(ticks, Offset(eyes[0].x, eyes[0].y - EYE_RADIUS * d), leftTop, ROPE_WIDTH * d, TWIST_PITCH * d)
    addTwists(ticks, rightTop, Offset(eyes[1].x, eyes[1].y - EYE_RADIUS * d), ROPE_WIDTH * d, TWIST_PITCH * d)
    val (hemp, twist) = ropeColors(colors, dark)
    val iron = ironColors(colors, dark)
    val ropeStroke = Stroke(width = ROPE_WIDTH * d, cap = StrokeCap.Round)
    val shadowStroke = Stroke(width = ROPE_WIDTH * d * 1.2f, cap = StrokeCap.Round)
    val tickStroke = Stroke(width = 0.7f * d, cap = StrokeCap.Round)
    val eyeStroke = Stroke(width = 1.3f * d)
    val shadowOffset = Offset(0.6f * d, 1.4f * d)
    val pegRadius = PEG_RADIUS * d
    val eyeRadius = EYE_RADIUS * d
    return OrnamentPainter {
        drawIronHead(peg, pegRadius, iron)
        translate(
            shadowOffset.x,
            shadowOffset.y,
        ) { drawPath(rope, Color.Black.copy(alpha = 0.3f), style = shadowStroke) }
        drawPath(rope, hemp, style = ropeStroke)
        drawPath(ticks, twist, style = tickStroke)
        eyes.forEach {
            drawCircle(iron.dark, eyeRadius, it + Offset(0f, 0.5f * d), style = eyeStroke, alpha = 0.5f)
            drawCircle(iron.body, eyeRadius, it, style = eyeStroke)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Candle

private const val CANDLE_HEIGHT = 17f
private const val CANDLE_WIDTH = 9f
private const val CANDLE_X = 12f
private const val FLAME_HEIGHT = 11f
private const val FLAME_WIDTH = 4.6f
private const val GLOW_RADIUS = 110f
private const val FLICKER_PERIOD_MILLIS = 2600
private const val TWO_PI = (2 * PI).toFloat()

private fun CacheDrawScope.candlePainter(
    colors: ColorScheme,
    margin: Float,
): OrnamentPainter {
    val d = density
    val base = Offset(fromStart(CANDLE_X * d), -margin * d)
    val half = CANDLE_WIDTH * d / 2f
    val top = base.y - CANDLE_HEIGHT * d
    val wax = lerp(colors.onSurface, colors.secondary, 0.25f)
    val waxShade = lerp(wax, colors.secondaryContainer, 0.6f)
    val body =
        Path().apply {
            moveTo(base.x - half, base.y)
            lineTo(base.x - half, top + 1.5f * d)
            // A melted, uneven rim.
            quadraticTo(base.x - half * 0.4f, top - 0.6f * d, base.x, top + 1f * d)
            quadraticTo(base.x + half * 0.5f, top + 2f * d, base.x + half, top + 0.4f * d)
            lineTo(base.x + half, base.y)
            close()
        }
    val drips =
        Path().apply {
            // Two runs of wax down the sides, rounded at the end.
            moveTo(base.x - half, top + 1.5f * d)
            quadraticTo(base.x - half - 1.2f * d, top + 5f * d, base.x - half - 0.8f * d, top + 8.5f * d)
            quadraticTo(base.x - half + 0.6f * d, top + 9.5f * d, base.x - half + 0.6f * d, top + 4f * d)
            close()
            moveTo(base.x + half, top + 0.4f * d)
            quadraticTo(base.x + half + 1f * d, top + 3f * d, base.x + half + 0.7f * d, top + 5.5f * d)
            quadraticTo(base.x + half - 0.4f * d, top + 6.5f * d, base.x + half - 0.5f * d, top + 2.5f * d)
            close()
        }
    val dish = Rect(base.x - half * 1.9f, base.y - 1.8f * d, base.x + half * 1.9f, base.y + 1.2f * d)
    val wickTop = Offset(base.x, top - 2f * d)
    val flameBase = Offset(base.x, top - 1f * d)
    val fw = FLAME_WIDTH * d / 2f
    val fh = FLAME_HEIGHT * d
    val flame =
        Path().apply {
            moveTo(flameBase.x, flameBase.y)
            cubicTo(
                flameBase.x - fw * 1.5f,
                flameBase.y - fh * 0.2f,
                flameBase.x - fw * 0.5f,
                flameBase.y - fh * 0.7f,
                flameBase.x,
                flameBase.y - fh,
            )
            cubicTo(
                flameBase.x + fw * 0.5f,
                flameBase.y - fh * 0.7f,
                flameBase.x + fw * 1.5f,
                flameBase.y - fh * 0.2f,
                flameBase.x,
                flameBase.y,
            )
            close()
        }
    val core =
        Path().apply {
            moveTo(flameBase.x, flameBase.y - fh * 0.05f)
            cubicTo(
                flameBase.x - fw * 0.8f,
                flameBase.y - fh * 0.2f,
                flameBase.x - fw * 0.2f,
                flameBase.y - fh * 0.5f,
                flameBase.x,
                flameBase.y - fh * 0.6f,
            )
            cubicTo(
                flameBase.x + fw * 0.2f,
                flameBase.y - fh * 0.5f,
                flameBase.x + fw * 0.8f,
                flameBase.y - fh * 0.2f,
                flameBase.x,
                flameBase.y - fh * 0.05f,
            )
            close()
        }
    val light = colors.secondary
    val flameColor = lerp(colors.secondary, Color.White, 0.15f)
    val coreColor = lerp(colors.secondaryContainer, Color.White, 0.85f)
    val glowCentre = Offset(flameBase.x, flameBase.y - fh * 0.4f)
    val glow =
        Brush.radialGradient(
            listOf(light.copy(alpha = 0.42f), light.copy(alpha = 0.14f), Color.Transparent),
            center = glowCentre,
            radius = GLOW_RADIUS * d,
        )
    val halo = Brush.radialGradient(listOf(light.copy(alpha = 0.55f), Color.Transparent), glowCentre, 9f * d)
    val iron = ironColors(colors, dark = true)
    // The light falls on the board only: its edges are the edges of the glow.
    val clip = Rect(-margin * d, -margin * d, size.width + margin * d, size.height + margin * d)
    val wickStroke = Stroke(width = 0.9f * d, cap = StrokeCap.Round)
    val sway = 0.7f * d
    return OrnamentPainter { phase ->
        // Three harmonics of the period: an irregular flicker that still loops seamlessly.
        val flicker =
            0.82f + 0.1f * sin(TWO_PI * 3f * phase) + 0.05f * sin(TWO_PI * 7f * phase + 1.3f) +
                0.03f * sin(TWO_PI * 13f * phase + 2.1f)
        clipRect(clip.left, clip.top, clip.right, clip.bottom) {
            drawCircle(glow, GLOW_RADIUS * density, glowCentre, alpha = flicker)
        }
        drawOval(iron.body, dish.topLeft, dish.size)
        drawPath(body, wax)
        drawRect(
            waxShade,
            Offset(base.x + half * 0.35f, top + 1.5f * density),
            Size(
                half * 0.65f,
                base.y - top - 1.5f * density,
            ),
            alpha = 0.6f,
        )
        drawPath(drips, wax)
        drawLine(
            iron.dark,
            Offset(base.x, top + 0.5f * density),
            wickTop,
            strokeWidth = wickStroke.width,
            cap = StrokeCap.Round,
        )
        drawCircle(halo, 9f * density, glowCentre, alpha = flicker)
        val lean = sway * sin(TWO_PI * 2f * phase)
        val stretch = 0.92f + 0.12f * (flicker - 0.82f) / 0.18f
        translate(lean, 0f) {
            scale(1f, stretch, pivot = flameBase) {
                drawPath(flame, flameColor)
                drawPath(core, coreColor)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Shadow

private const val SHADOW_DROP = 4f

private fun CacheDrawScope.shadowPainter(
    shape: Shape,
    dark: Boolean,
): OrnamentPainter {
    val d = density
    val sheet = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@shadowPainter)) }
    val rim = Stroke(width = 1.6f * d)
    val near = Color.Black.copy(alpha = if (dark) 0.6f else 0.3f)
    val far = Color.Black.copy(alpha = if (dark) 0.4f else 0.14f)
    return OrnamentPainter {
        translate(0f, 1.2f * d) { drawPath(sheet, near) }
        translate(0.4f * d, 2.8f * d) { drawPath(sheet, far) }
        drawPath(sheet, far, style = rim)
    }
}

// ---------------------------------------------------------------------------------------------------------
// Brass tack

private const val TACK_RADIUS = 4.2f
private const val PUCKER_RADIUS = 5.2f

private fun CacheDrawScope.tackPainter(
    colors: ColorScheme,
    dark: Boolean,
    pin: TavernOrnaments.Pin,
): OrnamentPainter {
    val d = density
    val c = pinCentre(pin)
    val r = TACK_RADIUS * d
    val brassLight = if (dark) colors.onSecondaryContainer else colors.secondaryContainer
    val brass = lerp(colors.secondary, brassLight, if (dark) 0.1f else 0.35f)
    val brassDark = lerp(colors.secondary, Color.Black, 0.45f)
    val dome =
        Brush.radialGradient(
            listOf(brassLight, brass, brassDark),
            center = c - Offset(r * 0.35f, r * 0.4f),
            radius = r * 1.5f,
        )
    // The paper puckers in short arcs around the head.
    val puckers =
        Path().apply {
            val pr = PUCKER_RADIUS * d
            listOf(200f, 290f, 20f, 110f).forEachIndexed { i, start ->
                arcTo(Rect(c.x - pr, c.y - pr, c.x + pr, c.y + pr), start + 10f * i, 38f, true)
            }
        }
    val pucker = (if (dark) Color.Black else colors.onSurfaceVariant).copy(alpha = if (dark) 0.5f else 0.28f)
    val puckerStroke = Stroke(width = 0.7f * d, cap = StrokeCap.Round)
    val rim = Stroke(width = 0.6f * d)
    val shadowAt = c + Offset(0.6f * d, 1.1f * d)
    val gleamAt = c - Offset(r * 0.38f, r * 0.42f)
    return OrnamentPainter {
        drawPath(puckers, pucker, style = puckerStroke)
        drawCircle(Color.Black.copy(alpha = 0.38f), r, shadowAt)
        drawCircle(dome, r, c)
        drawCircle(brassDark, r, c, style = rim)
        drawCircle(Color.White.copy(alpha = 0.75f), r * 0.2f, gleamAt)
    }
}

// ---------------------------------------------------------------------------------------------------------
// Iron nail

private const val NAIL_HALF = 3.7f
private const val NAIL_TURN = 14f

private fun CacheDrawScope.nailPainter(
    colors: ColorScheme,
    dark: Boolean,
    pin: TavernOrnaments.Pin,
): OrnamentPainter {
    val d = density
    val c = pinCentre(pin)
    val half = NAIL_HALF * d
    val iron = ironColors(colors, dark)
    val head = Rect(c.x - half, c.y - half, c.x + half, c.y + half)
    // A hammered pyramid head: four facets meeting a little off centre.
    val apex = c + Offset(-0.4f * d, -0.3f * d)
    val litFacets =
        Path().apply {
            moveTo(head.left, head.top)
            lineTo(head.right, head.top)
            lineTo(apex.x, apex.y)
            close()
            moveTo(head.left, head.top)
            lineTo(head.left, head.bottom)
            lineTo(apex.x, apex.y)
            close()
        }
    val shadeFacets =
        Path().apply {
            moveTo(head.right, head.bottom)
            lineTo(head.left, head.bottom)
            lineTo(apex.x, apex.y)
            close()
        }
    val rust =
        Path().apply {
            addOval(Rect(c.x + 0.8f * d, c.y + 1.2f * d, c.x + 2.2f * d, c.y + 2.3f * d))
            addOval(Rect(c.x - 2.6f * d, c.y - 0.4f * d, c.x - 1.7f * d, c.y + 0.6f * d))
        }
    val shadowAt = Offset(0.7f * d, 1.2f * d)
    val turn = if (pin == TavernOrnaments.Pin.TopEnd) -NAIL_TURN else NAIL_TURN
    val corner = CornerRadius(0.8f * d)
    val edge = Stroke(width = 0.6f * d)
    val dent = (if (dark) Color.Black else colors.onSurfaceVariant).copy(alpha = if (dark) 0.5f else 0.25f)
    val dentRadius = half * 1.55f
    return OrnamentPainter {
        // The dent the hammer left in the paper.
        drawCircle(dent, dentRadius, c, style = edge)
        rotate(turn, pivot = c) {
            translate(
                shadowAt.x,
                shadowAt.y,
            ) { drawRoundRect(Color.Black.copy(alpha = 0.45f), head.topLeft, head.size, corner) }
            drawRoundRect(iron.body, head.topLeft, head.size, corner)
            drawPath(litFacets, iron.light, alpha = 0.45f)
            drawPath(shadeFacets, iron.dark, alpha = 0.35f)
            drawPath(rust, iron.rust, alpha = 0.8f)
            drawRoundRect(iron.dark, head.topLeft, head.size, corner, style = edge, alpha = 0.7f)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Wax seal

private const val SEAL_CORNER_INSET = -2f
private const val SEAL_WOBBLE = 0.08f
private const val SEAL_WOBBLE_MAX = 1f + SEAL_WOBBLE
private const val SEAL_POINTS = 22
private const val TWINE_DROP = 24f
private const val ROSETTE_PETALS = 6

private fun CacheDrawScope.sealPainter(
    colors: ColorScheme,
    dark: Boolean,
): OrnamentPainter {
    val d = density
    val inset = SEAL_CORNER_INSET * d
    val c = Offset(fromStart(size.width - inset), size.height - inset)
    // The seal must reach no deeper than MaxInwardReach: its wobble only ever shrinks it inward.
    val r = (CardOrnament.MaxInwardReach.value - SEAL_CORNER_INSET) * d / SEAL_WOBBLE_MAX
    val blob =
        Path().apply {
            val points =
                List(SEAL_POINTS) { i ->
                    val a = TWO_PI * i / SEAL_POINTS
                    val rr = r * (1f + SEAL_WOBBLE * (noise(i, 91) * 2f - 1f))
                    Offset(c.x + rr * cos(a), c.y + rr * sin(a))
                }
            // A smooth closed curve through the midpoints, the points acting as control points.
            val first = (points.last() + points[0]) / 2f
            moveTo(first.x, first.y)
            points.forEachIndexed { i, p ->
                val next = points[(i + 1) % points.size]
                val mid = (p + next) / 2f
                quadraticTo(p.x, p.y, mid.x, mid.y)
            }
            close()
        }
    val waxBase = if (dark) colors.tertiaryContainer else colors.tertiary
    val waxLight = if (dark) colors.tertiary else lerp(colors.tertiary, colors.tertiaryContainer, 0.45f)
    val waxDark = lerp(waxBase, Color.Black, 0.45f)
    val waxFill =
        Brush.radialGradient(
            listOf(waxLight, waxBase, waxDark),
            center = c - Offset(r * 0.35f, r * 0.4f),
            radius =
                r * 1.6f,
        )
    val ring = r * 0.66f
    val rosette =
        Path().apply {
            val pr = r * 0.17f
            for (i in 0 until ROSETTE_PETALS) {
                val a = TWO_PI * i / ROSETTE_PETALS
                val pc = Offset(c.x + r * 0.3f * cos(a), c.y + r * 0.3f * sin(a))
                addOval(Rect(pc.x - pr, pc.y - pr, pc.x + pr, pc.y + pr))
            }
            addOval(Rect(c.x - r * 0.09f, c.y - r * 0.09f, c.x + r * 0.09f, c.y + r * 0.09f))
        }
    // Two ends of twine from under the seal, hanging off the corner.
    val side = if (isRtl) -1f else 1f
    val twineA =
        Path().apply {
            moveTo(c.x, c.y)
            quadraticTo(
                c.x + side * 3f * d,
                c.y + 12f * d,
                c.x + side * 5.5f * d,
                c.y + (TWINE_DROP - 2f) * d,
            )
        }
    val twineB =
        Path().apply {
            moveTo(c.x, c.y)
            quadraticTo(
                c.x - side * 2f * d,
                c.y + 11f * d,
                c.x - side * 5f * d,
                c.y + (TWINE_DROP - 5f) * d,
            )
        }
    val (hemp, twist) = ropeColors(colors, dark)
    val twineStroke = Stroke(width = 1.8f * d, cap = StrokeCap.Round)
    val twistStroke =
        Stroke(
            width = 1.8f * d,
            cap = StrokeCap.Butt,
            pathEffect =
                PathEffect.dashPathEffect(
                    floatArrayOf(0.6f * d, 1.6f * d),
                ),
        )
    val emboss = Stroke(width = 0.9f * d)
    val sheen = Stroke(width = 1.1f * d, cap = StrokeCap.Round)
    val sheenRect = Rect(c.x - r * 0.78f, c.y - r * 0.78f, c.x + r * 0.78f, c.y + r * 0.78f)
    val down = Offset(0.4f * d, 0.5f * d)
    val shadowAt = Offset(0.7f * d, 1.4f * d)
    return OrnamentPainter {
        drawPath(twineA, hemp, style = twineStroke)
        drawPath(twineB, hemp, style = twineStroke)
        drawPath(twineA, twist, style = twistStroke)
        drawPath(twineB, twist, style = twistStroke)
        translate(shadowAt.x, shadowAt.y) { drawPath(blob, Color.Black.copy(alpha = 0.4f)) }
        drawPath(blob, waxFill)
        // Embossed: a dark edge above-left, a light edge below-right, of the stamped ring and rosette.
        translate(-down.x, -down.y) {
            drawCircle(waxDark, ring, c, style = emboss)
            drawPath(rosette, waxDark, style = emboss)
        }
        translate(down.x, down.y) {
            drawCircle(waxLight, ring, c, style = emboss, alpha = 0.7f)
            drawPath(rosette, waxLight, style = emboss, alpha = 0.7f)
        }
        drawArc(Color.White.copy(alpha = 0.3f), 200f, 60f, false, sheenRect.topLeft, sheenRect.size, style = sheen)
    }
}

// ---------------------------------------------------------------------------------------------------------
// Paper

private const val PAPER_TILE = 88f
private const val FIBRES = 60
private const val SPECKS = 22
private const val LAID_PITCH = 3.2f
private const val EDGE_DEPTH = 22f
private const val LIGHT_EDGE_ALPHA = 0.11f
private const val DARK_EDGE_ALPHA = 0.07f
private const val LIGHT_FIBRE_ALPHA = 0.08f
private const val DARK_FIBRE_ALPHA = 0.08f

private fun CacheDrawScope.paperPainter(
    edge: Color,
    edgeAlpha: Float,
    fibre: Color,
    fibreAlpha: Float,
): OrnamentPainter {
    val d = density
    val tile = max(4, (PAPER_TILE * d).roundToInt())
    val bitmap = ImageBitmap(tile, tile)
    val t = tile.toFloat()
    CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), Size(t, t)) {
        // Laid lines, faint.
        var y = 0f
        while (y < t) {
            drawLine(fibre, Offset(0f, y), Offset(t, y), strokeWidth = 0.5f * d, alpha = 0.25f)
            y += LAID_PITCH * d
        }
        // Fibres: short, mostly level hairs, wrapped so the tile repeats seamlessly.
        for (i in 0 until FIBRES) {
            val x0 = noise(i, 201) * t
            val y0 = noise(i, 203) * t
            val angle = (noise(i, 205) - 0.5f) * 1.6f
            val length = (2.5f + 4f * noise(i, 207)) * d
            val bend = (noise(i, 209) - 0.5f) * 2f * d
            for (dx in listOf(-t, 0f, t)) {
                for (dy in listOf(-t, 0f, t)) {
                    val a = Offset(x0 + dx, y0 + dy)
                    val b = a + Offset(cos(angle) * length, sin(angle) * length)
                    val mid = (a + b) / 2f + Offset(0f, bend)
                    val hair =
                        Path().apply {
                            moveTo(a.x, a.y)
                            quadraticTo(mid.x, mid.y, b.x, b.y)
                        }
                    drawPath(hair, fibre, style = Stroke(width = 0.55f * d, cap = StrokeCap.Round), alpha = 0.8f)
                }
            }
        }
        for (i in 0 until SPECKS) {
            val c = Offset(noise(i, 301) * t, noise(i, 303) * t)
            drawCircle(fibre, (0.4f + 0.6f * noise(i, 305)) * d, c)
        }
    }
    val grain = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
    val depth = EDGE_DEPTH * d
    val shade = edge.copy(alpha = edgeAlpha)
    val clear = edge.copy(alpha = 0f)
    val top = Brush.verticalGradient(listOf(shade, clear), startY = 0f, endY = depth)
    val bottom = Brush.verticalGradient(listOf(clear, shade), startY = size.height - depth, endY = size.height)
    val start = Brush.horizontalGradient(listOf(shade, clear), startX = 0f, endX = depth)
    val end = Brush.horizontalGradient(listOf(clear, shade), startX = size.width - depth, endX = size.width)
    val band = Size(size.width, depth)
    val column = Size(depth, size.height)
    return OrnamentPainter {
        drawRect(grain, alpha = fibreAlpha)
        drawRect(top, size = band)
        drawRect(bottom, topLeft = Offset(0f, size.height - depth), size = band)
        drawRect(start, size = column)
        drawRect(end, topLeft = Offset(size.width - depth, 0f), size = column)
    }
}
