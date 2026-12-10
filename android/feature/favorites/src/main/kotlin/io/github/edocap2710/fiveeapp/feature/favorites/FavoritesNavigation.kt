package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Navigation 3 key of the favorites destination. */
@Serializable
data object FavoritesKey : NavKey

/** Registers the favorites destination; call it inside the app's `entryProvider { }`. */
fun EntryProviderScope<NavKey>.favoritesEntry() {
    entry<FavoritesKey> { FavoritesRoute() }
}

/** Koin bindings of the favorites feature; add it to the app's module list. */
val favoritesModule =
    module {
        viewModelOf(::FavoritesViewModel)
    }
