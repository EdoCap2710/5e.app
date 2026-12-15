package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.PointBuy
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.StandardArray
import io.github.edocap2710.fiveeapp.core.rules.abilityModifier
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.signed

/**
 * Step 4: the base scores by the chosen method, then the increases (2024: the background's +2/+1 or
 * +1/+1/+1; 2014: the species'), and the resulting score and modifier of each ability.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AbilitiesStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val draft = state.abilities
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "methods") {
            FlowRow(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AbilityScoreMethod.entries.forEach { method ->
                    FilterChip(
                        selected = draft.method == method,
                        onClick = { actions.onScoreMethod(method) },
                        label = { Text(stringResource(method.labelRes)) },
                    )
                }
            }
            MethodHint(draft, actions.onRoll)
        }
        items(Ability.entries, key = { it.id }) { ability ->
            AbilityRow(ability, state, actions)
        }
        if (state.edition == RulesEdition.Edition2024 && state.backgroundAbilities.isNotEmpty()) {
            item(key = "background") { BackgroundIncreases(state, actions) }
        }
        if (state.speciesIncreases.isNotEmpty()) {
            item(key = "species") { SpeciesIncreases(state) }
        }
        val increases = state.choicesOf(BuilderStep.Abilities)
        items(increases, key = { it.id.value }) { spec ->
            ChoiceCard(spec, state, actions, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
    }
}

private val AbilityScoreMethod.labelRes: Int
    get() =
        when (this) {
            AbilityScoreMethod.StandardArray -> R.string.builder_method_standard
            AbilityScoreMethod.PointBuy -> R.string.builder_method_point_buy
            AbilityScoreMethod.Rolled -> R.string.builder_method_roll
            AbilityScoreMethod.Manual -> R.string.builder_method_manual
        }

@Composable
private fun MethodHint(
    draft: AbilityDraft,
    onRoll: () -> Unit,
) {
    val modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    when (draft.method) {
        AbilityScoreMethod.StandardArray -> {
            Hint(stringResource(R.string.builder_standard_hint, StandardArray.scores.joinToString(", ")), modifier)
        }

        AbilityScoreMethod.PointBuy -> {
            Text(
                stringResource(R.string.builder_points_left, draft.pointsLeft, PointBuy.BUDGET),
                style = MaterialTheme.typography.titleSmall,
                color =
                    if (draft.pointsLeft ==
                        0
                    ) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                modifier = modifier,
            )
        }

        AbilityScoreMethod.Rolled -> {
            Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                Hint(stringResource(R.string.builder_roll_hint), Modifier.weight(1f))
                Button(onClick = onRoll) {
                    Text(stringResource(if (draft.rolls.isEmpty()) R.string.builder_roll else R.string.builder_reroll))
                }
            }
        }

        AbilityScoreMethod.Manual -> {
            Hint(stringResource(R.string.builder_manual_hint), modifier)
        }
    }
}

@Composable
internal fun Hint(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** One ability: the base score control of the method, the increases and the final score with its modifier. */
@Composable
private fun AbilityRow(
    ability: Ability,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val draft = state.abilities
    val base = draft.scores()?.get(ability)
    val final =
        state.evaluation
            ?.sheet
            ?.abilities
            ?.get(ability)
            ?.score
            ?.value
    val increase = if (base != null && final != null) final - base else 0
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(ability.labelRes),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            BaseScoreControl(ability, draft, actions)
            Text(
                text = if (increase != 0) signed(increase) else "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 32.dp),
            )
            Text(
                text = final?.takeIf { base != null }?.let { "$it (${signed(abilityModifier(it))})" } ?: "—",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 72.dp),
            )
        }
    }
}

