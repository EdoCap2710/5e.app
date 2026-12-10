package io.github.edocap2710.fiveeapp.feature.settings

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Navigation 3 key of the settings destination. */
@Serializable
data object SettingsKey : NavKey

/** Registers the settings destination; call it inside the app's `entryProvider { }`. */
fun EntryProviderScope<NavKey>.settingsEntry() {
    entry<SettingsKey> { SettingsRoute() }
}

/** Koin bindings of the settings feature; add it to the app's module list. */
val settingsModule =
    module {
        viewModelOf(::SettingsViewModel)
    }
