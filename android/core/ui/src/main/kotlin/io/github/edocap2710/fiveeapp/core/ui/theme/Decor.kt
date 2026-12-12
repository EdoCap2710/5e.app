package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Theme accents that Material's colour, type and shape roles do not cover: how the header card (the
 * stat block at the top of a detail page) is framed, and the ornaments of the theme's cards. Colours are resolved from the active
 * [androidx.compose.material3.ColorScheme], so they follow device colours too; [Color.Unspecified]
 * means "the component's own default".
 */
@Immutable
data class FiveeDecor(
    val headerShape: Shape = RoundedCornerShape(12.dp),
    /** Background of the header card; unspecified means `surfaceContainer`. */
    val headerContainer: Color = Color.Unspecified,
    /** Colour of the card's frame; unspecified means no frame. */
    val headerFrame: Color = Color.Unspecified,
    /** A second, thinner frame inset inside the first one (an illuminated double rule), or `null`. */
    val headerInnerFrameShape: Shape? = null,
    /** The rules above and below the ability scores; unspecified means `outlineVariant`. */
    val headerRule: Color = Color.Unspecified,
    /** Field labels and ability abbreviations; unspecified means `onSurfaceVariant`. */
    val headerLabel: Color = Color.Unspecified,
    /** Vector ornaments and textures of the theme's cards; none by default. See [OrnamentedCard]. */
    val cards: CardDecorations = CardDecorations(),
)

/** The [FiveeDecor] of the current theme; [FiveeTheme] provides it. */
val LocalFiveeDecor = staticCompositionLocalOf { FiveeDecor() }
