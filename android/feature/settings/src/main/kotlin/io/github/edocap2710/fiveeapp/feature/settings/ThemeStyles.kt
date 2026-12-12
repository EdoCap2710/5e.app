package io.github.edocap2710.fiveeapp.feature.settings

import androidx.annotation.StringRes
import io.github.edocap2710.fiveeapp.core.data.prefs.AppTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.ThemeStyle

/** The [ThemeStyle] that draws the stored theme choice. */
fun AppTheme.toThemeStyle(): ThemeStyle =
    when (this) {
        AppTheme.Classic -> ThemeStyle.Classic
        AppTheme.Hoard -> ThemeStyle.Hoard
        AppTheme.Grimoire -> ThemeStyle.Grimoire
        AppTheme.Dungeon -> ThemeStyle.Dungeon
        AppTheme.Grove -> ThemeStyle.Grove
        AppTheme.Rulebook -> ThemeStyle.Rulebook
    }

/** The localised name of a theme in the picker. */
@get:StringRes
internal val AppTheme.labelRes: Int
    get() =
        when (this) {
            AppTheme.Classic -> R.string.settings_theme_classic
            AppTheme.Hoard -> R.string.settings_theme_hoard
            AppTheme.Grimoire -> R.string.settings_theme_grimoire
            AppTheme.Dungeon -> R.string.settings_theme_dungeon
            AppTheme.Grove -> R.string.settings_theme_grove
            AppTheme.Rulebook -> R.string.settings_theme_rulebook
        }
