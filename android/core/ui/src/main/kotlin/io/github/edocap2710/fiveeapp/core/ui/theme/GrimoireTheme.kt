package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * Grimoire: an arcane spellbook. Violet ink and an arcane teal on pale vellum; in the dark a midnight
 * page with lilac script. A sharp display Garamond for headings, soft leather-bound corners, violet
 * labels and teal rules in the stat block.
 */

/** Light scheme: violet ink on pale vellum, with arcane teal. */
internal val GrimoireLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF5B2D9E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEBDDFF),
        onPrimaryContainer = Color(0xFF21004C),
        inversePrimary = Color(0xFFD3BBFF),
        secondary = Color(0xFF645A70),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEADEF7),
        onSecondaryContainer = Color(0xFF1F182A),
        tertiary = Color(0xFF006A6A),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF9CF1F0),
        onTertiaryContainer = Color(0xFF002020),
        background = Color(0xFFFAF6FB),
        onBackground = Color(0xFF221B2B),
        surface = Color(0xFFFAF6FB),
        onSurface = Color(0xFF221B2B),
        surfaceVariant = Color(0xFFE8DFEE),
        onSurfaceVariant = Color(0xFF4B4256),
        surfaceTint = Color(0xFF5B2D9E),
        inverseSurface = Color(0xFF372F40),
        inverseOnSurface = Color(0xFFF6EEFA),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF7C7287),
        outlineVariant = Color(0xFFCDC2D8),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFAF6FB),
        surfaceDim = Color(0xFFDBD5DF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF4EFF6),
        surfaceContainer = Color(0xFFEEE8F1),
        surfaceContainerHigh = Color(0xFFE8E2EB),
        surfaceContainerHighest = Color(0xFFE2DCE6),
    )

/** Dark scheme: a midnight spellbook, lilac script and a spectral teal glow. */
internal val GrimoireDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFD3BBFF),
        onPrimary = Color(0xFF3B1A75),
        primaryContainer = Color(0xFF52328F),
        onPrimaryContainer = Color(0xFFEBDDFF),
        inversePrimary = Color(0xFF5B2D9E),
        secondary = Color(0xFFCEC2DB),
        onSecondary = Color(0xFF352D40),
        secondaryContainer = Color(0xFF4C4357),
        onSecondaryContainer = Color(0xFFEADEF7),
        tertiary = Color(0xFF5CDBD9),
        onTertiary = Color(0xFF003737),
        tertiaryContainer = Color(0xFF004F50),
        onTertiaryContainer = Color(0xFF9CF1F0),
        background = Color(0xFF110E19),
        onBackground = Color(0xFFE8E0F0),
        surface = Color(0xFF110E19),
        onSurface = Color(0xFFE8E0F0),
        surfaceVariant = Color(0xFF4A4455),
        onSurfaceVariant = Color(0xFFCDC3D8),
        surfaceTint = Color(0xFFD3BBFF),
        inverseSurface = Color(0xFFE8E0F0),
        inverseOnSurface = Color(0xFF332D3D),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF968DA1),
        outlineVariant = Color(0xFF4A4455),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF37323F),
        surfaceDim = Color(0xFF110E19),
        surfaceContainerLowest = Color(0xFF0C0913),
        surfaceContainerLow = Color(0xFF1A1622),
        surfaceContainer = Color(0xFF1E1A27),
        surfaceContainerHigh = Color(0xFF292431),
        surfaceContainerHighest = Color(0xFF342E3C),
    )

/** Cormorant Garamond headings, a touch larger to make up for its small x-height. */
internal val GrimoireTypography: Typography =
    headingTypography(CormorantFamily, FontWeight.SemiBold, headingScale = GRIMOIRE_HEADING_SCALE)

private const val GRIMOIRE_HEADING_SCALE = 1.12f

/** Soft corners, like the worn edges of a leather binding. */
internal val GrimoireShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/** Violet labels and teal rules: the stat block reads like a spell's margin notes. */
internal fun grimoireDecor(colors: ColorScheme): FiveeDecor =
    FiveeDecor(
        headerShape = RoundedCornerShape(18.dp),
        headerContainer = colors.surfaceContainer,
        headerRule = colors.tertiary,
        headerLabel = colors.primary,
    )
