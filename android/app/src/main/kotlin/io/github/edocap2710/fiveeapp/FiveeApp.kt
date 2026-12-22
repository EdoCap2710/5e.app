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
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import io.github.edocap2710.fiveeapp.feature.browse.browseEntries
import io.github.edocap2710.fiveeapp.feature.characters.BuilderKey
import io.github.edocap2710.fiveeapp.feature.characters.CharactersPanePlaceholder
import io.github.edocap2710.fiveeapp.feature.characters.OfficialSheetsKey
import io.github.edocap2710.fiveeapp.feature.characters.charactersEntries
import io.github.edocap2710.fiveeapp.feature.detail.DetailKey
import io.github.edocap2710.fiveeapp.feature.detail.DetailPanePlaceholder
import io.github.edocap2710.fiveeapp.feature.detail.detailEntry
import io.github.edocap2710.fiveeapp.feature.favorites.favoritesEntries
import io.github.edocap2710.fiveeapp.feature.search.searchEntry
import io.github.edocap2710.fiveeapp.feature.settings.BooksHost
import io.github.edocap2710.fiveeapp.feature.settings.BooksKey
import io.github.edocap2710.fiveeapp.feature.settings.settingsEntries
import io.github.edocap2710.fiveeapp.navigation.TopLevelDestination
import io.github.edocap2710.fiveeapp.navigation.back
import io.github.edocap2710.fiveeapp.navigation.backToRoot
import io.github.edocap2710.fiveeapp.navigation.openBuilder
import io.github.edocap2710.fiveeapp.navigation.openCharacter
import io.github.edocap2710.fiveeapp.navigation.openCollection
import io.github.edocap2710.fiveeapp.navigation.openDetails
import io.github.edocap2710.fiveeapp.navigation.openDraft
import io.github.edocap2710.fiveeapp.navigation.openFromList
import io.github.edocap2710.fiveeapp.navigation.openItemPicker
import io.github.edocap2710.fiveeapp.navigation.openKind
import io.github.edocap2710.fiveeapp.navigation.openLinked
import io.github.edocap2710.fiveeapp.navigation.openSearch
import io.github.edocap2710.fiveeapp.navigation.reselected

