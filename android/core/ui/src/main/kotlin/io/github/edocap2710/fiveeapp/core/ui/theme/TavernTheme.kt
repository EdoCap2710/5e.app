package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * Tavern Board: the quest board by the tavern door. Every card is a notice on torn paper, pinned to a
 * wooden board with brass tacks and iron nails and leaning a little, each its own way; the stat block
 * hangs from a peg on a rope and carries a wax seal. By day the paper is sun-bleached and the oak is pale;
 * at night the board is dark walnut lit by a guttering candle. Ink blue for the quill, brass, bottle-green
 * sealing wax. Headings are lettered by hand with a broad pen; body text stays plain.
 */

/** Light scheme: quill ink on sun-bleached paper over a limewashed wall, brass and bottle-green wax. */
internal val TavernLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF2B4C77),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD5E3F8),
        onPrimaryContainer = Color(0xFF0B1F3D),
        inversePrimary = Color(0xFFA9C7F2),
        secondary = Color(0xFF6A561B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF3E4B4),
        onSecondaryContainer = Color(0xFF241A00),
        tertiary = Color(0xFF2B6649),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFC3EBD2),
        onTertiaryContainer = Color(0xFF002112),
        background = Color(0xFFEBE2D2),
        onBackground = Color(0xFF261C12),
        surface = Color(0xFFEBE2D2),
        onSurface = Color(0xFF261C12),
        surfaceVariant = Color(0xFFE6D3B6),
        onSurfaceVariant = Color(0xFF5B4027),
        surfaceTint = Color(0xFF2B4C77),
        inverseSurface = Color(0xFF3A2F24),
        inverseOnSurface = Color(0xFFF8EFE2),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        outline = Color(0xFF7E6C56),
        outlineVariant = Color(0xFFD2C2A8),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF4ECDF),
        surfaceDim = Color(0xFFDDD2C0),
        surfaceContainerLowest = Color(0xFFFFFCF5),
        surfaceContainerLow = Color(0xFFF6EFE2),
        surfaceContainer = Color(0xFFFAF5EA),
        surfaceContainerHigh = Color(0xFFF3ECDE),
        surfaceContainerHighest = Color(0xFFEDE4D3),
    )

/** Dark scheme: candle-lit paper on soot-dark walnut, pale ink blue, brass and green wax catching the light. */
internal val TavernDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFA9C7F2),
        onPrimary = Color(0xFF0E2D52),
        primaryContainer = Color(0xFF29476E),
        onPrimaryContainer = Color(0xFFD5E3F8),
        inversePrimary = Color(0xFF2B4C77),
        secondary = Color(0xFFE2C77E),
        onSecondary = Color(0xFF3A2F00),
        secondaryContainer = Color(0xFF4D3B20),
        onSecondaryContainer = Color(0xFFF6E5B4),
        tertiary = Color(0xFF93D5B0),
        onTertiary = Color(0xFF00391F),
        tertiaryContainer = Color(0xFF1D4F37),
        onTertiaryContainer = Color(0xFFB4F1CC),
        background = Color(0xFF15100B),
        onBackground = Color(0xFFF1E6D4),
        surface = Color(0xFF15100B),
        onSurface = Color(0xFFF1E6D4),
        surfaceVariant = Color(0xFF4A3724),
        onSurfaceVariant = Color(0xFFD8C7AF),
        surfaceTint = Color(0xFFA9C7F2),
        inverseSurface = Color(0xFFF1E6D4),
        inverseOnSurface = Color(0xFF3A2F24),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        errorContainer = Color(0xFF8C1D18),
        onErrorContainer = Color(0xFFF9DEDC),
        outline = Color(0xFF9F8D76),
        outlineVariant = Color(0xFF4A3D2E),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF3D3226),
        surfaceDim = Color(0xFF15100B),
        surfaceContainerLowest = Color(0xFF0F0B07),
        surfaceContainerLow = Color(0xFF261D14),
        surfaceContainer = Color(0xFF30261B),
        surfaceContainerHigh = Color(0xFF3A2F22),
        surfaceContainerHighest = Color(0xFF45392B),
    )

/** Almendra headings, lettered with a broad pen like a notice written at the bar; plain body text. */
internal val TavernTypography: Typography = headingTypography(AlmendraFamily, FontWeight.Bold)

/** Paper cut with a knife: nearly square corners, softened only on the big sheets. */
internal val TavernShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(3.dp),
        medium = RoundedCornerShape(4.dp),
        large = RoundedCornerShape(5.dp),
        extraLarge = RoundedCornerShape(20.dp),
    )

