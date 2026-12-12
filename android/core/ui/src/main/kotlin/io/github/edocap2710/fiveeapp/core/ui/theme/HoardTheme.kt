package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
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
 * Dragon's Hoard, the most ornate theme: an illuminated manuscript. Gilded vellum, burnished gold for
 * the accent, lapis blue and vermilion "rubric" red as in medieval books; in the dark, gold leaf in a
 * treasure vault. Inscriptional capitals for headings, the system serif for text, cut-corner
 * "plaque" shapes, and a double gold frame around the stat block.
 */

/** Light scheme: sepia ink on gilded vellum, burnished gold, lapis and vermilion. */
internal val HoardLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF7A4F00),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDE9E),
        onPrimaryContainer = Color(0xFF281800),
        inversePrimary = Color(0xFFF2C14E),
        secondary = Color(0xFF2C4A9A),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDCE1FF),
        onSecondaryContainer = Color(0xFF00174F),
        tertiary = Color(0xFF9E2F1B),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDAD1),
        onTertiaryContainer = Color(0xFF3C0700),
        background = Color(0xFFFBF3DE),
        onBackground = Color(0xFF2B1F0E),
        surface = Color(0xFFFBF3DE),
        onSurface = Color(0xFF2B1F0E),
        surfaceVariant = Color(0xFFEFDFBE),
        onSurfaceVariant = Color(0xFF574325),
        surfaceTint = Color(0xFF7A4F00),
        inverseSurface = Color(0xFF3A2F1E),
        inverseOnSurface = Color(0xFFFBF0DA),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF85704C),
        outlineVariant = Color(0xFFD8C399),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFBF3DE),
        surfaceDim = Color(0xFFDED3B9),
        surfaceContainerLowest = Color(0xFFFFFBF2),
        surfaceContainerLow = Color(0xFFF6ECD3),
        surfaceContainer = Color(0xFFF1E5C8),
        surfaceContainerHigh = Color(0xFFEBDEBE),
        surfaceContainerHighest = Color(0xFFE5D7B4),
    )

/** Dark scheme: gold leaf, lapis and ruby glinting in a treasure vault. */
internal val HoardDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFF2C14E),
        onPrimary = Color(0xFF3F2D00),
        primaryContainer = Color(0xFF5C4200),
        onPrimaryContainer = Color(0xFFFFDF9E),
        inversePrimary = Color(0xFF7A4F00),
        secondary = Color(0xFFB4C5FF),
        onSecondary = Color(0xFF0E2A6B),
        secondaryContainer = Color(0xFF2B4385),
        onSecondaryContainer = Color(0xFFDCE1FF),
        tertiary = Color(0xFFFFB4A3),
        onTertiary = Color(0xFF5F1505),
        tertiaryContainer = Color(0xFF81281A),
        onTertiaryContainer = Color(0xFFFFDAD1),
        background = Color(0xFF15100A),
        onBackground = Color(0xFFF1E4CB),
        surface = Color(0xFF15100A),
        onSurface = Color(0xFFF1E4CB),
        surfaceVariant = Color(0xFF4E4330),
        onSurfaceVariant = Color(0xFFD9C7A5),
        surfaceTint = Color(0xFFF2C14E),
        inverseSurface = Color(0xFFF1E4CB),
        inverseOnSurface = Color(0xFF362D20),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFFA2916F),
        outlineVariant = Color(0xFF4E4330),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF3E3527),
        surfaceDim = Color(0xFF15100A),
        surfaceContainerLowest = Color(0xFF0F0B06),
        surfaceContainerLow = Color(0xFF1E1810),
        surfaceContainer = Color(0xFF241D13),
        surfaceContainerHigh = Color(0xFF2E271C),
        surfaceContainerHighest = Color(0xFF3A3126),
    )

/** Cinzel headings over a book serif: every reading surface feels like a page of the manuscript. */
internal val HoardTypography: Typography =
    headingTypography(CinzelFamily, FontWeight.SemiBold, text = FontFamily.Serif)

/** Cut corners, like engraved plaques and faceted gems; dice and chips become little cut stones. */
internal val HoardShapes: Shapes =
    Shapes(
        extraSmall = CutCornerShape(3.dp),
        small = CutCornerShape(5.dp),
        medium = CutCornerShape(8.dp),
        large = CutCornerShape(12.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

/** A double gold rule around the stat block, gold rules around the abilities, vermilion labels. */
internal fun hoardDecor(colors: ColorScheme): FiveeDecor =
    FiveeDecor(
        headerShape = CutCornerShape(10.dp),
        headerContainer = colors.surfaceContainer,
        headerFrame = colors.primary,
        headerInnerFrameShape = CutCornerShape(7.dp),
        headerRule = colors.primary,
        headerLabel = colors.tertiary,
    )
