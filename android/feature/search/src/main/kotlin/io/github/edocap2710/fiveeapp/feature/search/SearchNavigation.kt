package io.github.edocap2710.fiveeapp.feature.search

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Navigation 3 key of the search destination. */
@Serializable
data object SearchKey : NavKey

/** Registers the search destination; call it inside the app's `entryProvider { }`. */
fun EntryProviderScope<NavKey>.searchEntry() {
    entry<SearchKey> { SearchRoute() }
}

/** Koin bindings of the search feature; add it to the app's module list. */
val searchModule =
    module {
        viewModelOf(::SearchViewModel)
    }
