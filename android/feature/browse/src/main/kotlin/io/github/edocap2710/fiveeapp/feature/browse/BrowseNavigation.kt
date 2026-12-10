package io.github.edocap2710.fiveeapp.feature.browse

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Navigation 3 key of the browse destination. */
@Serializable
data object BrowseKey : NavKey

/** Registers the browse destination; call it inside the app's `entryProvider { }`. */
fun EntryProviderScope<NavKey>.browseEntry() {
    entry<BrowseKey> { BrowseRoute() }
}

/** Koin bindings of the browse feature; add it to the app's module list. */
val browseModule =
    module {
        viewModelOf(::BrowseViewModel)
    }
