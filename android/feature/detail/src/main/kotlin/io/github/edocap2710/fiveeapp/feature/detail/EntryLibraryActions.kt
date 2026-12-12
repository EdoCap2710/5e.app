package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.ui.component.TextInputDialog
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Top bar actions of a detail page: the star toggle and "add to collection". */
@Composable
internal fun RowScope.EntryLibraryActions(
    entryId: EntryId,
    // Keyed by id: the page can switch to another version of the entry in place.
    viewModel: EntryLibraryViewModel = koinViewModel(key = entryId.value, parameters = { parametersOf(entryId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    EntryLibraryActionButtons(
        state = state,
        onToggleFavorite = viewModel::onToggleFavorite,
        onAddToCollection = viewModel::onOpenPicker,
    )
    if (state.pickerVisible) {
        CollectionPickerSheet(
            collections = state.collections,
            onToggle = viewModel::onToggleCollection,
            onNewCollection = viewModel::onNewCollection,
            onDismiss = viewModel::onDismissPicker,
        )
    }
    if (state.createDialogVisible) {
        TextInputDialog(
            title = stringResource(R.string.detail_collection_new),
            label = stringResource(R.string.detail_collection_name),
            confirmLabel = stringResource(R.string.detail_collection_create),
            dismissLabel = stringResource(R.string.detail_cancel),
            onConfirm = viewModel::onCreateCollection,
            onDismiss = viewModel::onDismissCreateDialog,
        )
    }
}

@Composable
private fun RowScope.EntryLibraryActionButtons(
    state: EntryLibraryUiState,
    onToggleFavorite: () -> Unit,
    onAddToCollection: () -> Unit,
) {
    IconButton(onClick = onToggleFavorite) {
        if (state.isFavorite) {
            Icon(
                Icons.Filled.Star,
                contentDescription = stringResource(R.string.detail_favorite_remove),
                tint = MaterialTheme.colorScheme.primary,
            )
        } else {
            Icon(starBorderIcon, contentDescription = stringResource(R.string.detail_favorite_add))
        }
    }
    IconButton(onClick = onAddToCollection) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.detail_add_to_collection))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionPickerSheet(
    collections: List<CollectionChoice>,
    onToggle: (Long) -> Unit,
    onNewCollection: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Text(
                text = stringResource(R.string.detail_add_to_collection),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            )
            ListItem(
                onClick = onNewCollection,
                leadingContent = { Icon(Icons.Filled.Add, contentDescription = null) },
            ) {
                Text(stringResource(R.string.detail_collection_new))
            }
            if (collections.isEmpty()) {
                Text(
                    text = stringResource(R.string.detail_collections_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            LazyColumn {
                items(collections, key = { it.id }) { collection ->
                    ListItem(
                        onClick = { onToggle(collection.id) },
                        selected = collection.contains,
                        leadingContent = {
                            if (collection.contains) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = stringResource(R.string.detail_collection_contains),
                                )
                            }
                        },
                    ) {
                        Text(collection.name)
                    }
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun CollectionPickerSheetPreview() {
    FiveeTheme(dynamicColor = false) {
        CollectionPickerSheet(
            collections =
                listOf(
                    CollectionChoice(1, "My warlock", contains = true),
                    CollectionChoice(2, "Wizard", false),
                ),
            onToggle = {},
            onNewCollection = {},
            onDismiss = {},
        )
    }
}

/** The hollow star (Material "star_border"); the core icon set only has the filled one. */
private val starBorderIcon: ImageVector =
    ImageVector
        .Builder(
            name = "StarBorder",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData =
                addPathNodes(
                    "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03" +
                        "L22,9.24z" +
                        "M12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 " +
                        "-3.32,2.88 1,4.28L12,15.4z",
                ),
            fill = SolidColor(Color.Black),
        ).build()
