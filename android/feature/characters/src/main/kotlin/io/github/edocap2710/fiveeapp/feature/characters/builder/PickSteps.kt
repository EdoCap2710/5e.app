package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.sourcesLabel
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.labelRes

/** Step 1: the first class, and its subclass when the class picks it at level 1. */
@Composable
internal fun ClassStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val selected = state.classId
    val hitDie =
        selected?.let {
            state.rules.catalog.classes[it]
                ?.hitDie
                ?.sides
        }
    PickList(
        step = BuilderStep.Class,
        items = state.classes,
        selected = selected,
        onSelect = actions.onSelectClass,
        onOpenEntry = actions.onOpenEntry,
        selectedSubtitle = hitDie?.let { stringResource(R.string.builder_hit_die, it) },
    ) {
        if (state.needsSubclass) {
            item(key = "subclass-header") {
                SectionTitle(stringResource(R.string.builder_subclass), Modifier.padding(top = 12.dp))
                Text(
                    stringResource(R.string.builder_subclass_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            pickRows(
                state.subclasses,
                state.subclassId,
                actions.onSelectSubclass,
                actions.onOpenEntry,
                keyPrefix = "subclass",
            )
        }
    }
}

/** Step 2: the species (a lineage or subrace when it has some), and its size when it offers several. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeciesStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    PickList(
        step = BuilderStep.Species,
        items = state.species,
        selected = state.speciesId,
        onSelect = actions.onSelectSpecies,
        onOpenEntry = actions.onOpenEntry,
    ) {
        if (state.sizes.isNotEmpty()) {
            item(key = "size") {
                SectionTitle(stringResource(R.string.builder_size), Modifier.padding(top = 12.dp))
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.sizes.sortedBy { it.ordinal }.forEach { size ->
                        FilterChip(
                            selected = state.size == size,
                            onClick = { actions.onSelectSize(size) },
                            label = { Text(stringResource(size.labelRes)) },
                        )
                    }
                }
            }
        }
    }
}

/** Step 3: the background. */
@Composable
internal fun BackgroundStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    PickList(
        step = BuilderStep.Background,
        items = state.backgrounds,
        selected = state.backgroundId,
        onSelect = actions.onSelectBackground,
        onOpenEntry = actions.onOpenEntry,
    )
}

/**
 * A filterable list of entries to pick one from. The picked row is highlighted, shows [selectedSubtitle]
 * and is followed by [after], its follow-up picks (subclass, size), so they appear where the player tapped;
 * coming back to the step scrolls to it.
 */
@Composable
internal fun PickList(
    step: BuilderStep,
    items: List<PickItem>,
    selected: String?,
    onSelect: (EntryId) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    selectedSubtitle: String? = null,
    after: LazyListScope.() -> Unit = {},
) {
    // Keyed by the step: the steps share this composable at the same place, and each has its own filter.
    var filter by rememberSaveable(step) { mutableStateOf("") }
    val shown = if (filter.isBlank()) items else items.filter { it.name.contains(filter.trim(), ignoreCase = true) }
    val index = shown.indexOfFirst { it.id.value == selected }
    val listState = key(step) { rememberLazyListState() }
    LaunchedEffect(step) {
        // The filter field comes first.
        if (index >= 0) listState.scrollToItem(index + 1)
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "filter") {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                label = { Text(stringResource(R.string.builder_filter)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (index < 0) {
            pickRows(shown, selected, onSelect, onOpenEntry, keyPrefix = "all")
        } else {
            pickRows(shown.take(index), selected, onSelect, onOpenEntry, keyPrefix = "all", total = shown.size)
            item(key = "picked") {
                val picked = shown[index]
                PickRow(picked, true, RowPosition.of(index, shown.size), onSelect, onOpenEntry, selectedSubtitle)
            }
            after()
            pickRows(
                shown.drop(index + 1),
                selected,
                onSelect,
                onOpenEntry,
                keyPrefix = "all",
                offset = index + 1,
                total = shown.size,
            )
        }
    }
}

private fun LazyListScope.pickRows(
    items: List<PickItem>,
    selected: String?,
    onSelect: (EntryId) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    keyPrefix: String,
    offset: Int = 0,
    total: Int = items.size,
) {
    itemsIndexed(items, key = { _, item -> "$keyPrefix-${item.id.value}" }) { index, item ->
        PickRow(item, item.id.value == selected, RowPosition.of(offset + index, total), onSelect, onOpenEntry)
    }
}

@Composable
private fun PickRow(
    item: PickItem,
    selected: Boolean,
    position: RowPosition,
    onSelect: (EntryId) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    subtitle: String? = null,
) {
    EntryListRow(
        title = item.name,
        onClick = { onSelect(item.id) },
        position = position,
        subtitle = subtitle,
        source = sourcesLabel(item.sources),
        selected = selected,
        trailing = { InfoButton(item.name, { onOpenEntry(item.id) }, Modifier.align(Alignment.CenterVertically)) },
    )
}

/** Opens the compendium entry of an option. */
@Composable
internal fun InfoButton(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.builder_open_entry, name))
    }
}

@Composable
internal fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}
