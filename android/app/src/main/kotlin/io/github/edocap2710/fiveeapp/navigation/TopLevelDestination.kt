package io.github.edocap2710.fiveeapp.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.R
import io.github.edocap2710.fiveeapp.feature.browse.BrowseKey
import io.github.edocap2710.fiveeapp.feature.favorites.FavoritesKey
import io.github.edocap2710.fiveeapp.feature.search.SearchKey
import io.github.edocap2710.fiveeapp.feature.settings.SettingsKey

/** The destinations of the navigation bar/rail; each owns a back stack that starts at [key]. */
internal enum class TopLevelDestination(
    val key: NavKey,
    @get:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Search(SearchKey, R.string.nav_search, Icons.Filled.Search),
    Browse(BrowseKey, R.string.nav_browse, Icons.AutoMirrored.Filled.List),
    Favorites(FavoritesKey, R.string.nav_favorites, Icons.Filled.Favorite),
    Settings(SettingsKey, R.string.nav_settings, Icons.Filled.Settings),
}
