package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography

/**
 * The app's themes, from the most ornate to the most minimal (Classic, the default, sits between).
 * Each has a light and a dark colour scheme, its own typography, shapes and [FiveeDecor]; all of them
 * are static values, so switching theme allocates nothing but the decor.
 */
enum class ThemeStyle {
    /** Parchment and oxblood ink: the original look. */
    Classic,

    /** Illuminated manuscript and dragon's gold: the most ornate. */
    Hoard,

    /** Arcane spellbook: violet ink and teal. */
    Grimoire,

    /** Stone and torchlight. */
    Dungeon,

    /** Elven forest: moss, leaf gold, calligraphy. */
    Grove,

    /** A clean black-and-white reference: the most minimal. */
    Rulebook,
    ;

    /** The light or dark colour scheme of this theme. */
    fun colorScheme(dark: Boolean): ColorScheme =
        when (this) {
            Classic -> if (dark) BrandDarkColors else BrandLightColors
            Hoard -> if (dark) HoardDarkColors else HoardLightColors
            Grimoire -> if (dark) GrimoireDarkColors else GrimoireLightColors
            Dungeon -> if (dark) DungeonDarkColors else DungeonLightColors
            Grove -> if (dark) GroveDarkColors else GroveLightColors
            Rulebook -> if (dark) RulebookDarkColors else RulebookLightColors
        }

    val typography: Typography
        get() =
            when (this) {
                Classic -> FiveeTypography
                Hoard -> HoardTypography
                Grimoire -> GrimoireTypography
                Dungeon -> DungeonTypography
                Grove -> GroveTypography
                Rulebook -> RulebookTypography
            }

    val shapes: Shapes
        get() =
            when (this) {
                Classic -> FiveeShapes
                Hoard -> HoardShapes
                Grimoire -> GrimoireShapes
                Dungeon -> DungeonShapes
                Grove -> GroveShapes
                Rulebook -> RulebookShapes
            }

    /** The decor of this theme resolved against [colors] (the theme's own scheme or device colours). */
    fun decor(colors: ColorScheme): FiveeDecor =
        when (this) {
            Classic -> FiveeDecor()
            Hoard -> hoardDecor(colors)
            Grimoire -> grimoireDecor(colors)
            Dungeon -> dungeonDecor(colors)
            Grove -> groveDecor(colors)
            Rulebook -> rulebookDecor(colors)
        }
}
