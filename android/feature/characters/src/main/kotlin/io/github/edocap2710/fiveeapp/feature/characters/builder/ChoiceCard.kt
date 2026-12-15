package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import io.github.edocap2710.fiveeapp.feature.characters.label
import io.github.edocap2710.fiveeapp.feature.characters.qualifier
import io.github.edocap2710.fiveeapp.feature.characters.title

/**
 * One choice: its title, where it comes from and how many to pick, its options (chips for short lists of
 * words, rows with a link to the compendium entry for entries), what is still missing and the rules
 * problems of its picks.
 */
@Composable
internal fun ChoiceCard(
    spec: ChoiceSpec,
    state: BuilderUiState,
    actions: BuilderActions,
    modifier: Modifier = Modifier,
) {
    val selected = state.selections[spec.id].orEmpty()
    val remaining = state.remaining(spec.id)
    val repeated = state.repeatedSpells(spec)
    val options = state.optionsOf(spec)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            ChoiceHeader(spec, remaining)
            when {
                spec.topic == ChoiceTopic.Gold -> {
                    GoldPicker(spec, selected.firstOrNull(), actions.onRollGold)
                }

                options.isEmpty() && state.waitsForSpellbook(spec) -> {
                    Hint(stringResource(R.string.builder_spellbook_first), Modifier.padding(horizontal = 16.dp))
                }

                // A fighter who becomes a wizard may have none of the skills a Scholar can be an expert in.
                options.isEmpty() && spec.topic == ChoiceTopic.Expertise && spec.options.isNotEmpty() -> {
                    val skills = spec.options.map { it.label() }.joinToString(", ")
                    Hint(
                        stringResource(R.string.builder_problem_expertise, skills),
                        Modifier.padding(horizontal = 16.dp),
                    )
                }

                options.isEmpty() -> {
                    Hint(
                        stringResource(R.string.builder_no_options),
                        Modifier.padding(horizontal = 16.dp),
                    )
                }

                options.all { it.entryId == null && it.items.isEmpty() } -> {
                    OptionChips(
                        spec,
                        options,
                        selected,
                        actions,
                    )
                }

                else -> {
                    OptionRows(spec, options, selected, actions, state.alreadyKnown(spec), complete = remaining == 0)
                }
            }
            repeated.forEach { (id, sources) ->
                val name = options.firstOrNull { it.value == id }?.label() ?: EntryId(id).fallbackName()
                Text(
                    stringResource(R.string.level_spell_twice, name, sources.joinToString(", ")),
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
    }
}

@Composable
private fun ChoiceHeader(
    spec: ChoiceSpec,
    remaining: Int,
) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(spec.title(), style = MaterialTheme.typography.titleMedium)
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
                    stringResource(R.string.builder_from_source, spec.sourceName),
                    spec.qualifier,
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

/**
 * Rows with a check box (several picks) or a radio button (one), the source book and a link to the entry. A
 * long list whose picks are all made shows only them, until the player asks for the rest or takes one
 * back: a step can hold several lists of dozens of options.
 */
@Composable
private fun OptionRows(
    spec: ChoiceSpec,
    options: List<ChoiceOption>,
    selected: List<String>,
    actions: BuilderActions,
    known: Set<String>,
    complete: Boolean,
) {
    var showAll by rememberSaveable(spec.id.value, complete) { mutableStateOf(false) }
    val collapsed = complete && !showAll && options.size > FILTER_THRESHOLD
    var filter by rememberSaveable(spec.id.value) { mutableStateOf("") }
    var spellLevel by rememberSaveable(spec.id.value) { mutableStateOf<Int?>(null) }
    val spellLevels = options.mapNotNull { it.spellLevel }.distinct().sorted()
    if (spellLevels.size > 1 && !collapsed) {
        SpellLevelChips(spellLevels, spellLevel, { spellLevel = it })
    }
    if (options.size > FILTER_THRESHOLD && !collapsed) {
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            label = { Text(stringResource(R.string.builder_filter)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
    val labelled = options.map { it to it.label() }
    val matching =
        labelled.filter { (option, label) ->
            val matches = label.contains(filter.trim(), ignoreCase = true)
            option.value in selected || (!collapsed && matches && spellLevel in setOf(null, option.spellLevel))
        }
    // A caster of high level has hundreds of spells to pick from: the rest comes when asked for.
    val shown = if (showAll) matching else matching.take(maxOf(FIRST_ROWS, selected.size))
    shown.forEach { (option, label) ->
        val picked = option.value in selected
        val alreadyKnown = option.value in known
        val enabled = picked || (!alreadyKnown && (spec.count == 1 || selected.size < spec.count))
        val rowModifier =
            if (spec.count == 1) {
                Modifier.selectable(
                    picked,
                    enabled = enabled,
                    role = Role.RadioButton,
                ) { actions.onToggleOption(spec, option.value) }
            } else {
                Modifier.toggleable(
                    picked,
                    enabled = enabled,
                    role = Role.Checkbox,
                ) { actions.onToggleOption(spec, option.value) }
            }
        Row(
            rowModifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (spec.count == 1) {
                RadioButton(selected = picked, onClick = null, enabled = enabled, modifier = Modifier.padding(12.dp))
            } else {
                Checkbox(
                    checked = picked,
                    onCheckedChange = null,
                    enabled = enabled,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                val details =
                    if (alreadyKnown) {
                        stringResource(
                            R.string.builder_already_known,
                        )
                    } else {
                        optionDetails(option) ?: option.detail?.takeIf { option.spellLevel != null }
                    }
                details?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            option.source?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            option.entryId?.let { id -> InfoButton(label, { actions.onOpenEntry(id) }) }
        }
    }
    if (collapsed || shown.size < matching.size) {
        TextButton(onClick = { showAll = true }, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.builder_show_all))
        }
    }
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

/** Option lists longer than this get a filter field. */
private const val FILTER_THRESHOLD = 12

/** Rows shown of a long list until the player filters it or asks for the rest. */
private const val FIRST_ROWS = 60
