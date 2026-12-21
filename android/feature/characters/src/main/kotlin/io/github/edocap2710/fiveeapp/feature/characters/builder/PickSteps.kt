package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.explain.EntryPart
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.ListSegment
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.sourcesLabel
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.rememberOptionLabels

/** Step 1: the first class, and its subclass when the class picks it at level 1. */
@Composable
internal fun ClassStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val selected = state.classId
    PickList(
        step = BuilderStep.Class,
        items = state.classes,
        selected = selected,
        onSelect = actions.onSelectClass,
        state = state,
        actions = actions,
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
            pickRows(PickRows(state.subclasses, state.subclassId, actions.onSelectSubclass, "subclass"), state, actions)
        }
        levelFeatures(state, actions)
    }
}

/** Step 2: the species (a lineage or subrace when it has some), and its size when it offers several. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeciesStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val labelOf = rememberOptionLabels()
    val feats = state.speciesFeats.size
    // The feats with their title, the sizes, the switch of the origin.
    val before = (if (feats == 0) 0 else feats + 1) + (if (state.sizes.isEmpty()) 0 else 1) + 1
    PickList(
        step = BuilderStep.Species,
        items = state.species,
        selected = state.speciesId,
        onSelect = actions.onSelectSpecies,
        state = state,
        actions = actions,
        cards = PickCards(state.originSwaps, before, labelOf),
    ) {
        receivedFeats(state.speciesFeats, state, actions)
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
        state.customOrigin?.let { choice ->
            item(key = "origin") { CustomOriginSwitch(choice, state, actions) }
            choiceCards(state.originSwaps, state, actions, labelOf)
        }
    }
}

/** 2014: turns Tasha's custom origin on, which offers the swaps that follow, or off again. */
@Composable
private fun CustomOriginSwitch(
    choice: ChoiceSpec,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val on = state.selections[choice.id].orEmpty().isNotEmpty()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .toggleable(on, role = Role.Switch) {
                actions.onToggleOption(choice, ChoiceTopic.CUSTOM_ORIGIN)
            }.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.choice_custom_origin), style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(R.string.choice_custom_origin_hint))
        }
        Switch(checked = on, onCheckedChange = null)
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
        state = state,
        actions = actions,
    ) {
        receivedFeats(state.backgroundFeats, state, actions)
        // The 2024 rules for backgrounds of older books, or one that gives a choice of feats.
        if (state.rules.choices.any { it.topic == ChoiceTopic.Feats && it.sourceId.value == state.backgroundId }) {
            item(key = "feat-hint") {
                val step = stringResource(BuilderStep.Choices.labelRes)
                Hint(stringResource(R.string.option_feat_hint, step), Modifier.padding(16.dp))
            }
        }
    }
}

/** The [feats] a species or a background gives without asking, with their text open. */
private fun LazyListScope.receivedFeats(
    feats: List<EntryId>,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    if (feats.isEmpty()) return
    item(key = "feats-title") {
        SectionTitle(stringResource(R.string.option_feat_received), Modifier.padding(top = 12.dp))
    }
    items(feats, key = { "received/${it.value}" }) { id ->
        EntryRow(entryName(id.value, state), id, "received/${id.value}", state, actions, opened = true)
    }
}

/** The features the class, and the subclass it already has, give at the level being decided. */
internal fun LazyListScope.levelFeatures(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val features = state.classFeatures
    if (features.isEmpty()) return
    item(key = "features-title") {
        val level = state.taken?.level ?: 1
        SectionTitle(stringResource(R.string.option_level_features, level), Modifier.padding(top = 12.dp))
    }
    items(features, key = { "features/${it.value}" }) { id ->
        val name = state.rules.featureLabels[FeatureId(id.value)]?.name ?: id.fallbackName()
        EntryRow(name, id, "features/${id.value}", state, actions)
    }
}

/**
 * A filterable list of entries to pick one from, each with what it gives. The picked row is highlighted and
 * followed by [after], its follow-up picks (subclass, size) and what comes with it, so
 * they appear where the player tapped; coming back to the step scrolls to it.
 */
