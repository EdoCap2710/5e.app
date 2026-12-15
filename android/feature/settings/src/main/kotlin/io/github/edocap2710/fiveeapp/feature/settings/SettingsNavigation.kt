package io.github.edocap2710.fiveeapp.feature.settings

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Navigation 3 key of the settings destination. */
@Serializable
data object SettingsKey : NavKey

/** Navigation 3 key of the enabled-books screen, opened from the settings. */
@Serializable
data object BooksKey : NavKey

/**
 * Registers the settings destinations; call it inside the app's `entryProvider { }`.
 *
 * @param onOpenBooks the "Books" item was tapped.
 * @param onOpenOfficialSheets the "Official character sheets" item was tapped.
 * @param onSearch the search action of the settings screen was tapped.
 * @param onBack the books screen asks to go back.
 * @param onRestartApp a downloaded data update waits for the next start; restart the app now.
 * @param appVersion the version name shown in the about section, if known.
 */
fun EntryProviderScope<NavKey>.settingsEntries(
    onOpenBooks: () -> Unit,
    onOpenOfficialSheets: () -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    onRestartApp: () -> Unit,
    appVersion: String? = null,
) {
    entry<SettingsKey> {
        SettingsRoute(
            onOpenBooks = onOpenBooks,
            onOpenOfficialSheets = onOpenOfficialSheets,
            onRestartApp = onRestartApp,
            onSearch = onSearch,
            appVersion = appVersion,
        )
    }
    entry<BooksKey> { BooksRoute(onBack = onBack) }
}

/** Koin bindings of the settings feature; add it to the app's module list. */
val settingsModule =
    module {
        viewModelOf(::SettingsViewModel)
        viewModelOf(::BooksViewModel)
        viewModelOf(::AppearanceViewModel)
    }
