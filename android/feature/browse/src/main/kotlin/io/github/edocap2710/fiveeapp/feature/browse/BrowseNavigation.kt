package io.github.edocap2710.fiveeapp.feature.browse

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Navigation 3 key of the home destination: the categories (browsable kinds) as tiles, grouped as in the contract. */
@Serializable
data object BrowseKey : NavKey

/** Navigation 3 key of the list of all entries of one kind. */
@Serializable
data class KindListKey(
    val kind: Kind,
) : NavKey

/**
 * Registers the browse destinations; call it inside the app's `entryProvider { }`. The categories home
 * takes the whole window (its tiles use the width); a kind list is the list pane of a list-detail scene.
 *
 * @param onOpenKind a kind was tapped on the categories home.
 * @param onOpenEntry an entry was tapped in a kind list.
 * @param onSearch the search entry point was tapped: on the home with `null`, on a kind list with its kind.
 * @param onBack the kind list asks to go back.
 * @param detailPlaceholder shown in the detail pane on wide windows while no entry is open.
 * @param selectedEntry the entry open in the detail pane, highlighted in the list.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.browseEntries(
    onOpenKind: (Kind) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onSearch: (Kind?) -> Unit,
    onBack: () -> Unit,
    detailPlaceholder: @Composable () -> Unit,
    selectedEntry: EntryId? = null,
) {
    val listPane = ListDetailSceneStrategy.listPane(detailPlaceholder = { detailPlaceholder() })
    entry<BrowseKey> { BrowseRoute(onOpenKind = onOpenKind, onSearch = { onSearch(null) }) }
    entry<KindListKey>(metadata = listPane) { key ->
        KindListRoute(
            kind = key.kind,
            onOpenEntry = onOpenEntry,
            onBack = onBack,
            onSearch = { onSearch(key.kind) },
            selectedEntry = selectedEntry,
        )
    }
}

/** Koin bindings of the browse feature; add it to the app's module list. */
val browseModule =
    module {
        viewModel { BrowseViewModel(repository = get(), preferences = get()) }
        viewModel { params ->
            KindListViewModel(kind = params.get(), savedStateHandle = get(), repository = get(), preferences = get())
        }
    }
