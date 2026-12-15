package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.rules.ImprovementSpec
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.ABILITY_SCORE_CAP
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.abilityModifier
import io.github.edocap2710.fiveeapp.core.ui.sourcesLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.label
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.signed

/** The levels after the first, each opening its own decisions, and the ways to add one or take the last back. */
@Composable
internal fun LevelsStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val open = state.pendingByLevel.map { it.first }.toSet()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "hint") {
            Hint(stringResource(R.string.level_levels_hint), Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        items((2..state.characterLevel).toList(), key = { it }) { level ->
            LevelRow(level, state, pending = level in open) { actions.onOpenLevel(level, BuilderStep.LevelClass) }
        }
        item(key = "actions") {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.characterLevel < MAX_CHARACTER_LEVEL) {
                    Button(onClick = actions.onGainLevel) {
                        Text(stringResource(R.string.level_gain, state.characterLevel + 1))
                    }
                }
                OutlinedButton(onClick = actions.onRemoveLastLevel) {
                    Text(stringResource(R.string.level_remove, state.characterLevel))
                }
            }
        }
    }
}

/** "Level 4 · Wizard 4", with the subclass or improvement taken there. */
@Composable
private fun LevelRow(
    level: Int,
    state: BuilderUiState,
    pending: Boolean,
    onClick: () -> Unit,
) {
    val taken = state.log.levels[level - 1]
    val definition = state.rules.catalog.classes[taken.classId]
    val subclass =
        state.log
            .subclassOf(taken.classId)
            ?.takeIf { definition?.subclassLevel == taken.level }
            ?.let { entryName(it, state) }
    val improvement =
        when (val improvement = state.log.improvementAt(taken)) {
            null -> null
            is Improvement.Feat -> entryName(improvement.featId.value, state)
            is Improvement.Increase -> increasesText(improvement.increases)
        }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            Modifier.clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.level_row, level, className(taken.classId, state), taken.level),
                    style = MaterialTheme.typography.bodyLarge,
                )
                listOfNotNull(subclass, improvement).takeIf { it.isNotEmpty() }?.let { Hint(it.joinToString(" · ")) }
                if (pending) {
                    Text(
                        stringResource(R.string.builder_still_to_decide),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.level_open, level),
            )
        }
    }
}

/** On the last step of the builder: go on to the next level, for characters that start above level 1. */
@Composable
internal fun GainLevel(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Hint(stringResource(R.string.level_gain_hint))
        OutlinedButton(onClick = actions.onGainLevel, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.level_gain, state.characterLevel + 1))
        }
    }
}

/** The class of the level, with what keeps the character out of the others, then its hit points. */
@Composable
internal fun LevelClassStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val selected = state.taken?.classId
    var showUnmet by rememberSaveable { mutableStateOf(false) }
    val (available, unavailable) =
        state.levelClasses.partition { it.unmet.isEmpty() || it.levels > 0 || it.item.id.value == selected }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "hit-points") { HitPoints(state, actions) }
        item(key = "class-title") {
            SectionTitle(stringResource(R.string.level_which_class), Modifier.padding(top = 8.dp))
        }
        items(available, key = { it.item.id.value }) { item ->
            ClassRow(item, item.item.id.value == selected, state, actions)
        }
        if (unavailable.isNotEmpty()) {
            item(key = "unmet-title") {
                TextButton(onClick = { showUnmet = !showUnmet }, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(stringResource(R.string.level_unmet_classes, unavailable.size))
                }
            }
        }
        if (showUnmet) {
            items(unavailable, key = { it.item.id.value }) { item -> ClassRow(item, false, state, actions) }
        }
    }
}

