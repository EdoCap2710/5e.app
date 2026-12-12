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
 * Elven Grove: calm and natural. Moss green on birch, leaf gold and a stream's blue; in the dark a
 * moonlit forest. A calligraphic hand for headings, generous organic corners and a leaf-shaped stat
 * block with green labels and gold rules.
 */

/** Light scheme: birch bark and moss, leaf gold and a stream's blue. */
internal val GroveLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF33652F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB9EFAF),
        onPrimaryContainer = Color(0xFF002203),
        inversePrimary = Color(0xFF9ED493),
        secondary = Color(0xFF6B5800),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF8E287),
        onSecondaryContainer = Color(0xFF211B00),
        tertiary = Color(0xFF36616F),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBEE9FA),
        onTertiaryContainer = Color(0xFF001F28),
        background = Color(0xFFF6F8EF),
        onBackground = Color(0xFF1A1D17),
        surface = Color(0xFFF6F8EF),
        onSurface = Color(0xFF1A1D17),
        surfaceVariant = Color(0xFFE0E4D6),
        onSurfaceVariant = Color(0xFF43493E),
        surfaceTint = Color(0xFF33652F),
        inverseSurface = Color(0xFF2F322B),
        inverseOnSurface = Color(0xFFF0F2E7),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF73796C),
        outlineVariant = Color(0xFFC3C8B9),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF6F8EF),
        surfaceDim = Color(0xFFD7D9D0),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F3E8),
        surfaceContainer = Color(0xFFEBEEE2),
        surfaceContainerHigh = Color(0xFFE5E8DC),
        surfaceContainerHighest = Color(0xFFDFE2D6),
    )

/** Dark scheme: a moonlit forest, pale moss, leaf gold and moonlight blue. */
internal val GroveDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF9ED493),
        onPrimary = Color(0xFF0A390D),
        primaryContainer = Color(0xFF1E4E1B),
        onPrimaryContainer = Color(0xFFB9EFAF),
        inversePrimary = Color(0xFF33652F),
        secondary = Color(0xFFDBC66E),
        onSecondary = Color(0xFF3A3000),
        secondaryContainer = Color(0xFF524600),
        onSecondaryContainer = Color(0xFFF8E287),
        tertiary = Color(0xFFA2CEDE),
        onTertiary = Color(0xFF033542),
        tertiaryContainer = Color(0xFF1F4C59),
        onTertiaryContainer = Color(0xFFBEE9FA),
        background = Color(0xFF10140F),
        onBackground = Color(0xFFE0E4D8),
        surface = Color(0xFF10140F),
        onSurface = Color(0xFFE0E4D8),
        surfaceVariant = Color(0xFF43493E),
        onSurfaceVariant = Color(0xFFC3C8BA),
        surfaceTint = Color(0xFF9ED493),
        inverseSurface = Color(0xFFE0E4D8),
        inverseOnSurface = Color(0xFF2D312A),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8D9385),
        outlineVariant = Color(0xFF43493E),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF363A33),
        surfaceDim = Color(0xFF10140F),
        surfaceContainerLowest = Color(0xFF0B0F0A),
        surfaceContainerLow = Color(0xFF181D16),
        surfaceContainer = Color(0xFF1C211A),
        surfaceContainerHigh = Color(0xFF272B24),
        surfaceContainerHighest = Color(0xFF31362F),
    )

/** Fondamento headings in its only (regular) weight, so no bold is synthesised. */
internal val GroveTypography: Typography = headingTypography(FondamentoFamily, FontWeight.Normal)

/** Generous, organic rounding. */
internal val GroveShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

/** A leaf: two opposite corners rounded wide, the other two nearly sharp. */
internal fun groveDecor(colors: ColorScheme): FiveeDecor =
    FiveeDecor(
        headerShape = RoundedCornerShape(topStart = 28.dp, topEnd = 4.dp, bottomEnd = 28.dp, bottomStart = 4.dp),
        headerContainer = colors.surfaceContainer,
        headerRule = colors.secondary,
        headerLabel = colors.primary,
    )
