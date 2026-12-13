package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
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
 * Wyrm, the draconic theme: a dragon wraps every stat block. Its horned head grips the top-start corner,
 * a foreleg clutches the frame, its scaled body weaves along the top edge (over the frame, then diving
 * behind the card) and its tail curls around the top-end corner; talons hold the lower corners. A
 * wyrmling curls on the dice roll, dragons' tails wrap the browse groups, a talon grips each inset, and
 * every card carries a hide of scales. In the light, crimson and char on scorched bone; in the dark,
 * obsidian with an ember-lit dragon whose eye and nostrils glow as it breathes. Verdigris (the old
 * bronze of a hoard) is the cold accent. Gothic, thorn-tipped headings; body text stays plain.
 */

/** Light scheme: crimson and char on scorched bone, molten bronze and verdigris. */
internal val WyrmLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF9E1F0E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDAD2),
        onPrimaryContainer = Color(0xFF3F0600),
        inversePrimary = Color(0xFFFFB4A3),
        secondary = Color(0xFF7F4500),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFDCBF),
        onSecondaryContainer = Color(0xFF2D1600),
        tertiary = Color(0xFF275C50),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFB4EEDD),
        onTertiaryContainer = Color(0xFF00201A),
        background = Color(0xFFF7EFEA),
        onBackground = Color(0xFF22110D),
        surface = Color(0xFFF7EFEA),
        onSurface = Color(0xFF22110D),
        surfaceVariant = Color(0xFFF1DDD5),
        onSurfaceVariant = Color(0xFF5B3A31),
        surfaceTint = Color(0xFF9E1F0E),
        inverseSurface = Color(0xFF3B2B26),
        inverseOnSurface = Color(0xFFFBEDE8),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF8C6B62),
        outlineVariant = Color(0xFFE2C6BD),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF7EFEA),
        surfaceDim = Color(0xFFE2D3CC),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3E8E2),
        surfaceContainer = Color(0xFFEEE1DA),
        surfaceContainerHigh = Color(0xFFEADCD5),
        surfaceContainerHighest = Color(0xFFE7D7CF),
    )

/** Dark scheme: obsidian and smouldering ember, molten gold, cold verdigris. */
internal val WyrmDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFFF8D5C),
        onPrimary = Color(0xFF561D00),
        primaryContainer = Color(0xFF7D2A0C),
        onPrimaryContainer = Color(0xFFFFDBCD),
        inversePrimary = Color(0xFFA3290F),
        secondary = Color(0xFFFFB874),
        onSecondary = Color(0xFF4A2800),
        secondaryContainer = Color(0xFF6B3B00),
        onSecondaryContainer = Color(0xFFFFDCBF),
        tertiary = Color(0xFF86D4C1),
        onTertiary = Color(0xFF00382F),
        tertiaryContainer = Color(0xFF0E5145),
        onTertiaryContainer = Color(0xFFA4F2DD),
        background = Color(0xFF140B09),
        onBackground = Color(0xFFF7E3DB),
        surface = Color(0xFF140B09),
        onSurface = Color(0xFFF7E3DB),
        surfaceVariant = Color(0xFF55372E),
        onSurfaceVariant = Color(0xFFDEC0B5),
        surfaceTint = Color(0xFFFF8D5C),
        inverseSurface = Color(0xFFF7E3DB),
        inverseOnSurface = Color(0xFF3B2B26),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFFA88980),
        outlineVariant = Color(0xFF55372E),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF433029),
        surfaceDim = Color(0xFF140B09),
        surfaceContainerLowest = Color(0xFF0D0605),
        surfaceContainerLow = Color(0xFF1D110E),
        surfaceContainer = Color(0xFF241512),
        surfaceContainerHigh = Color(0xFF2F1D18),
        surfaceContainerHighest = Color(0xFF3B2620),
    )

/** Grenze Gotisch headings, slightly enlarged so the gothic forms open up; plain body text. */
internal val WyrmTypography: Typography =
    headingTypography(GrenzeGotischFamily, FontWeight.SemiBold, headingScale = WYRM_HEADING_SCALE)

private const val WYRM_HEADING_SCALE = 1.08f

/** Blade-cut corners, opposite pairs sharper: scales and shed fangs rather than soft cards. */
internal val WyrmShapes: Shapes =
    Shapes(
        extraSmall = CutCornerShape(topStart = 4.dp, topEnd = 1.dp, bottomEnd = 4.dp, bottomStart = 1.dp),
        small = CutCornerShape(topStart = 7.dp, topEnd = 2.dp, bottomEnd = 7.dp, bottomStart = 2.dp),
        medium = CutCornerShape(topStart = 10.dp, topEnd = 3.dp, bottomEnd = 10.dp, bottomStart = 3.dp),
        large = CutCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 4.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

/**
 * The stat block wears the dragon: head, foreleg, weaving body and tail along its top, hind talons on its
 * lower corners, a hide of scales; crimson (ember in the dark) frame, rules and labels. The breath glow
 * and embers only burn in the dark.
 */
internal fun wyrmDecor(colors: ColorScheme): FiveeDecor {
    val dark = colors.surface.luminance() < DARK_SURFACE_LUMINANCE
    val scales = WyrmOrnaments.scales(colors, dark)
    val dragon = DragonColors(colors, dark)
    return FiveeDecor(
        headerShape = CutCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 6.dp, bottomStart = 6.dp),
        headerContainer = colors.surfaceContainer,
        headerFrame = colors.primary,
        headerRule = colors.primary,
        headerLabel = colors.primary,
        cards =
            CardDecorations(
                header =
                    CardDecoration(
                        ornaments =
                            listOf(
                                WyrmOrnaments.dragonBody(dragon, OrnamentLayer.Behind),
                                WyrmOrnaments.dragonBody(dragon, OrnamentLayer.Front),
                                WyrmOrnaments.dragonHead(dragon),
                                WyrmOrnaments.claw(dragon, end = false, top = false, size = HIND_CLAW),
                                WyrmOrnaments.claw(dragon, end = true, top = false, size = HIND_CLAW),
                            ),
                        texture = scales,
                    ),
                inset =
                    CardDecoration(
                        ornaments = listOf(WyrmOrnaments.claw(dragon, end = true, top = true, size = SMALL)),
                        texture = scales,
                    ),
                floating =
                    CardDecoration(
                        ornaments =
                            listOf(
                                WyrmOrnaments.wyrmling(dragon, OrnamentLayer.Behind),
                                WyrmOrnaments.wyrmling(dragon, OrnamentLayer.Front),
                            ),
                        texture = scales,
                    ),
                group =
                    CardDecoration(
                        ornaments =
                            listOf(
                                WyrmOrnaments.tail(dragon, OrnamentLayer.Behind, size = GROUP_TAIL),
                                WyrmOrnaments.tail(dragon, OrnamentLayer.Front, size = GROUP_TAIL),
                                WyrmOrnaments.claw(dragon, end = false, top = false, size = SMALL),
                            ),
                        texture = scales,
                        container = colors.surfaceContainerLow,
                    ),
            ),
    )
}

/** Ornaments on small cards (insets, browse groups) are drawn at this fraction of their full size. */
private const val SMALL = 0.6f

/** The header's hind talons, a little smaller than a full claw so the dragon's head leads. */
private const val HIND_CLAW = 0.8f

/** The tails on browse groups, at this fraction of the header dragon's. */
private const val GROUP_TAIL = 0.75f

/** Below this surface luminance a scheme is dark (also for device colours, which have no flag). */
private const val DARK_SURFACE_LUMINANCE = 0.5f
