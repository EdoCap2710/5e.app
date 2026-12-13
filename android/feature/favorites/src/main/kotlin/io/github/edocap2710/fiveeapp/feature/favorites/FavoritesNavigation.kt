package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Navigation 3 key of the favorites destination (favorites and the list of collections). */
@Serializable
data object FavoritesKey : NavKey

/** Navigation 3 key of the entries of one collection. */
@Serializable
data class CollectionKey(
    val collectionId: Long,
) : NavKey

/**
 * Registers the favorites destinations, both list panes of a list-detail scene; call it inside the
 * app's `entryProvider { }`.
 *
 * @param onOpenCollection a collection was tapped.
 * @param onOpenEntry an entry was tapped.
 * @param onSearch the search action of the favorites screen was tapped.
 * @param onBack the collection screen asks to go back to the favorites (also after it deleted the collection).
 * @param detailPlaceholder shown in the detail pane on wide windows while no entry is open.
 * @param selectedEntry the entry open in the detail pane, highlighted in the lists.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.favoritesEntries(
    onOpenCollection: (Long) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    detailPlaceholder: @Composable () -> Unit,
    selectedEntry: EntryId? = null,
) {
    val listPane = ListDetailSceneStrategy.listPane(detailPlaceholder = { detailPlaceholder() })
    entry<FavoritesKey>(metadata = listPane) {
        FavoritesRoute(
            onOpenCollection = onOpenCollection,
            onOpenEntry = onOpenEntry,
            onSearch = onSearch,
            selectedEntry = selectedEntry,
        )
    }
    entry<CollectionKey>(metadata = listPane) { key ->
        CollectionRoute(
            collectionId = key.collectionId,
            onOpenEntry = onOpenEntry,
            onBack = onBack,
            selectedEntry = selectedEntry,
        )
    }
}

/** Koin bindings of the favorites feature; add it to the app's module list. */
val favoritesModule =
    module {
        viewModel { FavoritesViewModel(library = get()) }
        viewModel { params -> CollectionViewModel(collectionId = params.get(), library = get()) }
    }
