package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography

/**
 * The app's themes; Classic is the default. Each has a light and a dark colour scheme, its own typography, shapes and [FiveeDecor]; all of them
 * are static values, so switching theme allocates nothing but the decor.
 */
enum class ThemeStyle {
    /** Parchment and oxblood ink: the original look. */
    Classic,

    /** Illuminated manuscript and dragon's gold: the most ornate. */
    Hoard,

    /** Arcane spellbook: violet ink and teal. */
    Grimoire,

    /** A red dragon: horns, talons and wings break out of the cards; scales, embers in the dark. */
    Wyrm,

    /** Bioluminescent caves: glowing fungi, cobwebs and stalactites on cave rock; limestone and moss in the light. */
    Underdark,

    /** A tavern's quest board: torn notices pinned to wood with brass and iron, leaning, sealed with wax. */
    Tavern,
    ;

    /** The light or dark colour scheme of this theme. */
    fun colorScheme(dark: Boolean): ColorScheme =
        when (this) {
            Classic -> if (dark) BrandDarkColors else BrandLightColors
            Hoard -> if (dark) HoardDarkColors else HoardLightColors
            Grimoire -> if (dark) GrimoireDarkColors else GrimoireLightColors
            Wyrm -> if (dark) WyrmDarkColors else WyrmLightColors
            Underdark -> if (dark) UnderdarkDarkColors else UnderdarkLightColors
            Tavern -> if (dark) TavernDarkColors else TavernLightColors
        }

    val typography: Typography
        get() =
            when (this) {
                Classic -> FiveeTypography
                Hoard -> HoardTypography
                Grimoire -> GrimoireTypography
                Wyrm -> WyrmTypography
                Underdark -> UnderdarkTypography
                Tavern -> TavernTypography
            }

    val shapes: Shapes
        get() =
            when (this) {
                Classic -> FiveeShapes
                Hoard -> HoardShapes
                Grimoire -> GrimoireShapes
                Wyrm -> WyrmShapes
                Underdark -> UnderdarkShapes
                Tavern -> TavernShapes
            }

    /** The decor of this theme resolved against [colors] (the theme's own scheme or device colours). */
    fun decor(colors: ColorScheme): FiveeDecor =
        when (this) {
            Classic -> FiveeDecor()
            Hoard -> hoardDecor(colors)
            Grimoire -> grimoireDecor(colors)
            Wyrm -> wyrmDecor(colors)
            Underdark -> underdarkDecor(colors)
            Tavern -> tavernDecor(colors)
        }
}
