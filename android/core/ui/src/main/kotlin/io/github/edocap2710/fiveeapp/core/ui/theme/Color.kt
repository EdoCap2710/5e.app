package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * Brand palette: warm parchment and brown-black ink, a deep oxblood red as the accent, aged gold as
 * the secondary colour and a muted slate teal as the tertiary one. Text/background pairs are checked
 * against WCAG AA in ThemeContrastTest.
 */

/** Light scheme: ink on parchment. */
internal val BrandLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF8C1D18),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDAD4),
        onPrimaryContainer = Color(0xFF410603),
        inversePrimary = Color(0xFFFFB4A9),
        secondary = Color(0xFF6E5A3D),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF5E0BD),
        onSecondaryContainer = Color(0xFF261904),
        tertiary = Color(0xFF2F6473),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBDE9F7),
        onTertiaryContainer = Color(0xFF001F27),
        background = Color(0xFFFCF7EE),
        onBackground = Color(0xFF2A211C),
        surface = Color(0xFFFCF7EE),
        onSurface = Color(0xFF2A211C),
        surfaceVariant = Color(0xFFF2E5D5),
        onSurfaceVariant = Color(0xFF52443A),
        surfaceTint = Color(0xFF8C1D18),
        inverseSurface = Color(0xFF382F2A),
        inverseOnSurface = Color(0xFFFAEFE6),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF84746A),
        outlineVariant = Color(0xFFD7C3B3),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFCF7EE),
        surfaceDim = Color(0xFFDFD6C9),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF8F1E5),
        surfaceContainer = Color(0xFFF3EBDE),
        surfaceContainerHigh = Color(0xFFEDE4D6),
        surfaceContainerHighest = Color(0xFFE7DED0),
    )

/** Dark scheme: parchment-coloured text on dark leather. */
internal val BrandDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFFFB4A9),
        onPrimary = Color(0xFF5F1410),
        primaryContainer = Color(0xFF7E2A22),
        onPrimaryContainer = Color(0xFFFFDAD4),
        inversePrimary = Color(0xFF8C1D18),
        secondary = Color(0xFFDDC4A0),
        onSecondary = Color(0xFF3D2E15),
        secondaryContainer = Color(0xFF564429),
        onSecondaryContainer = Color(0xFFFAE0BB),
        tertiary = Color(0xFF9CCEDD),
        onTertiary = Color(0xFF003641),
        tertiaryContainer = Color(0xFF1E4D5A),
        onTertiaryContainer = Color(0xFFBDE9F7),
        background = Color(0xFF1A1411),
        onBackground = Color(0xFFEEE0D6),
        surface = Color(0xFF1A1411),
        onSurface = Color(0xFFEEE0D6),
        surfaceVariant = Color(0xFF52443A),
        onSurfaceVariant = Color(0xFFD7C2B4),
        surfaceTint = Color(0xFFFFB4A9),
        inverseSurface = Color(0xFFEEE0D6),
        inverseOnSurface = Color(0xFF382F2A),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFFA08D80),
        outlineVariant = Color(0xFF52443A),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF423834),
        surfaceDim = Color(0xFF1A1411),
        surfaceContainerLowest = Color(0xFF140F0C),
        surfaceContainerLow = Color(0xFF221B18),
        surfaceContainer = Color(0xFF271F1B),
        surfaceContainerHigh = Color(0xFF322925),
        surfaceContainerHighest = Color(0xFF3D3430),
    )
