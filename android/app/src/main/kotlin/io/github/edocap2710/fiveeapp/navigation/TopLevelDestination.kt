package io.github.edocap2710.fiveeapp.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.R
import io.github.edocap2710.fiveeapp.feature.browse.BrowseKey
import io.github.edocap2710.fiveeapp.feature.characters.CharactersKey
import io.github.edocap2710.fiveeapp.feature.favorites.FavoritesKey
import io.github.edocap2710.fiveeapp.feature.settings.SettingsKey
import io.github.edocap2710.fiveeapp.core.ui.R as CoreUiR

/**
 * The destinations of the navigation bar/rail, in bar order; each owns a back stack that starts at [key]. Search is not
 * one of them: every destination opens it on its own back stack (see [openSearch]).
 */
internal enum class TopLevelDestination(
    val key: NavKey,
    @get:StringRes val labelRes: Int,
    val icon: @Composable () -> Painter,
) {
    Categories(BrowseKey, R.string.nav_categories, { painterResource(CoreUiR.drawable.ic_categories_filled) }),

    // The star, like the favorite toggle of a detail page and of the favorites list.
    Favorites(FavoritesKey, R.string.nav_favorites, { rememberVectorPainter(Icons.Filled.Star) }),
    Characters(CharactersKey, R.string.nav_characters, { rememberVectorPainter(Icons.Filled.Person) }),
    Settings(SettingsKey, R.string.nav_settings, { rememberVectorPainter(Icons.Filled.Settings) }),
}
