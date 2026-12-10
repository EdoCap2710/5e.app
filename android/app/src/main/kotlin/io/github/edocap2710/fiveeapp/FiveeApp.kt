package io.github.edocap2710.fiveeapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import io.github.edocap2710.fiveeapp.feature.browse.browseEntry
import io.github.edocap2710.fiveeapp.feature.detail.detailEntry
import io.github.edocap2710.fiveeapp.feature.favorites.favoritesEntry
import io.github.edocap2710.fiveeapp.feature.search.searchEntry
import io.github.edocap2710.fiveeapp.feature.settings.settingsEntry
import io.github.edocap2710.fiveeapp.navigation.TopLevelDestination

/**
 * The navigation shell: a bottom bar on compact windows, a rail on medium and expanded ones, and
 * one Navigation 3 back stack per top-level destination so switching tabs keeps each tab's history.
 *
 * Features never navigate to each other directly. A feature that must open another destination
 * (e.g. search -> detail) takes a callback from its `xxxEntry(...)` function, wired here to the
 * relevant back stack (`backStack.add(DetailKey(id))`).
 */
@Composable
internal fun FiveeApp(modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableStateOf(TopLevelDestination.Search) }
    val backStacks = TopLevelDestination.entries.associateWith { rememberNavBackStack(it.key) }
    val backStack = backStacks.getValue(selected)

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val navigationType =
        when {
            windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> {
                NavigationSuiteType.WideNavigationRailExpanded
            }

            windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> {
                NavigationSuiteType.WideNavigationRailCollapsed
            }

            else -> {
                NavigationSuiteType.ShortNavigationBarCompact
            }
        }

    NavigationSuiteScaffold(
        navigationItems = {
            TopLevelDestination.entries.forEach { destination ->
                NavigationSuiteItem(
                    navigationSuiteType = navigationType,
                    selected = destination == selected,
                    onClick = { selected = destination },
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.labelRes)) },
                )
            }
        },
        modifier = modifier,
        navigationSuiteType = navigationType,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)),
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators =
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                entryProvider =
                    entryProvider<NavKey> {
                        searchEntry()
                        browseEntry()
                        favoritesEntry()
                        settingsEntry()
                        detailEntry()
                    },
            )
        }
    }
}
