package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * Rulebook, the most minimal theme: a clean printed reference. Black and white with grey steps only
 * (red is kept for errors, where colour carries meaning), the system sans-serif throughout with bold
 * headings, near-square corners, and an unfilled stat block with a hairline frame and ink rules.
 */

/** Light scheme: black ink on white paper, with no colour accent. */
internal val RulebookLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF1C1C1C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE2E2E0),
        onPrimaryContainer = Color(0xFF121212),
        inversePrimary = Color(0xFFE6E6E3),
        secondary = Color(0xFF525250),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE8E8E5),
        onSecondaryContainer = Color(0xFF1A1A1A),
        tertiary = Color(0xFF3A3A38),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFE6E6E3),
        onTertiaryContainer = Color(0xFF1A1A1A),
        background = Color(0xFFFCFCFA),
        onBackground = Color(0xFF121212),
        surface = Color(0xFFFCFCFA),
        onSurface = Color(0xFF121212),
        surfaceVariant = Color(0xFFEBEBE8),
        onSurfaceVariant = Color(0xFF474745),
        surfaceTint = Color(0xFF1C1C1C),
        inverseSurface = Color(0xFF2B2B2A),
        inverseOnSurface = Color(0xFFF2F2F0),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF767674),
        outlineVariant = Color(0xFFD2D2CF),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFCFCFA),
        surfaceDim = Color(0xFFDBDBD8),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF6F6F4),
        surfaceContainer = Color(0xFFF1F1EE),
        surfaceContainerHigh = Color(0xFFEBEBE8),
        surfaceContainerHighest = Color(0xFFE5E5E2),
    )

/** Dark scheme: white ink on black, with no colour accent. */
internal val RulebookDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFF0F0EE),
        onPrimary = Color(0xFF1A1A1A),
        primaryContainer = Color(0xFF3A3A39),
        onPrimaryContainer = Color(0xFFEDEDEB),
        inversePrimary = Color(0xFF1C1C1C),
        secondary = Color(0xFFC6C6C3),
        onSecondary = Color(0xFF2B2B2A),
        secondaryContainer = Color(0xFF363635),
        onSecondaryContainer = Color(0xFFE8E8E5),
        tertiary = Color(0xFFD6D6D3),
        onTertiary = Color(0xFF242423),
        tertiaryContainer = Color(0xFF3A3A39),
        onTertiaryContainer = Color(0xFFEDEDEB),
        background = Color(0xFF111111),
        onBackground = Color(0xFFECECEA),
        surface = Color(0xFF111111),
        onSurface = Color(0xFFECECEA),
        surfaceVariant = Color(0xFF3F3F3E),
        onSurfaceVariant = Color(0xFFC2C2BF),
        surfaceTint = Color(0xFFF0F0EE),
        inverseSurface = Color(0xFFECECEA),
        inverseOnSurface = Color(0xFF2B2B2A),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8E8E8B),
        outlineVariant = Color(0xFF3F3F3E),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF373737),
        surfaceDim = Color(0xFF111111),
        surfaceContainerLowest = Color(0xFF0A0A0A),
        surfaceContainerLow = Color(0xFF191919),
        surfaceContainer = Color(0xFF1D1D1D),
        surfaceContainerHigh = Color(0xFF272727),
        surfaceContainerHighest = Color(0xFF323232),
    )

/** One family, the system sans-serif; hierarchy comes from size and weight alone. */
internal val RulebookTypography: Typography = headingTypography(FontFamily.SansSerif, FontWeight.SemiBold)

/** Near-square corners, like a printed page. */
internal val RulebookShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(2.dp),
        medium = RoundedCornerShape(2.dp),
        large = RoundedCornerShape(4.dp),
        extraLarge = RoundedCornerShape(12.dp),
    )

/** No fill: a hairline frame, ink rules around the abilities. */
internal fun rulebookDecor(colors: ColorScheme): FiveeDecor =
    FiveeDecor(
        headerShape = RoundedCornerShape(2.dp),
        headerContainer = colors.surface,
        headerFrame = colors.outlineVariant,
        headerRule = colors.onSurface,
        headerLabel = colors.onSurface,
    )
