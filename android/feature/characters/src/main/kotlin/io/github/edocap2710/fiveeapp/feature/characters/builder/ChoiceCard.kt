package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.chooseLabel
import io.github.edocap2710.fiveeapp.feature.characters.coinsLabel
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.hint
import io.github.edocap2710.fiveeapp.feature.characters.label
import io.github.edocap2710.fiveeapp.feature.characters.qualifier
import io.github.edocap2710.fiveeapp.feature.characters.readable
import io.github.edocap2710.fiveeapp.feature.characters.swapped
import io.github.edocap2710.fiveeapp.feature.characters.title

/**
 * The choices of a step. Each is a card: its title, where it comes from and how many to pick, its options
 * (chips for short lists of words, rows with what they do for entries), what is still missing and the rules
 * problems of its picks. The rows are lazy items of their own, and a feat that opens choices is explained
 * before the first of them.
 */
internal fun LazyListScope.choiceCards(
    choices: List<ChoiceSpec>,
    state: BuilderUiState,
    actions: BuilderActions,
    labelOf: (ChoiceOption) -> String = { it.name ?: it.value },
) {
    items(state.choiceItems(choices, labelOf), key = { it.key }, contentType = { it::class }) { item ->
        when (item) {
            is ChoiceItem.Giver -> {
                val name = state.rules.entries[item.id]?.name ?: item.id.fallbackName()
                val source =
                    state
                        .sourceOf(
                            item.id,
                        )?.let { stringResource(R.string.builder_from_source, it.readable()) }
                EntryRow(name.readable(), item.id, item.key, state, actions, Modifier.padding(top = 8.dp), source)
            }

            is ChoiceItem.Head -> {
                ChoiceHead(item, state, actions)
            }

            is ChoiceItem.Option -> {
                CardSegment { ChoiceOptionRow(item, state, actions) }
            }

            is ChoiceItem.Foot -> {
                CardSegment(last = true) {
                    ListFoot(item.group, item.hasMore, actions)
                    ChoiceNotes(item.spec, state)
                }
            }
        }
    }
}

/**
 * A piece of a card whose rows are separate lazy items: the first and the last one have the card's corners and
 * the space around it.
 */
@Composable
internal fun CardSegment(
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val corners = MaterialTheme.shapes.medium
    val square = CornerSize(0.dp)
    val shape =
        remember(corners, first, last) {
            corners.copy(
                topStart = if (first) corners.topStart else square,
                topEnd = if (first) corners.topEnd else square,
                bottomStart = if (last) corners.bottomStart else square,
                bottomEnd = if (last) corners.bottomEnd else square,
            )
        }
    // Not a Surface: a long list draws dozens of these while it scrolls.
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = if (first) 6.dp else 0.dp, bottom = if (last) 6.dp else 0.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(top = if (first) 12.dp else 0.dp, bottom = if (last) 12.dp else 0.dp),
        content = content,
    )
}

/** The top of the card: the title and what narrows the list, or the whole choice when it is not a list of rows. */
@Composable
private fun ChoiceHead(
    item: ChoiceItem.Head,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val spec = item.spec
    val options = state.optionsOf(spec)
    CardSegment(first = true) {
        ChoiceHeader(spec, state.remaining(spec.id))
        spec.hint?.let { Hint(stringResource(it), Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) }
        when {
            item.list != null -> {
                ListFilters(item.list, actions)
            }

            spec.topic == ChoiceTopic.Gold -> {
                GoldPicker(spec, state.selections[spec.id]?.firstOrNull(), actions.onRollGold)
            }

            options.isEmpty() && state.waitsForSpellbook(spec) -> {
                Hint(stringResource(R.string.builder_spellbook_first), Modifier.padding(horizontal = 16.dp))
            }

            // A fighter who becomes a wizard may have none of the skills a Scholar can be an expert in.
            options.isEmpty() && spec.topic == ChoiceTopic.Expertise && spec.options.isNotEmpty() -> {
                val skills = spec.options.map { it.label() }.joinToString(", ")
                Hint(stringResource(R.string.builder_problem_expertise, skills), Modifier.padding(horizontal = 16.dp))
            }

            options.isEmpty() -> {
                Hint(stringResource(R.string.builder_no_options), Modifier.padding(horizontal = 16.dp))
            }

            else -> {
                OptionChips(spec, options, state.selections[spec.id].orEmpty(), actions)
            }
        }
    }
}

