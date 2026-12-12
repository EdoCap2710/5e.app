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
 * Dungeon: stone and torchlight. Neutral limestone and iron with one warm accent, the ember of a
 * torch, and verdigris as the third colour; in the dark, cold crypt stone. Half-blackletter headings,
 * hewn near-square corners, and an iron-bound stat block with ember labels.
 */

/** Light scheme: limestone, iron and a torch's ember, with verdigris. */
internal val DungeonLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF9E3B00),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDBCB),
        onPrimaryContainer = Color(0xFF341000),
        inversePrimary = Color(0xFFFFB68F),
        secondary = Color(0xFF565C66),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDCE2EC),
        onSecondaryContainer = Color(0xFF141C24),
        tertiary = Color(0xFF2B675B),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFB2EFDF),
        onTertiaryContainer = Color(0xFF00201A),
        background = Color(0xFFF2F1EE),
        onBackground = Color(0xFF1D1C1A),
        surface = Color(0xFFF2F1EE),
        onSurface = Color(0xFF1D1C1A),
        surfaceVariant = Color(0xFFE1DED8),
        onSurfaceVariant = Color(0xFF48453F),
        surfaceTint = Color(0xFF9E3B00),
        inverseSurface = Color(0xFF31302E),
        inverseOnSurface = Color(0xFFF3F0EB),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF78746C),
        outlineVariant = Color(0xFFC9C5BC),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF2F1EE),
        surfaceDim = Color(0xFFD6D4D0),
        surfaceContainerLowest = Color(0xFFFBFAF8),
        surfaceContainerLow = Color(0xFFECEBE7),
        surfaceContainer = Color(0xFFE7E5E1),
        surfaceContainerHigh = Color(0xFFE1DFDA),
        surfaceContainerHighest = Color(0xFFDBD8D3),
    )

/** Dark scheme: cold crypt stone lit by an ember-orange torch. */
internal val DungeonDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFFFB68F),
        onPrimary = Color(0xFF552000),
        primaryContainer = Color(0xFF7A3000),
        onPrimaryContainer = Color(0xFFFFDBCB),
        inversePrimary = Color(0xFF9E3B00),
        secondary = Color(0xFFC0C7D2),
        onSecondary = Color(0xFF2A313A),
        secondaryContainer = Color(0xFF414852),
        onSecondaryContainer = Color(0xFFDCE2EC),
        tertiary = Color(0xFF92D4C3),
        onTertiary = Color(0xFF00382E),
        tertiaryContainer = Color(0xFF145045),
        onTertiaryContainer = Color(0xFFB2EFDF),
        background = Color(0xFF131312),
        onBackground = Color(0xFFE6E2DB),
        surface = Color(0xFF131312),
        onSurface = Color(0xFFE6E2DB),
        surfaceVariant = Color(0xFF48463F),
        onSurfaceVariant = Color(0xFFCBC6BC),
        surfaceTint = Color(0xFFFFB68F),
        inverseSurface = Color(0xFFE6E2DB),
        inverseOnSurface = Color(0xFF31302E),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF959087),
        outlineVariant = Color(0xFF48463F),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF393836),
        surfaceDim = Color(0xFF131312),
        surfaceContainerLowest = Color(0xFF0D0D0C),
        surfaceContainerLow = Color(0xFF1B1B1A),
        surfaceContainer = Color(0xFF201F1E),
        surfaceContainerHigh = Color(0xFF2A2928),
        surfaceContainerHighest = Color(0xFF353432),
    )

/** Grenze headings: carved, a little gothic, still legible at a glance. */
internal val DungeonTypography: Typography = headingTypography(GrenzeFamily, FontWeight.SemiBold)

/** Hewn stone: corners barely softened. */
internal val DungeonShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(2.dp),
        medium = RoundedCornerShape(4.dp),
        large = RoundedCornerShape(4.dp),
        extraLarge = RoundedCornerShape(12.dp),
    )

/** An iron-bound block: a darker stone slab, an outline frame and rules, ember labels. */
internal fun dungeonDecor(colors: ColorScheme): FiveeDecor =
    FiveeDecor(
        headerShape = RoundedCornerShape(4.dp),
        headerContainer = colors.surfaceContainerHigh,
        headerFrame = colors.outline,
        headerRule = colors.outline,
        headerLabel = colors.primary,
    )
