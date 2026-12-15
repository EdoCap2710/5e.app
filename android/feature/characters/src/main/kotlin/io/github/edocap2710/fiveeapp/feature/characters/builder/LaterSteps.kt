package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.abilityModifier
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.coinsLabel
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.label
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.signed

/** Step 5: skills, expertise, tools, languages, fighting style and other level-1 options, origin feat choices. */
@Composable
internal fun ChoicesStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val choices = state.choicesOf(BuilderStep.Choices)
    val listState = rememberLazyListState()
    KeepCompletedInView(listState, choices, state, firstCard = 0)
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
        if (choices.isEmpty()) item { Hint(stringResource(R.string.builder_no_choices), Modifier.padding(16.dp)) }
        choiceCards(choices, state, actions)
    }
}

/** Step 6: the starting equipment options (or 2014 starting gold) and what they add up to. */
@Composable
internal fun EquipmentStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val choices = state.choicesOf(BuilderStep.Equipment)
    val listState = rememberLazyListState()
    KeepCompletedInView(listState, choices, state, firstCard = 0)
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
        if (choices.isEmpty()) item { Hint(stringResource(R.string.builder_no_choices), Modifier.padding(16.dp)) }
        choiceCards(choices, state, actions)
        item(key = "inventory") {
            SectionTitle(stringResource(R.string.builder_your_equipment), Modifier.padding(top = 12.dp))
            val lines = state.rules.inventory.filterNot { it.unpicked }
            if (lines.isEmpty() && state.rules.coinsCp == 0) {
                Hint(stringResource(R.string.builder_no_equipment), Modifier.padding(horizontal = 16.dp))
            }
            lines.forEach { line ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val label = line.label()
                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    line.entryId?.let { id -> InfoButton(label, { actions.onOpenEntry(id) }) }
                }
            }
            if (state.rules.coinsCp > 0) {
                Text(
                    stringResource(R.string.builder_coins, coinsLabel(state.rules.coinsCp)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** Step 7: cantrips and level-1 spells of the class's list, spells of the species, background and feats. */
@Composable
internal fun SpellsStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val choices = state.choicesOf(BuilderStep.Spells)
    val listState = rememberLazyListState()
    KeepCompletedInView(listState, choices, state, firstCard = if (state.rules.grantedSpells.isEmpty()) 1 else 2)
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "casting") { CastingSummary(state) }
        if (state.rules.grantedSpells.isNotEmpty()) {
            item(key = "granted") {
                SectionTitle(stringResource(R.string.builder_granted_spells), Modifier.padding(top = 8.dp))
                state.rules.grantedSpells.distinctBy { it.spellId }.forEach { granted ->
                    val name = state.rules.entries[granted.spellId]?.name ?: granted.spellId.fallbackName()
                    val source = state.rules.entries[granted.sourceId]?.name ?: granted.sourceId.fallbackName()
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(R.string.builder_from_source, source),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        InfoButton(name, { actions.onOpenEntry(granted.spellId) })
                    }
                }
            }
        }
        choiceCards(choices, state, actions)
    }
}

/** Spellcasting ability, save DC and attack bonus of the class, and the 2014 daily preparation. */
@Composable
private fun CastingSummary(state: BuilderUiState) {
    val sheet = state.evaluation?.sheet ?: return
    sheet.spellcasting.forEach { line ->
        Hint(
            stringResource(
                R.string.builder_spellcasting,
                stringResource(line.ability.labelRes),
                line.saveDc.value,
                signed(line.attackBonus.value),
            ),
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
    // 2014 clerics and druids prepare from their whole list each day: there is nothing to pick here.
    val classId = state.classId ?: return
    val classDefinition = state.rules.catalog.classes[classId] ?: return
    val casting = classDefinition.spellcasting ?: return
    val picksSpells =
        state.rules.choices.any {
            it.sourceId.value == classId && it.step == BuilderStep.Spells &&
                it.topic != ChoiceTopic.Cantrips
        }
    val castsAlready = sheet.spellcasting.any { it.classId == classId }
    if (state.edition == RulesEdition.Edition2014 && castsAlready && !picksSpells) {
        val score = sheet.abilities[casting.ability]?.score?.value ?: return
        // Clerics and druids add their level, artificers half of it.
        val divisor = if (casting.progression == CasterProgression.Full) 1 else 2
        val prepared = maxOf(1, abilityModifier(score) + sheet.characterLevel / divisor)
        Hint(
            pluralStringResource(R.plurals.builder_prepared_daily, prepared, prepared),
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

/**
 * A long choice folds up when its last pick is made ([ChoiceCard]). Its card is then shorter than what was
 * scrolled past, and the list would land beyond the next choice: go to the top of the folded card instead.
 */
@Composable
private fun KeepCompletedInView(
    listState: LazyListState,
    choices: List<ChoiceSpec>,
    state: BuilderUiState,
    firstCard: Int,
) {
    val complete = choices.filter { state.remaining(it.id) == 0 }.map { it.id }.toSet()
    val before = remember { mutableStateOf(complete) }
    SideEffect {
        val folded = choices.indexOfFirst { it.id in complete && it.id !in before.value }
        before.value = complete
        val card = folded + firstCard
        if (folded >= 0 && listState.firstVisibleItemIndex == card) listState.requestScrollToItem(card)
    }
}

private fun LazyListScope.choiceCards(
    choices: List<ChoiceSpec>,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    items(choices, key = { it.id.value }) { spec ->
        ChoiceCard(spec, state, actions, Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

/** Step 8: the name, what is still to decide (each opens its step) and the rules problems left. */
@Composable
internal fun DetailsStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val pending =
        state.evaluation?.pending.orEmpty().mapNotNull { pending ->
            pendingText(pending, state)?.let {
                it to
                    pendingStep(pending, state)
            }
        }
    val problems =
        state.evaluation
            ?.problems
            .orEmpty()
            .filter { it.choiceId == null }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "name") {
            OutlinedTextField(
                value = state.name,
                onValueChange = actions.onNameChange,
                label = { Text(stringResource(R.string.characters_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        item(key = "pending-title") {
            SectionTitle(stringResource(R.string.builder_still_to_decide), Modifier.padding(top = 8.dp))
            if (pending.isEmpty()) {
                Hint(
                    stringResource(R.string.builder_all_decided),
                    Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        items(pending, key = { it.first }) { (text, step) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { actions.onStep(step) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(step.labelRes))
            }
        }
        if (problems.isNotEmpty()) {
            item(key = "problems") {
                SectionTitle(stringResource(R.string.builder_problems), Modifier.padding(top = 8.dp))
                problems.forEach { problem ->
                    Text(
                        problemText(problem, state),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
