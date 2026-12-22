package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import kotlinx.serialization.Serializable
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Navigation 3 key of an entry's detail page. Other features reach it through a callback in `:app`. */
@Serializable
data class DetailKey(
    val entryId: EntryId,
) : NavKey

/**
 * Registers the detail destination as the detail pane of a list-detail scene; call it inside the
 * app's `entryProvider { }`.
 *
 * @param onOpenEntry a link was followed (already resolved to the visible reprint): push its detail.
 * @param onBack the up arrow was tapped.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.detailEntry(
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
) {
    entry<DetailKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
        DetailRoute(entryId = key.entryId, onOpenEntry = onOpenEntry, onBack = onBack)
    }
}

/** Shown in the detail pane of a wide window while no entry is open. */
@Composable
fun DetailPanePlaceholder(modifier: Modifier = Modifier) {
    ScreenPlaceholder(
        title = stringResource(R.string.detail_empty_title),
        message = stringResource(R.string.detail_empty_message),
        modifier = modifier,
    )
}

/** Koin bindings of the detail feature; add it to the app's module list. */
val detailModule =
    module {
        viewModel { params ->
            DetailViewModel(
                entryId = params.get(),
                repository = get(),
                preferences = get(),
                images = get(),
                subclassChoices = get(),
                recentEntries = get(),
                savedStateHandle = get(),
            )
        }
        viewModel { params -> EntryLibraryViewModel(entryId = params.get(), library = get()) }
    }
