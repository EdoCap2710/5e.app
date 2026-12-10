package io.github.edocap2710.fiveeapp.navigation

import io.github.edocap2710.fiveeapp.feature.browse.BrowseKey
import io.github.edocap2710.fiveeapp.feature.favorites.FavoritesKey
import io.github.edocap2710.fiveeapp.feature.search.SearchKey
import io.github.edocap2710.fiveeapp.feature.settings.SettingsKey
import org.junit.Assert.assertEquals
import org.junit.Test

class TopLevelDestinationTest {
    @Test
    fun destinationsAppearInNavigationOrder() {
        assertEquals(
            listOf(SearchKey, BrowseKey, FavoritesKey, SettingsKey),
            TopLevelDestination.entries.map { it.key },
        )
    }
}