/** A class to take the level in: the ones the character has come with their level. */
@Composable
private fun ClassRow(
    item: LevelClassItem,
    selected: Boolean,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val enabled = selected || item.unmet.isEmpty()
    val problems =
        state.evaluation?.problems.orEmpty().filter {
            selected && it is RulesProblem.MulticlassPrerequisiteNotMet && it.classId == item.item.id.value
        }
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, enabled = enabled, role = Role.RadioButton) {
                actions.onSelectLevelClass(item.item.id)
            }.heightIn(min = 56.dp)
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.padding(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                item.item.name,
                style = MaterialTheme.typography.bodyLarge,
                color = nameColor(enabled),
            )
            val unmet = item.unmet.map { requirementText(it.className, it.requirement) }
            when {
                unmet.isNotEmpty() && item.levels == 0 -> {
                    Hint(stringResource(R.string.level_unmet, unmet.joinToString("; ")))
                }

                item.levels > 0 -> {
                    Hint(stringResource(R.string.level_class_from_to, item.levels, item.levels + 1))
                }

                else -> {
                    Hint(stringResource(R.string.level_new_class))
                }
            }
            problems.forEach { ProblemLine(it, state) }
        }
        Text(
            sourcesLabel(item.item.sources),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        InfoButton(item.item.name, { actions.onOpenEntry(item.item.id) })
    }
}

/** The colour of an option's name, dimmed when it cannot be picked. */
@Composable
private fun nameColor(enabled: Boolean): Color =
    with(MaterialTheme.colorScheme) { if (enabled) onSurface else onSurfaceVariant }

@Composable
private fun ProblemLine(
    problem: RulesProblem,
    state: BuilderUiState,
    modifier: Modifier = Modifier,
) {
    Text(
        problemText(problem, state),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = modifier,
    )
}

