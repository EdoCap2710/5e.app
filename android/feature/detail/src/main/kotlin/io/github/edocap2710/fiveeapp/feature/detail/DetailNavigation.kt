package io.github.edocap2710.fiveeapp.feature.detail

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Navigation 3 key of an entry's detail page. Other features reach it through a callback in `:app`. */
@Serializable
data class DetailKey(
    val entryId: EntryId,
) : NavKey

/** Registers the detail destination; call it inside the app's `entryProvider { }`. */
fun EntryProviderScope<NavKey>.detailEntry() {
    entry<DetailKey> { key -> DetailRoute(entryId = key.entryId) }
}

/** Koin bindings of the detail feature; add it to the app's module list. */
val detailModule =
    module {
        viewModel { params -> DetailViewModel(entryId = params.get()) }
    }
