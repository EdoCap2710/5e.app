package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.data.rules.GrantedSpell
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.abilityModifier
import io.github.edocap2710.fiveeapp.core.rules.inventory
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.coinsLabel
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.label
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.readable
import io.github.edocap2710.fiveeapp.feature.characters.rememberOptionLabels
import io.github.edocap2710.fiveeapp.feature.characters.signed

/** Step 5: skills, expertise, tools, languages, fighting style and other level-1 options, origin feat choices. */
@Composable
internal fun ChoicesStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val choices = state.choicesOf(BuilderStep.Choices)
    val listState = rememberLazyListState()
    val labelOf = rememberOptionLabels()
    KeepCompletedInView(listState, choices, state, firstCard = 0, labelOf)
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
        // A level has what it needs; the first one waits for what the character is made of.
        val missing = if (state.level == null) state.missingPicks else emptyList()
        missingPicks(missing, choices.isEmpty(), actions)
        choiceCards(choices, state, actions, labelOf)
    }
}

/**
 * Says which picks bring more to choose here, with buttons that go to them; or, with nothing [missing] and
 * [noChoices], that the step has nothing to ask.
 */
private fun LazyListScope.missingPicks(
    missing: List<BuilderStep>,
    noChoices: Boolean,
    actions: BuilderActions,
) {
    if (missing.isEmpty()) {
        if (noChoices) item { Hint(stringResource(R.string.builder_no_choices), Modifier.padding(16.dp)) }
        return
    }
    item(key = "missing") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Hint(stringResource(R.string.builder_missing))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                missing.forEach { step ->
                    FilledTonalButton(onClick = { actions.onStep(step) }) { Text(stringResource(step.labelRes)) }
                }
            }
        }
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
        // The species brings no equipment.
        val missing = state.missingPicks - BuilderStep.Species
        missingPicks(missing, choices.isEmpty(), actions)
        choiceCards(choices, state, actions)
        if (state.log.inventory != null) {
            item(key = "kept") { Hint(stringResource(R.string.inventory_kept), Modifier.padding(16.dp)) }
            return@LazyColumn
        }
        // Nothing can be listed while there is nothing to pick from.
        if (choices.isEmpty() && missing.isNotEmpty() && state.rules.inventory.isEmpty()) return@LazyColumn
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

/** Step 7: cantrips and spells of the class's list, spells of the species, background and feats. */
@Composable
internal fun SpellsStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val choices = state.choicesOf(BuilderStep.Spells)
    val granted = state.grantedSpells.distinctBy { it.spellId }
    val listState = rememberLazyListState()
    val labelOf = rememberOptionLabels()
    // Before the cards: the casting line and the spells given, with their title.
    val firstCard = if (granted.isEmpty()) 1 else granted.size + 2
    KeepCompletedInView(listState, choices, state, firstCard, labelOf)
    LaunchedEffect(state.focus) {
        val card = state.choiceItems(choices, labelOf).indexOfFirst { it is ChoiceItem.Head && it.group == state.focus }
        if (card >= 0) listState.scrollToItem(firstCard + card)
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "casting") { CastingSummary(state) }
        if (granted.isNotEmpty()) {
            item(key = "granted") {
                SectionTitle(stringResource(R.string.builder_granted_spells), Modifier.padding(top = 8.dp))
            }
            items(granted, key = { "granted/${it.spellId.value}" }) { GrantedSpellRow(it, state, actions) }
        }
        choiceCards(choices, state, actions, labelOf)
    }
}

@Composable
private fun GrantedSpellRow(
    granted: GrantedSpell,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val name = state.rules.entries[granted.spellId]?.name ?: granted.spellId.fallbackName()
    val from = state.rules.entries[granted.sourceId]?.name ?: granted.sourceId.fallbackName()
    val source = stringResource(R.string.builder_from_source, from.readable())
    val always = stringResource(R.string.level_always_prepared)
    EntryRow(
        name = name,
        id = granted.spellId,
        key = "granted/${granted.spellId.value}",
        state = state,
        actions = actions,
        detail = if (granted.type == ALWAYS_PREPARED) "$source · $always" else source,
    )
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
    state.dailyPreparation?.let { prepared ->
        Hint(
            pluralStringResource(R.plurals.builder_prepared_daily, prepared, prepared),
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

/**
 * A long choice folds up when its last pick is made ([OptionList]). Its card is then shorter than what was
 * scrolled past, and the list would land beyond the next choice: go to the top of the folded card instead.
 * [firstCard] is the number of lazy items before the cards.
 */
@Composable
internal fun KeepCompletedInView(
    listState: LazyListState,
    choices: List<ChoiceSpec>,
    state: BuilderUiState,
    firstCard: Int,
    labelOf: (ChoiceOption) -> String = { it.name ?: it.value },
) {
    val complete = choices.filter(state::isFilled).map { it.id.value }.toSet()
    KeepHeadInView(listState, complete) { group ->
        firstCard + state.choiceItems(choices, labelOf).indexOfFirst { it is ChoiceItem.Head && it.group == group }
    }
}

/**
 * Scrolls to the top of a list of options, at the lazy item [headOf] gives, when it joins the [complete] ones
 * while the player was in the middle of it. The keys of its items start with its own.
 */
@Composable
internal fun KeepHeadInView(
    listState: LazyListState,
    complete: Set<String>,
    headOf: (String) -> Int,
) {
    val before = remember { mutableStateOf(complete) }
    SideEffect {
        val folded = complete - before.value
        before.value = complete
        val first =
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull()
                ?.key as? String
        folded.firstOrNull { first?.startsWith("$it/") == true }?.let { listState.requestScrollToItem(headOf(it)) }
    }
}

/** A decision still open, with the character level and the step that ask for it. */
internal data class PendingRow(
    val text: String,
    val level: Int,
    val step: BuilderStep,
)

/** A decision still open; tapping it opens its step. */
@Composable
internal fun PendingLine(
    row: PendingRow,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.text, style = MaterialTheme.typography.bodyLarge)
            if (row.level > 1) Hint(stringResource(R.string.level_title, row.level))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(row.step.labelRes))
    }
}

/** The type of spells a subclass keeps prepared without counting them (contract §11.2). */
private const val ALWAYS_PREPARED = "prepared"

/** The last step: the name, what is still to decide (each opens its step), the next level and the problems left. */
@Composable
internal fun DetailsStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val pending =
        state.pendingByLevel.mapNotNull { (level, decision) ->
            pendingText(decision, state)?.let { PendingRow(it, level, stepIn(decision, state.rules, level)) }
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
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp),
            )
            TextButton(onClick = actions.onSuggestNames, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.names_suggest), Modifier.padding(start = 8.dp))
            }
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
        items(pending) { row ->
            PendingLine(row) {
                if (row.level >
                    1
                ) {
                    actions.onOpenLevel(row.level, row.step)
                } else {
                    actions.onStep(row.step)
                }
            }
        }
        if (state.classId != null && state.characterLevel < MAX_CHARACTER_LEVEL) {
            item(key = "gain-level") { GainLevel(state, actions) }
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