/** The hit points of the level: the die's fixed value, or a roll made here or at the table. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HitPoints(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val level = state.level ?: return
    val die: HitDie = state.taken?.let { state.rules.catalog.classes[it.classId] }?.hitDie ?: return
    val gain = state.log.gainAt(level)?.hitPoints ?: return
    val constitution =
        state.evaluation
            ?.sheet
            ?.abilities
            ?.get(Ability.Constitution)
            ?.modifier ?: 0
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.summary_hit_points),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    signed(hitPointsOf(gain, die.average, constitution)),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Hint(stringResource(R.string.level_hit_points_hint, die.sides, signed(constitution)))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = gain == HitPointGain.Average,
                    onClick = { actions.onHitPoints(HitPointGain.Average) },
                    label = { Text(stringResource(R.string.level_average, die.average)) },
                )
                FilterChip(
                    selected = gain is HitPointGain.Rolled,
                    onClick = actions.onRollHitPoints,
                    label = { Text(stringResource(R.string.level_roll, die.sides)) },
                )
                if (gain is HitPointGain.Rolled) RolledValue(gain.value, actions.onAdjustHitPoints)
            }
        }
    }
}

@Composable
private fun RolledValue(
    value: Int,
    onAdjust: (Int) -> Unit,
) {
    val name = stringResource(R.string.summary_hit_points)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onAdjust(-1) }) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.builder_decrease, name))
        }
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 24.dp),
        )
        IconButton(onClick = { onAdjust(1) }) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.builder_increase, name))
        }
    }
}

@Composable
internal fun SubclassStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    PickList(
        step = BuilderStep.Subclass,
        items = state.subclasses,
        selected = state.subclassId,
        onSelect = actions.onSelectSubclass,
        onOpenEntry = actions.onOpenEntry,
    )
}

/** An Ability Score Improvement: +2, +1 to two abilities, or a feat with the choices it asks for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ImprovementStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val slot = state.rules.improvements.firstOrNull { it.level == state.level } ?: return
    val draft = state.improvement
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "modes") {
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImprovementMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draft.mode == mode,
                        onClick = { actions.onImprovementMode(mode) },
                        label = { Text(stringResource(mode.labelRes)) },
                    )
                }
            }
        }
        if (draft.mode != ImprovementMode.Feat) {
            items(Ability.entries, key = { it.id }) { AbilityIncreaseRow(it, state, actions) }
        } else {
            item(key = "feats") { FeatList(slot, state, actions) }
            choiceCards(state.choicesOf(BuilderStep.Improvement), state, actions)
        }
        items(state.problemsOf(slot.slot)) { ProblemLine(it, state, Modifier.padding(horizontal = 16.dp)) }
    }
}

private val ImprovementMode.labelRes: Int
    get() =
        when (this) {
            ImprovementMode.PlusTwo -> R.string.level_plus_two
            ImprovementMode.TwoPlusOnes -> R.string.level_two_plus_ones
            ImprovementMode.Feat -> R.string.level_feat
        }

/** An ability to raise, with its score before and after; one that would go past 20 cannot be picked. */
@Composable
private fun AbilityIncreaseRow(
    ability: Ability,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val draft = state.improvement
    val score = state.scoresBefore[ability] ?: return
    val picked = ability in draft.abilities
    val enabled = picked || score + draft.mode.amount <= ABILITY_SCORE_CAP
    val after = if (picked) minOf(ABILITY_SCORE_CAP, score + draft.mode.amount) else score
    Surface(
        shape = MaterialTheme.shapes.medium,
        color =
            if (picked) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            Modifier
                .selectable(picked, enabled = enabled, role = Role.Checkbox) { actions.onImproveAbility(ability) }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(ability.labelRes),
                style = MaterialTheme.typography.bodyLarge,
                color = nameColor(enabled),
                modifier = Modifier.weight(1f),
            )
            Text(
                (if (picked) "$score → " else "") + "$after (${signed(abilityModifier(after))})",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** The feats the character qualifies for; once one is picked, only it, until the player asks for the rest. */
@Composable
private fun FeatList(
    slot: ImprovementSpec,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val picked = state.improvement.featId
    var open by rememberSaveable(picked) { mutableStateOf(picked == null) }
    var filter by rememberSaveable { mutableStateOf("") }
    val taken = state.featsTakenElsewhere(slot.slot)
    val gone = picked != null && slot.feats.none { it.value == picked }
    Column {
        if (open) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                label = { Text(stringResource(R.string.builder_filter)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (gone) {
            Text(
                stringResource(R.string.builder_problem_not_allowed, entryName(picked.orEmpty(), state)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        slot.feats
            .filter { it.value == picked || (open && it.name.orEmpty().contains(filter.trim(), ignoreCase = true)) }
            .forEach { feat ->
                val enabled = feat.value == picked || feat.value !in taken
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(feat.value == picked, enabled = enabled, role = Role.RadioButton) {
                            actions.onSelectFeat(feat.value)
                        }.heightIn(min = 48.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        feat.value == picked,
                        onClick = null,
                        enabled = enabled,
                        modifier = Modifier.padding(12.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(feat.label(), style = MaterialTheme.typography.bodyLarge)
                        if (!enabled) Hint(stringResource(R.string.builder_already_known))
                    }
                    feat.source?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    feat.entryId?.let { id -> InfoButton(feat.label(), { actions.onOpenEntry(id) }) }
                }
            }
        if (!open) {
            TextButton(onClick = { open = true }, modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(stringResource(R.string.builder_show_all))
            }
        }
    }
}

/** The name of an entry of the rules, from the content or readable from its id. */
internal fun entryName(
    id: String,
    state: BuilderUiState,
): String = state.rules.entries[EntryId(id)]?.name ?: EntryId(id).fallbackName()

/** "+2 Intelligence", "+1 Strength, +1 Constitution". */
@Composable
internal fun increasesText(increases: Map<Ability, Int>): String =
    increases.map { (ability, amount) -> "${signed(amount)} ${stringResource(ability.labelRes)}" }.joinToString(", ")

@PreviewLightDark
@Composable
private fun LevelClassStepPreview() {
    FiveeTheme(dynamicColor = false) { Surface { LevelClassStep(BuilderSamples.wizardLevel, BuilderActions()) } }
}

@Preview(widthDp = 720)
@Composable
private fun RecapStepPreview() {
    FiveeTheme(dynamicColor = false) { Surface { RecapStep(BuilderSamples.wizardLevel, BuilderActions()) } }
}
