package io.github.edocap2710.fiveeapp.feature.search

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

/**
 * Navigation 3 key of the search screen. Search is not a top-level destination: any screen can push it
 * onto its own back stack. With a [kind] (opened from that kind's list) the results start restricted to it.
 */
@Serializable
data class SearchKey(
    val kind: Kind? = null,
) : NavKey

/**
 * Registers the search screen as the list pane of a list-detail scene; call it inside the app's
 * `entryProvider { }`.
 *
 * @param onOpenEntry a result was tapped.
 * @param onBack the search screen asks to go back.
 * @param detailPlaceholder shown in the detail pane on wide windows while no entry is open.
 * @param selectedEntry the entry open in the detail pane, highlighted in the results.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.searchEntry(
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    detailPlaceholder: @Composable () -> Unit,
    selectedEntry: EntryId? = null,
) {
    entry<SearchKey>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { detailPlaceholder() })) { key ->
        SearchRoute(kind = key.kind, onOpenEntry = onOpenEntry, onBack = onBack, selectedEntry = selectedEntry)
    }
}

/** Koin bindings of the search feature; add it to the app's module list. */
val searchModule =
    module {
        viewModel { params ->
            SearchViewModel(
                repository = get(),
                preferences = get(),
                recentEntries = get(),
                initialKind = params.getOrNull<Kind>(),
            )
        }
    }