/**
 * The navigation shell: a bottom bar on compact windows (none while a character is built), a rail on medium and expanded ones, and
 * one Navigation 3 back stack per top-level destination so switching tabs keeps each tab's history;
 * selecting the open tab again returns to its first screen.
 *
 * Features never navigate to each other directly. A feature that must open another destination
 * (e.g. search -> detail) takes a callback from its `xxxEntry(...)` function, wired here to the
 * relevant back stack (see `navigation/BackStackActions.kt`).
 *
 * Search is not a destination of the bar: the categories home, the favorites, the settings and every kind list
 * push it onto their own back stack (see [openSearch]), so Back from a search returns where it was opened.
 *
 * Search, kind and favorites lists and details are panes of a Material 3 list-detail scene: on wide windows the
 * list and the open entry are shown side by side; on compact ones one pane at a time. The categories home
 * takes the whole window.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun FiveeApp(
    modifier: Modifier = Modifier,
    onRestartApp: () -> Unit = {},
) {
    var selected by rememberSaveable { mutableStateOf(TopLevelDestination.Categories) }
    val backStacks = TopLevelDestination.entries.associateWith { rememberNavBackStack(it.key) }
    val backStack = backStacks.getValue(selected)

    // Back pops one entry at a time, so following links inside the detail pane is undone step by step.
    val listDetailStrategy =
        rememberListDetailSceneStrategy<NavKey>(backNavigationBehavior = BackNavigationBehavior.PopUntilContentChange)

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val navigationType =
        when {
            // A phone on its side is wide too, but has no room to give away: there the rail has only icons.
            windowSizeClass.isAtLeastBreakpoint(
                WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
                WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
            ) -> {
                NavigationSuiteType.WideNavigationRailExpanded
            }

            windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> {
                NavigationSuiteType.WideNavigationRailCollapsed
            }

            // The builder has a bar of its own, and a small window needs the room.
            backStack.any { it is BuilderKey } -> {
                NavigationSuiteType.None
            }

            else -> {
                NavigationSuiteType.ShortNavigationBarCompact
            }
        }

    val selectedEntry = (backStack.lastOrNull() as? DetailKey)?.entryId
    val appVersion = rememberAppVersion()

    NavigationSuiteScaffold(
        navigationItems = {
            TopLevelDestination.entries.forEach { destination ->
                NavigationSuiteItem(
                    navigationSuiteType = navigationType,
                    selected = destination == selected,
                    // Selecting the tab that is already open goes back to its first screen, as in other apps.
                    onClick = {
                        if (destination == selected) backStacks.getValue(destination).reselected()
                        selected = destination
                    },
                    icon = { Icon(destination.icon(), contentDescription = null) },
                    label = { NavigationLabel(stringResource(destination.labelRes)) },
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
            BooksHost {
                NavDisplay(
                    backStack = backStack,
                    onBack = { backStack.back() },
                    entryDecorators =
                        listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                    sceneStrategies = listOf(listDetailStrategy),
                    entryProvider =
                        entryProvider<NavKey> {
                            searchEntry(
                                onOpenEntry = { backStack.openFromList(it) },
                                onBack = { backStack.back() },
                                detailPlaceholder = { DetailPanePlaceholder() },
                                selectedEntry = selectedEntry,
                            )
                            browseEntries(
                                onOpenKind = { backStack.openKind(it) },
                                onOpenEntry = { backStack.openFromList(it) },
                                onSearch = { backStack.openSearch(it) },
                                onBack = { backStack.back() },
                                detailPlaceholder = { DetailPanePlaceholder() },
                                selectedEntry = selectedEntry,
                            )
                            favoritesEntries(
                                onOpenCollection = { backStack.openCollection(it) },
                                onOpenEntry = { backStack.openFromList(it) },
                                onSearch = { backStack.openSearch() },
                                onBack = { backStack.backToRoot() },
                                detailPlaceholder = { DetailPanePlaceholder() },
                                selectedEntry = selectedEntry,
                            )
                            charactersEntries(
                                onNewCharacter = { backStack.openBuilder() },
                                onOpenDraft = { backStack.openDraft(it) },
                                onOpenCharacter = { backStack.openCharacter(it) },
                                onEditCharacter = { id, start -> backStack.openBuilder(id, start = start) },
                                onLevelUp = { backStack.openBuilder(it, levelUp = true) },
                                onAddItem = { backStack.openItemPicker(it) },
                                onEditDetails = { id, start -> backStack.openDetails(id, start) },
                                onOpenEntry = { backStack.openFromList(it) },
                                onBack = { backStack.back() },
                                detailPlaceholder = { CharactersPanePlaceholder() },
                                entryOpen = selectedEntry != null,
                            )
                            settingsEntries(
                                onOpenBooks = { if (backStack.lastOrNull() != BooksKey) backStack.add(BooksKey) },
                                onOpenOfficialSheets = {
                                    if (backStack.lastOrNull() != OfficialSheetsKey) backStack.add(OfficialSheetsKey)
                                },
                                onSearch = { backStack.openSearch() },
                                onBack = { backStack.back() },
                                onRestartApp = onRestartApp,
                                appVersion = appVersion,
                            )
                            detailEntry(
                                onOpenEntry = { backStack.openLinked(it) },
                                onBack = { backStack.back() },
                            )
                        },
                )
            }
        }
    }
}

/** Navigation labels grow with the font up to here: four of them share the width of a phone. */
private const val MAX_LABEL_FONT_SCALE = 1.3f

/** A label of the navigation bar or rail, always on one line. */
@Composable
private fun NavigationLabel(text: String) {
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}
