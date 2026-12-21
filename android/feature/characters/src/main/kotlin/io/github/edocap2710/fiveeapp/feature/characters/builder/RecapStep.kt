package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.readable
import io.github.edocap2710.fiveeapp.feature.characters.sheet.weaponsWithout

/** The last step of a level: what is still open, then what it changed. */
@Composable
internal fun RecapStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val recap = state.recap ?: return
    val level = state.level ?: return
    val pending =
        state.pending.mapNotNull { decision ->
            pendingText(decision, state)?.let { PendingRow(it, level = 1, stepIn(decision, state.rules, level)) }
        }
    val numbers = recapNumbers(recap, state)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "title") {
            Text(
                stringResource(R.string.level_row, level, className(recap.taken.classId, state), recap.taken.level),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (pending.isNotEmpty()) {
            item(key = "pending-title") { SectionTitle(stringResource(R.string.builder_still_to_decide)) }
            items(pending) { row -> PendingLine(row) { actions.onStep(row.step) } }
        }
        if (numbers.isNotEmpty()) {
            item(key = "numbers-title") { RecapTitle(stringResource(R.string.level_changes)) }
            items(numbers) { (label, value) -> NumberLine(label, value) }
        }
        val features =
            recap.features.map { feature ->
                val label = state.rules.featureLabels[feature]
                RecapRow((label?.name ?: EntryId(feature.value).fallbackName()).readable(), label?.entryId)
            }
        entryRows("features", R.string.level_new_features, features, state, actions)
        val spells =
            recap.spells.map { spell ->
                val name = state.rules.entries[spell.id]?.name ?: spell.id.fallbackName()
                RecapRow(name, spell.id, spell.sourceName.readable())
            }
        entryRows("spells", R.string.level_new_spells, spells, state, actions)
        val lost = recap.spellsLost.map { it.value } + recap.featuresLost.map { it.value }
        val lostRows =
            lost.map { id -> RecapRow(entryName(id, state), EntryId(id).takeIf { it in state.rules.entries }) }
        entryRows("lost", R.string.level_replaced, lostRows, state, actions)
        if (numbers.isEmpty() && features.isEmpty() && spells.isEmpty()) {
            item(key = "nothing") {
                Hint(stringResource(R.string.level_no_changes), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }
}

private data class RecapRow(
    val name: String,
    val id: EntryId?,
    val detail: String? = null,
)

private fun LazyListScope.entryRows(
    key: String,
    title: Int,
    rows: List<RecapRow>,
    state: BuilderUiState,
    actions: BuilderActions,
) {
    if (rows.isEmpty()) return
    item(key = "$key-title") { RecapTitle(stringResource(title)) }
    items(rows) { row ->
        val detail = row.detail?.let { stringResource(R.string.builder_from_source, it) }
        EntryRow(row.name, row.id, "$key/${row.id?.value}", state, actions, detail = detail)
    }
}

@Composable
private fun RecapTitle(text: String) = SectionTitle(text, Modifier.padding(top = 8.dp))

@Composable
private fun NumberLine(
    label: String,
    value: String,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        // A list of proficiencies can be long: it wraps beside its label.
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The numbers and proficiencies the level changed, as "before → after" or the names gained. */
@Composable
private fun recapNumbers(
    recap: LevelRecap,
    state: BuilderUiState,
): List<Pair<String, String>> {
    val arrow = { change: Change -> "${change.before} → ${change.after}" }
    val lines = mutableListOf<Pair<String, String>>()
    recap.hitPoints?.let { lines += stringResource(R.string.summary_hit_points) to arrow(it) }
    recap.proficiencyBonus?.let {
        lines += stringResource(R.string.summary_proficiency_bonus) to "+${it.before} → +${it.after}"
    }
    recap.armorClass?.let { lines += stringResource(R.string.summary_armor_class) to arrow(it) }
    recap.speed?.let { lines += stringResource(R.string.summary_speed) to arrow(it) }
    recap.specialSpeeds.forEach { (mode, change) -> lines += stringResource(mode.labelRes) to arrow(change) }
    recap.abilities.forEach { (ability, change) -> lines += stringResource(ability.labelRes) to arrow(change) }
    recap.spellSlots.forEach { (level, change) ->
        lines += stringResource(R.string.level_slots, level) to arrow(change)
    }
    recap.pactSlots?.let { lines += stringResource(R.string.level_pact_slots) to arrow(it) }
    recap.pactSlotLevel?.let { lines += stringResource(R.string.level_pact_slot_level) to arrow(it) }
    val names = { ids: Set<String> -> ids.joinToString(", ") { entryName(it, state) } }
    val gained =
        listOf(
            R.string.builder_topic_saves to recap.savingThrows.map { stringResource(it.labelRes) }.joinToString(", "),
            R.string.builder_topic_skills to recap.skills.map { stringResource(it.labelRes) }.joinToString(", "),
            R.string.builder_topic_expertise to recap.expertise.map { stringResource(it.labelRes) }.joinToString(", "),
            R.string.summary_armor to recap.armor.map { stringResource(it.labelRes) }.joinToString(", "),
            R.string.summary_weapons to weaponNames(recap.weapons, state),
            R.string.builder_topic_tools to names(recap.tools),
            R.string.builder_topic_languages to names(recap.languages),
        )
    gained.filter { it.second.isNotEmpty() }.forEach { (label, value) -> lines += stringResource(label) to value }
    return lines
}

@Composable
private fun weaponNames(
    weapons: Set<WeaponProficiency>,
    state: BuilderUiState,
): String =
    weapons
        .map { weapon ->
            when (weapon) {
                is WeaponProficiency.Category -> weaponCategoryName(weapon.category)
                is WeaponProficiency.CategoryWithProperty -> weaponCategoryName(weapon.category) + " *"
                is WeaponProficiency.MeleeWithout -> weaponsWithout(weapon.category, weapon.properties)
                is WeaponProficiency.Specific -> entryName(weapon.weaponId, state)
            }
        }.joinToString(", ")

@Composable
private fun weaponCategoryName(category: WeaponCategory): String =
    stringResource(
        when (category) {
            WeaponCategory.Simple -> R.string.summary_weapons_simple
            WeaponCategory.Martial -> R.string.summary_weapons_martial
        },
    )
