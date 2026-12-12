package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

/*
 * Underdark: the caverns below the world. The cards are slabs of cave rock: fungi sprout from behind
 * them and glow, stalactites hang from their lower edge with a drop of water gathering at a tip, a
 * spider dangles on its thread and cobwebs fill the corners. In the dark, wet basalt lit by foxfire
 * green and amber fungus light, spores drifting up off the caps; in the light, pale limestone furred
 * with moss and spotted with lichen. Uncial headings, like runes cut into a cavern wall.
 */

/** Light scheme: moss and ochre lichen on pale limestone, cave-pool blue-green. */
internal val UnderdarkLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF2F5D1E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFC6EDAE),
        onPrimaryContainer = Color(0xFF0A2100),
        inversePrimary = Color(0xFFA5D68C),
        secondary = Color(0xFF775300),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF5E2B8),
        onSecondaryContainer = Color(0xFF271900),
        tertiary = Color(0xFF1D6170),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBDEAF5),
        onTertiaryContainer = Color(0xFF001F26),
        background = Color(0xFFF1EFE7),
        onBackground = Color(0xFF1B1D18),
        surface = Color(0xFFF1EFE7),
        onSurface = Color(0xFF1B1D18),
        surfaceVariant = Color(0xFFE0E3D4),
        onSurfaceVariant = Color(0xFF454A3E),
        surfaceTint = Color(0xFF2F5D1E),
        inverseSurface = Color(0xFF30322C),
        inverseOnSurface = Color(0xFFF2F1E8),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF74796B),
        outlineVariant = Color(0xFFC5C9B8),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF1EFE7),
        surfaceDim = Color(0xFFD7D5CC),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFEBE9E0),
        surfaceContainer = Color(0xFFE5E3DA),
        surfaceContainerHigh = Color(0xFFDFDDD4),
        surfaceContainerHighest = Color(0xFFDCDAD1),
    )

/** Dark scheme: wet basalt, foxfire green and amber fungus light, glow-worm blue. */
internal val UnderdarkDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF6CE9B6),
        onPrimary = Color(0xFF00382A),
        primaryContainer = Color(0xFF0B5140),
        onPrimaryContainer = Color(0xFF96F8D0),
        inversePrimary = Color(0xFF006C52),
        secondary = Color(0xFFF3B962),
        onSecondary = Color(0xFF432C00),
        secondaryContainer = Color(0xFF553B00),
        onSecondaryContainer = Color(0xFFFFDDAE),
        tertiary = Color(0xFF7CD2EA),
        onTertiary = Color(0xFF003642),
        tertiaryContainer = Color(0xFF00475A),
        onTertiaryContainer = Color(0xFFB4EBFF),
        background = Color(0xFF090F0E),
        onBackground = Color(0xFFDCE7E1),
        surface = Color(0xFF090F0E),
        onSurface = Color(0xFFDCE7E1),
        surfaceVariant = Color(0xFF3B4944),
        onSurfaceVariant = Color(0xFFB9CAC2),
        surfaceTint = Color(0xFF6CE9B6),
        inverseSurface = Color(0xFFDCE7E1),
        inverseOnSurface = Color(0xFF2A3330),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF83948D),
        outlineVariant = Color(0xFF3B4944),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF323D3A),
        surfaceDim = Color(0xFF090F0E),
        surfaceContainerLowest = Color(0xFF050A09),
        surfaceContainerLow = Color(0xFF111917),
        surfaceContainer = Color(0xFF151E1C),
        surfaceContainerHigh = Color(0xFF1E2926),
        surfaceContainerHighest = Color(0xFF293431),
    )

/** Uncial Antiqua headings, a touch smaller: its round letters run wide. */
internal val UnderdarkTypography: Typography =
    headingTypography(UncialAntiquaFamily, FontWeight.Normal, headingScale = UNDERDARK_HEADING_SCALE)

private const val UNDERDARK_HEADING_SCALE = 0.88f

/** Water-worn stone: every corner rounded by a different amount, none of them square. */
internal val UnderdarkShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(topStart = 5.dp, topEnd = 3.dp, bottomEnd = 6.dp, bottomStart = 4.dp),
        small = RoundedCornerShape(topStart = 9.dp, topEnd = 5.dp, bottomEnd = 10.dp, bottomStart = 6.dp),
        medium = RoundedCornerShape(topStart = 14.dp, topEnd = 8.dp, bottomEnd = 16.dp, bottomStart = 9.dp),
        large = RoundedCornerShape(topStart = 20.dp, topEnd = 10.dp, bottomEnd = 22.dp, bottomStart = 12.dp),
        extraLarge = RoundedCornerShape(30.dp),
    )

/**
 * The stat block as a hewn slab of rock: every corner rounded differently and edges that wander by a
 * dp or so, like stone split along its grain. The wobble stays far inside the card's 16dp padding.
 */