@Composable
internal fun PickList(
    step: BuilderStep,
    items: List<PickItem>,
    selected: String?,
    onSelect: (EntryId) -> Unit,
    state: BuilderUiState,
    actions: BuilderActions,
    cards: PickCards = PickCards(),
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
    if (index >= 0) {
        // The filter and the rows up to the picked one come before.
        KeepCompletedInView(listState, cards.choices, state, firstCard = index + 2 + cards.before, cards.labelOf)
    }
    val rows = PickRows(shown, selected, onSelect, "all")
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
            pickRows(rows, state, actions)
        } else {
            pickRows(rows, state, actions, 0..index)
            after()
            pickRows(rows, state, actions, index + 1..shown.lastIndex)
        }
    }
}

/** The [choices] shown after the picked row, with [before] other lazy items between them and it. */
internal class PickCards(
    val choices: List<ChoiceSpec> = emptyList(),
    val before: Int = 0,
    val labelOf: (ChoiceOption) -> String = { it.name ?: it.value },
)

/** The rows of a list of entries to pick one from; [keyPrefix] tells them from those of another list. */
private class PickRows(
    val items: List<PickItem>,
    val selected: String?,
    val onSelect: (EntryId) -> Unit,
    val keyPrefix: String,
)

/** The [range] of [rows]: what follows the picked one parts them. */
private fun LazyListScope.pickRows(
    rows: PickRows,
    state: BuilderUiState,
    actions: BuilderActions,
    range: IntRange = rows.items.indices,
) {
    items(range.toList(), key = { "${rows.keyPrefix}-${rows.items[it].id.value}" }, contentType = { "pick" }) { index ->
        PickRow(rows, index, state, actions)
    }
}

@Composable
private fun PickRow(
    rows: PickRows,
    index: Int,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val item = rows.items[index]
    val picked = item.id.value == rows.selected
    // The text of a class is its features, level by level: they are shown once it is picked, all on its page.
    val explanation =
        if (item.id.kind == Kind.Class) {
            null
        } else {
            state.explanation("${rows.keyPrefix}-${item.id.value}", EntryPart(item.id))
        }
    ListSegment(RowPosition.of(index, rows.items.size)) {
        OptionRow(
            name = item.name,
            actions =
                OptionRowActions(
                    onPick = { rows.onSelect(item.id) },
                    onOpenEntry = actions.onOpenEntry,
                    onToggleText = actions.onToggleText,
                ),
            entryId = item.id,
            explanation = explanation,
            edition = state.edition,
            detail = if (item.id.kind == Kind.Class) classLine(item, state.classFacts[item.id]) else null,
            source = sourcesLabel(item.sources),
            control = OptionControl.Highlight,
            picked = picked,
        )
    }
}

/** What a class is about, for the ones of the core books, and its hit die and main abilities. */
@Composable
internal fun classLine(
    item: PickItem,
    facts: ClassFacts?,
): String? {
    val numbers =
        listOfNotNull(
            facts?.hitDie?.let { stringResource(R.string.builder_hit_die, it) },
            facts
                ?.abilities
                ?.map { stringResource(it.labelRes) }
                ?.joinToString(", ")
                ?.ifEmpty { null },
        )
    val about = classAbout[item.name.lowercase()]?.let { stringResource(it) }
    return listOfNotNull(about, numbers.joinToString(" · ").ifEmpty { null }).joinToString("\n").ifEmpty { null }
}

private val classAbout =
    mapOf(
        "artificer" to R.string.choice_class_artificer,
        "barbarian" to R.string.choice_class_barbarian,
        "bard" to R.string.choice_class_bard,
        "cleric" to R.string.choice_class_cleric,
        "druid" to R.string.choice_class_druid,
        "fighter" to R.string.choice_class_fighter,
        "monk" to R.string.choice_class_monk,
        "paladin" to R.string.choice_class_paladin,
        "ranger" to R.string.choice_class_ranger,
        "rogue" to R.string.choice_class_rogue,
        "sorcerer" to R.string.choice_class_sorcerer,
        "warlock" to R.string.choice_class_warlock,
        "wizard" to R.string.choice_class_wizard,
    )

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