@Composable
private fun BaseScoreControl(
    ability: Ability,
    draft: AbilityDraft,
    actions: BuilderActions,
) {
    val name = stringResource(ability.labelRes)
    when (draft.method) {
        AbilityScoreMethod.StandardArray -> {
            ValueMenu(
                current = draft.standard.getValue(ability).toString(),
                options = StandardArray.scores.map { it.toString() },
                description = name,
                onPick = { index -> actions.onStandardScore(ability, StandardArray.scores[index]) },
            )
        }

        AbilityScoreMethod.PointBuy -> {
            Stepper(
                draft.pointBuy.getValue(ability),
                name,
                { actions.onPointBuy(ability, -1) },
                { actions.onPointBuy(ability, 1) },
            )
        }

        AbilityScoreMethod.Manual -> {
            Stepper(draft.manual.getValue(ability), name, {
                actions.onManualScore(ability, -1)
            }, { actions.onManualScore(ability, 1) })
        }

        AbilityScoreMethod.Rolled -> {
            if (draft.rolls.isNotEmpty()) {
                ValueMenu(
                    current = draft.rolled[ability]?.let { draft.rolls[it].total.toString() } ?: "—",
                    options =
                        draft.rolls.map { roll ->
                            if (roll.dice.isEmpty()) {
                                roll.total.toString()
                            } else {
                                stringResource(R.string.builder_roll_dice, roll.total, roll.dice.joinToString(" "))
                            }
                        },
                    description = name,
                    onPick = { index -> actions.onAssignRoll(ability, index) },
                )
            }
        }
    }
}

@Composable
private fun ValueMenu(
    current: String,
    options: List<String>,
    description: String,
    onPick: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(current)
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = stringResource(R.string.builder_pick_score, description),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        expanded = false
                        onPick(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun Stepper(
    value: Int,
    description: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDecrease) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.builder_decrease, description),
            )
        }
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.widthIn(min = 24.dp),
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = onIncrease) {
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.builder_increase, description),
            )
        }
    }
}

/** 2024: +2 and +1, or +1 to all three, among the background's abilities. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundIncreases(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val draft = state.increases
    val options = Ability.entries.filter { it in state.backgroundAbilities }
    Column(Modifier.padding(top = 12.dp)) {
        SectionTitle(stringResource(R.string.builder_background_increases))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IncreaseMode.entries.forEach { mode ->
                FilterChip(
                    selected = draft.mode == mode,
                    onClick = { actions.onIncreaseMode(mode) },
                    label = {
                        Text(
                            stringResource(
                                if (mode == IncreaseMode.PlusTwoPlusOne) {
                                    R.string.builder_increase_two_one
                                } else {
                                    R.string.builder_increase_three
                                },
                            ),
                        )
                    },
                )
            }
        }
        if (draft.mode == IncreaseMode.PlusTwoPlusOne) {
            AbilityChips(
                stringResource(R.string.builder_plus_two),
                options,
                setOfNotNull(draft.plusTwo),
                actions.onPlusTwo,
            )
            AbilityChips(
                stringResource(R.string.builder_plus_one),
                options,
                setOfNotNull(draft.plusOne),
                actions.onPlusOne,
            )
        } else if (options.size > IncreaseDraft.THREE) {
            AbilityChips(stringResource(R.string.builder_plus_one), options, draft.threeOnes, actions.onOneOfThree)
        } else {
            Hint(
                stringResource(
                    R.string.builder_increase_three_hint,
                    options.map { stringResource(it.labelRes) }.joinToString(", "),
                ),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbilityChips(
    label: String,
    options: List<Ability>,
    selected: Set<Ability>,
    onSelect: (Ability) -> Unit,
) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.widthIn(min = 48.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { ability ->
                FilterChip(
                    selected = ability in selected,
                    onClick = { onSelect(ability) },
                    label = { Text(stringResource(ability.labelRes)) },
                )
            }
        }
    }
}

@Composable
private fun SpeciesIncreases(state: BuilderUiState) {
    Column(Modifier.padding(top = 12.dp)) {
        SectionTitle(stringResource(R.string.builder_species_increases))
        Hint(
            state.speciesIncreases.entries
                .map { (ability, amount) -> "${signed(amount)} ${stringResource(ability.labelRes)}" }
                .joinToString(", "),
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}