internal object HewnStoneShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val d = density.density
        val wob = HEWN_WOBBLE * d
        // Corner radii clockwise from the top-left, mirrored in right-to-left layouts.
        val r = if (layoutDirection == LayoutDirection.Rtl) HewnCornersRtl else HewnCorners
        val maxR = min(w, h) / 2f
        val tl = min(r[0] * d, maxR)
        val tr = min(r[1] * d, maxR)
        val br = min(r[2] * d, maxR)
        val bl = min(r[3] * d, maxR)
        val path =
            Path().apply {
                moveTo(tl, 0f)
                quadraticTo(w * 0.3f, wob, w * 0.52f, wob * 0.35f)
                quadraticTo(w * 0.78f, -wob * 0.4f, w - tr, 0f)
                quadraticTo(w, 0f, w, tr)
                quadraticTo(w - wob, h * 0.42f, w - wob * 0.3f, h * 0.68f)
                quadraticTo(w + wob * 0.2f, h * 0.85f, w, h - br)
                quadraticTo(w, h, w - br, h)
                quadraticTo(w * 0.62f, h - wob, w * 0.4f, h - wob * 0.25f)
                quadraticTo(w * 0.18f, h + wob * 0.3f, bl, h)
                quadraticTo(0f, h, 0f, h - bl)
                quadraticTo(wob * 0.9f, h * 0.55f, wob * 0.2f, h * 0.3f)
                quadraticTo(-wob * 0.2f, h * 0.15f, 0f, tl)
                quadraticTo(0f, 0f, tl, 0f)
                close()
            }
        return Outline.Generic(path)
    }
}

/** How far the edges of [HewnStoneShape] wander, in dp. */
private const val HEWN_WOBBLE = 1.6f

/** Corner radii of [HewnStoneShape] in dp, clockwise from the top-left (top-right first when mirrored). */
private val HewnCorners = floatArrayOf(18f, 7f, 15f, 9f)
private val HewnCornersRtl = floatArrayOf(7f, 18f, 9f, 15f)

/**
 * The stat block is a slab of the cavern: a glowing fungus grove rising behind its top-start corner,
 * a small one at the other end, stalactites dripping under it, a spider on its thread, a cobweb and
 * rock texture. Foxfire green (moss green in the light) frame, rules and labels. Each kind of card has
 * its own life: bracket fungi climb the dice roll, insets gather webs and moss, browse groups hang
 * stalactites over the next group.
 */
internal fun underdarkDecor(colors: ColorScheme): FiveeDecor {
    val dark = colors.surface.luminance() < UNDERDARK_DARK_LUMINANCE
    val rock = UnderdarkOrnaments.rock(colors, dark)
    return FiveeDecor(
        headerShape = HewnStoneShape,
        headerContainer = colors.surfaceContainer,
        headerFrame = if (dark) colors.primary.copy(alpha = HEADER_FRAME_DARK_ALPHA) else colors.primary,
        headerRule = colors.primary.copy(alpha = HEADER_RULE_ALPHA),
        headerLabel = colors.primary,
        cards =
            CardDecorations(
                header =
                    CardDecoration(
                        ornaments =
                            listOf(
                                UnderdarkOrnaments.stalactites(colors, dark, drip = true),
                                UnderdarkOrnaments.spider(colors, dark),
                                UnderdarkOrnaments.mossLedge(colors, dark),
                                UnderdarkOrnaments.fungusGrove(
                                    colors,
                                    dark,
                                    UnderdarkOrnaments.Grove.Tall,
                                    end = false,
                                ),
                                UnderdarkOrnaments.fungusGrove(
                                    colors,
                                    dark,
                                    UnderdarkOrnaments.Grove.Small,
                                    end = true,
                                ),
                                UnderdarkOrnaments.cobweb(colors, dark, end = true, top = true),
                            ),
                        texture = rock,
                    ),
                inset =
                    CardDecoration(
                        ornaments =
                            listOf(
                                UnderdarkOrnaments.fungusGrove(
                                    colors,
                                    dark,
                                    UnderdarkOrnaments.Grove.Sprouts,
                                    end = true,
                                ),
                                UnderdarkOrnaments.moss(colors, dark),
                                UnderdarkOrnaments.cobweb(colors, dark, end = false, top = true, size = SMALL),
                            ),
                        texture = rock,
                    ),
                floating =
                    CardDecoration(
                        ornaments =
                            listOf(
                                UnderdarkOrnaments.brackets(colors, dark, end = false),
                                UnderdarkOrnaments.brackets(colors, dark, end = true),
                                UnderdarkOrnaments.fungusGrove(
                                    colors,
                                    dark,
                                    UnderdarkOrnaments.Grove.Small,
                                    end = true,
                                ),
                                UnderdarkOrnaments.cobweb(colors, dark, end = false, top = false),
                            ),
                        texture = rock,
                    ),
                group =
                    CardDecoration(
                        ornaments =
                            listOf(
                                UnderdarkOrnaments.stalactites(colors, dark, drip = false, size = SMALL),
                                UnderdarkOrnaments.mossLedge(colors, dark),
                                UnderdarkOrnaments.fungusGrove(
                                    colors,
                                    dark,
                                    UnderdarkOrnaments.Grove.Cluster,
                                    end = false,
                                ),
                                UnderdarkOrnaments.cobweb(colors, dark, end = true, top = true, size = SMALL),
                            ),
                        texture = rock,
                        container = colors.surfaceContainerLow,
                    ),
            ),
    )
}

/** Ornaments on small cards are drawn at this fraction of their full size. */
private const val SMALL = 0.7f
private const val HEADER_FRAME_DARK_ALPHA = 0.7f
private const val HEADER_RULE_ALPHA = 0.55f

/** Below this surface luminance a scheme is dark (also for device colours, which have no flag). */
internal const val UNDERDARK_DARK_LUMINANCE = 0.5f