/**
 * Every card is a notice on the board: the stat block hangs from a peg by a rope, a broad oak (walnut at
 * night) backing behind it, brass tacks in its top corners and a wax seal on its last corner; browse
 * groups and the dice roll are nailed to boards of their own; insets are slips held by one tack. All of
 * them lean a little, cast a shadow on the wood and have deckled edges. The candle burns only at night.
 */
internal fun tavernDecor(colors: ColorScheme): FiveeDecor {
    val dark = colors.surface.luminance() < DARK_SURFACE_LUMINANCE
    val paper = TavernOrnaments.paper(colors, dark)
    val headerShape = TornPaperShape(tornCorner = TornPaperShape.Corner.BottomStart)
    val slipShape = TornPaperShape(tornCorner = TornPaperShape.Corner.None)
    val noticeShape = TornPaperShape(tornCorner = TornPaperShape.Corner.BottomEnd)
    val candle = if (dark) listOf(TavernOrnaments.candle(colors)) else emptyList()
    return FiveeDecor(
        headerShape = headerShape,
        headerContainer = colors.surfaceContainer,
        headerRule = colors.secondary,
        headerLabel = colors.primary,
        cards =
            CardDecorations(
                header =
                    CardDecoration(
                        ornaments =
                            listOf(
                                TavernOrnaments.board(colors, dark, HEADER_BOARD_MARGIN, nails = false),
                                TavernOrnaments.hangingRope(colors, dark, HEADER_BOARD_MARGIN),
                            ) + candle +
                                listOf(
                                    TavernOrnaments.shadow(headerShape, dark),
                                    TavernOrnaments.tack(colors, dark, TavernOrnaments.Pin.TopStart),
                                    TavernOrnaments.tack(colors, dark, TavernOrnaments.Pin.TopEnd),
                                    TavernOrnaments.seal(colors, dark),
                                ),
                        texture = paper,
                        tilt = CardTilt(maxDegrees = HEADER_TILT_DEGREES, maxCornerShift = HeaderCornerShift),
                    ),
                inset =
                    CardDecoration(
                        ornaments =
                            listOf(
                                TavernOrnaments.shadow(slipShape, dark),
                                TavernOrnaments.tack(colors, dark, TavernOrnaments.Pin.TopCenter),
                            ),
                        texture = paper,
                        tilt = CardTilt(maxDegrees = SLIP_TILT_DEGREES, maxCornerShift = SlipCornerShift),
                        shape = slipShape,
                    ),
                floating =
                    CardDecoration(
                        ornaments =
                            listOf(
                                TavernOrnaments.board(colors, dark, SMALL_BOARD_MARGIN, nails = true),
                                TavernOrnaments.shadow(noticeShape, dark),
                                TavernOrnaments.nail(colors, dark, TavernOrnaments.Pin.TopStart),
                                TavernOrnaments.nail(colors, dark, TavernOrnaments.Pin.TopEnd),
                            ),
                        texture = paper,
                        tilt = CardTilt(maxDegrees = NOTICE_TILT_DEGREES),
                        shape = noticeShape,
                    ),
                group =
                    CardDecoration(
                        ornaments =
                            listOf(
                                TavernOrnaments.board(colors, dark, SMALL_BOARD_MARGIN, nails = true),
                                TavernOrnaments.shadow(noticeShape, dark),
                                TavernOrnaments.nail(colors, dark, TavernOrnaments.Pin.TopStart),
                                TavernOrnaments.nail(colors, dark, TavernOrnaments.Pin.TopEnd),
                            ),
                        texture = paper,
                        container = colors.surfaceContainer,
                        tilt = CardTilt(maxDegrees = NOTICE_TILT_DEGREES),
                        shape = noticeShape,
                    ),
            ),
    )
}

/** Wood showing around the stat block, and around the smaller notices. */
private const val HEADER_BOARD_MARGIN = 14f
private const val SMALL_BOARD_MARGIN = 10f

/** The stat block is long: it barely leans. Notices lean the most; slips in running text less. */
private const val HEADER_TILT_DEGREES = 0.8f
private val HeaderCornerShift = 3.dp
private const val NOTICE_TILT_DEGREES = 1.3f
private const val SLIP_TILT_DEGREES = 0.9f
private val SlipCornerShift = 3.dp

/** Below this surface luminance a scheme is dark (also for device colours, which have no flag). */
private const val DARK_SURFACE_LUMINANCE = 0.5f
