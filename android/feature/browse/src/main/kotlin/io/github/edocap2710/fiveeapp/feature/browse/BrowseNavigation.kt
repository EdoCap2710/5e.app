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

/** Navigation 3 key of the browse destination (kinds grouped as on the home screen). */
@Serializable
data object BrowseKey : NavKey

/** Navigation 3 key of the list of all entries of one kind. */
@Serializable
data class KindListKey(
    val kind: Kind,
) : NavKey

/**
 * Registers the browse destinations, both list panes of a list-detail scene; call it inside the
 * app's `entryProvider { }`.
 *
 * @param onOpenKind a kind was tapped on the browse home.
 * @param onOpenEntry an entry was tapped in a kind list.
 * @param onBack the kind list asks to go back.
 * @param detailPlaceholder shown in the detail pane on wide windows while no entry is open.
 * @param selectedEntry the entry open in the detail pane, highlighted in the list.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.browseEntries(
    onOpenKind: (Kind) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    detailPlaceholder: @Composable () -> Unit,
    selectedEntry: EntryId? = null,
) {
    val listPane = ListDetailSceneStrategy.listPane(detailPlaceholder = { detailPlaceholder() })
    entry<BrowseKey>(metadata = listPane) { BrowseRoute(onOpenKind = onOpenKind) }
    entry<KindListKey>(metadata = listPane) { key ->
        KindListRoute(kind = key.kind, onOpenEntry = onOpenEntry, onBack = onBack, selectedEntry = selectedEntry)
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