/** The spells the picks of [spec] repeat and the rules they break. */
@Composable
private fun ChoiceNotes(
    spec: ChoiceSpec,
    state: BuilderUiState,
) {
    state.repeatedSpells(spec).forEach { (id, sources) ->
        val name = state.optionsOf(spec).firstOrNull { it.value == id }?.label() ?: EntryId(id).fallbackName()
        Text(
            stringResource(R.string.level_spell_twice, name, sources.joinToString(", ") { it.readable() }),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
    }
    state.problemsOf(spec.id).forEach { problem ->
        Text(
            problemText(problem, state),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ChoiceHeader(
    spec: ChoiceSpec,
    remaining: Int,
) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val swapped = spec.swapped
            val title = swapped?.let { stringResource(R.string.choice_in_place_of, it.label()) } ?: spec.title()
            Text(title, style = MaterialTheme.typography.titleMedium)
            val amount =
                if (spec.topic ==
                    ChoiceTopic.AbilityIncrease
                ) {
                    stringResource(R.string.builder_increase_each, spec.amount)
                } else {
                    null
                }
            Text(
                listOfNotNull(
                    // The title says what goes: here is what comes.
                    swapped?.let { spec.title() },
                    stringResource(R.string.builder_from_source, spec.sourceName.readable()),
                    spec.qualifier,
                    spec.insteadOf?.takeIf { !spec.optional }?.let {
                        stringResource(R.string.choice_already_have, it.label())
                    },
                    if (spec.optional) stringResource(R.string.level_optional) else chooseLabel(spec.count),
                    amount,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (remaining > 0) {
            Text(
                pluralStringResource(R.plurals.builder_remaining, remaining, remaining),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionChips(
    spec: ChoiceSpec,
    options: List<ChoiceOption>,
    selected: List<String>,
    actions: BuilderActions,
) {
    FlowRow(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val picked = option.value in selected
            FilterChip(
                selected = picked,
                onClick = { actions.onToggleOption(spec, option.value) },
                enabled = picked || spec.count == 1 || selected.size < spec.count,
                label = { Text(option.label()) },
            )
        }
    }
}

/** The fields that narrow a long list of options: the level of spells, then their name. */
@Composable
internal fun ListFilters(
    list: OptionList,
    actions: BuilderActions,
) {
    if (list.spellLevels.isNotEmpty()) {
        SpellLevelChips(list.spellLevels, list.view.spellLevel) { actions.onFilterSpellLevel(list.key, it) }
    }
    if (list.hasFilter) {
        OutlinedTextField(
            value = list.view.filter,
            onValueChange = { actions.onFilterOptions(list.key, it) },
            label = { Text(stringResource(R.string.builder_filter)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

/** Asks for the rest of the list [key] when it shows only a part. */
@Composable
internal fun ListFoot(
    key: String,
    hasMore: Boolean,
    actions: BuilderActions,
) {
    if (!hasMore) return
    TextButton(onClick = { actions.onShowAllOptions(key) }, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(stringResource(R.string.builder_show_all))
    }
}

/** An option of a choice: an entry, a package of equipment or an option of a feature. */
@Composable
private fun ChoiceOptionRow(
    item: ChoiceItem.Option,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val (spec, list, option) = item
    val part = spec.partOf(option)
    val replaces = option.replaces
    val detail =
        when {
            option.value in list.known && !list.isPicked(option) -> stringResource(R.string.builder_already_known)
            replaces != null -> stringResource(R.string.choice_replaces, replaces)
            spec.raisesKnown && state.becomesExpertise(option) -> stringResource(R.string.choice_becomes_expertise)
            else -> optionDetails(option) ?: option.detail?.takeIf { option.spellLevel != null }
        }
    OptionRow(
        name = option.label(),
        actions =
            OptionRowActions(
                onPick = { actions.onToggleOption(spec, option.value) },
                onOpenEntry = actions.onOpenEntry,
                onToggleText = actions.onToggleText,
            ),
        entryId = option.entryId ?: part?.id,
        explanation = part?.let { state.explanation(item.key, it) },
        edition = state.edition,
        detail = detail,
        source = option.source,
        control = if (spec.count == 1) OptionControl.Radio else OptionControl.Checkbox,
        picked = list.isPicked(option),
        enabled = list.isEnabled(option),
    )
}

/** Filters a list of spells by spell level; tapping the selected one shows them all. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpellLevelChips(
    levels: List<Int>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    FlowRow(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        levels.forEach { level ->
            FilterChip(
                selected = level == selected,
                onClick = { onSelect(level.takeUnless { it == selected }) },
                label = {
                    Text(
                        if (level == 0) {
                            stringResource(R.string.builder_topic_cantrips)
                        } else {
                            stringResource(R.string.level_spell_level, level)
                        },
                    )
                },
            )
        }
    }
}

/** The contents of an equipment option. */
@Composable
private fun optionDetails(option: ChoiceOption): String? {
    val coins = option.coinsCp.takeIf { it > 0 }?.let { coinsLabel(it) }
    return (option.items.map { it.label() } + listOfNotNull(coins)).joinToString(", ").ifEmpty { null }
}

/** 2014 starting gold: roll the class's dice, the result in gold pieces. */
@Composable
private fun GoldPicker(
    spec: ChoiceSpec,
    gold: String?,
    onRoll: (ChoiceSpec) -> Unit,
) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            gold?.toIntOrNull()?.let { stringResource(R.string.characters_coins_gp, it) } ?: "—",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = { onRoll(spec) }) {
            Text(stringResource(R.string.builder_roll_gold, spec.label.orEmpty()))
        }
    }
}
