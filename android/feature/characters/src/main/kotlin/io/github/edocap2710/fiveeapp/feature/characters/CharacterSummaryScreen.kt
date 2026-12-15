package io.github.edocap2710.fiveeapp.feature.characters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.character.SavedCharacter
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.CharacterSheet
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.builder.InfoButton
import io.github.edocap2710.fiveeapp.feature.characters.builder.MaxContentWidth
import io.github.edocap2710.fiveeapp.feature.characters.builder.SectionTitle
import io.github.edocap2710.fiveeapp.feature.characters.builder.selections
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stateful entry point: binds [CharacterSummaryScreen] to its [CharacterSummaryViewModel]. */
@Composable
internal fun CharacterSummaryRoute(
    characterId: Long,
    onEdit: () -> Unit,
    onLevelUp: () -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CharacterSummaryViewModel = koinViewModel(key = "character-$characterId") { parametersOf(characterId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CharacterSummaryScreen(
        state,
        onEdit,
        onOpenEntry,
        onBack,
        modifier,
        levelActions = { LevelActions(characterId, onLevelUp) },
    )
}

/**
 * The computed level-1 character: the key numbers, abilities, proficiencies, features, spells and
 * equipment. A minimal stand-in for the character sheet, which replaces it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CharacterSummaryScreen(
    state: SummaryUiState,
    onEdit: () -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    levelActions: @Composable () -> Unit = {},
) {
    val ready = state as? SummaryUiState.Ready
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(ready?.character?.name.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.characters_back),
                        )
                    }
                },
                actions = {
                    if (ready != null) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.summary_edit))
                        }
                        levelActions()
                    }
                },
                windowInsets = WindowInsets(0.dp),
            )
        },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when (state) {
                SummaryUiState.Loading -> {
                    CircularProgressIndicator(Modifier.padding(32.dp))
                }

                SummaryUiState.Unavailable -> {
                    ScreenPlaceholder(
                        title = stringResource(R.string.summary_unavailable_title),
                        message = stringResource(R.string.summary_unavailable),
                    )
                }

                is SummaryUiState.Ready -> {
                    SummaryContent(state.character, state.rules, state.evaluation, onOpenEntry)
                }
            }
        }
    }
}

@Composable
private fun SummaryContent(
    character: SavedCharacter,
    rules: CharacterRules,
    evaluation: Evaluation,
    onOpenEntry: (EntryId) -> Unit,
) {
    val sheet = evaluation.sheet
    LazyColumn(Modifier.widthIn(max = MaxContentWidth).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "identity") { Identity(character, rules, sheet, evaluation) }
        item(key = "numbers") { KeyNumbers(sheet, rules) }
        item(key = "abilities") { Abilities(sheet) }
        item(key = "skills") { Proficiencies(sheet, rules) }
        if (sheet.spellcasting.isNotEmpty() || sheet.spellSlots.any { it.value > 0 } || sheet.pactMagic != null) {
            item(key = "casting") { Spellcasting(sheet) }
        }
        item(key = "features") { Features(sheet, rules, onOpenEntry) }
        item(key = "spells") { Spells(character, rules, onOpenEntry) }
        item(key = "equipment") { Equipment(rules, sheet, onOpenEntry) }
    }
}

@Composable
private fun Identity(
    character: SavedCharacter,
    rules: CharacterRules,
    sheet: CharacterSheet,
    evaluation: Evaluation,
) {
    val name = { id: String? ->
        id?.let { rules.entries[EntryId(it)]?.name ?: character.names[EntryId(it)] ?: EntryId(it).fallbackName() }
    }
    val classes = sheet.classes.joinToString(" / ") { "${name(it.classId)} ${it.level}" }
    val subclass = sheet.classes.mapNotNull { name(it.subclassId) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            listOfNotNull(name(sheet.speciesId), classes.ifEmpty { null }).joinToString(" · "),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            (subclass + listOfNotNull(name(sheet.backgroundId), stringResource(sheet.edition.labelRes)))
                .joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (evaluation.pending.isNotEmpty()) {
            Text(
                pluralStringResource(R.plurals.summary_pending, evaluation.pending.size, evaluation.pending.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyNumbers(
    sheet: CharacterSheet,
    rules: CharacterRules,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Tile(stringResource(R.string.summary_armor_class), sheet.armorClass.value.toString())
        Tile(stringResource(R.string.summary_hit_points), sheet.maxHitPoints.value.toString())
        Tile(stringResource(R.string.summary_initiative), signed(sheet.initiative.value))
        Tile(stringResource(R.string.summary_speed), stringResource(R.string.summary_feet, sheet.speed.value))
        Tile(stringResource(R.string.summary_proficiency_bonus), signed(sheet.proficiencyBonus.value))
        Tile(stringResource(R.string.summary_passive_perception), sheet.passivePerception.value.toString())
        rules.senses["darkvision"]?.let {
            Tile(stringResource(R.string.summary_darkvision), stringResource(R.string.summary_feet, it))
        }
    }
}

@Composable
private fun Tile(
    label: String,
    value: String,
) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.widthIn(min = 96.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Abilities(sheet: CharacterSheet) {
    SectionTitle(stringResource(R.string.summary_abilities), Modifier.padding(top = 12.dp))
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        // Two even rows on every width.
        maxItemsInEachRow = 3,
    ) {
        Ability.entries.forEach { ability ->
            val line = sheet.abilities.getValue(ability)
            val save = sheet.savingThrows.getValue(ability)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(
                    Modifier.widthIn(min = 96.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(ability.shortRes), style = MaterialTheme.typography.labelLarge)
                    Text(signed(line.modifier), style = MaterialTheme.typography.headlineSmall)
                    Text(line.score.value.toString(), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.summary_save, signed(save.bonus.value)) +
                            if (save.proficiency != ProficiencyLevel.None) " ●" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Proficiencies(
    sheet: CharacterSheet,
    rules: CharacterRules,
) {
    SectionTitle(stringResource(R.string.summary_skills), Modifier.padding(top = 12.dp))
    val skills = sheet.skills.filterValues { it.proficiency != ProficiencyLevel.None }
    val skillLines =
        skills.map { (skill, line) ->
            val marker = if (line.proficiency == ProficiencyLevel.Expertise) " ●●" else ""
            "${stringResource(skill.labelRes)} ${signed(line.bonus.value)}$marker"
        }
    BodyLine(skillLines.joinToString(", ").ifEmpty { "—" })
    val name = { id: String -> rules.entries[EntryId(id)]?.name ?: EntryId(id).fallbackName() }
    val armor =
        sheet.proficiencies.armor
            .sortedBy { it.ordinal }
            .map { stringResource(it.labelRes) }
    val weapons =
        sheet.proficiencies.weapons.map { weapon ->
            when (weapon) {
                is WeaponProficiency.Category -> {
                    stringResource(weaponCategoryRes(weapon.category.name))
                }

                is WeaponProficiency.CategoryWithProperty -> {
                    stringResource(weaponCategoryRes(weapon.category.name)) + " *"
                }

                is WeaponProficiency.Specific -> {
                    name(weapon.weaponId)
                }
            }
        }
    LabeledLine(stringResource(R.string.summary_armor), armor.joinToString(", ").ifEmpty { "—" })
    LabeledLine(stringResource(R.string.summary_weapons), weapons.joinToString(", ").ifEmpty { "—" })
    val expertise = sheet.proficiencies.toolExpertise
    val tools = sheet.proficiencies.tools.joinToString(", ") { name(it) + if (it in expertise) " \u25CF\u25CF" else "" }
    val languages =
        sheet.proficiencies.languages
            .map(name)
            .joinToString(", ")
    LabeledLine(stringResource(R.string.summary_tools), tools.ifEmpty { "—" })
    LabeledLine(stringResource(R.string.summary_languages), languages.ifEmpty { "—" })
}

private fun weaponCategoryRes(category: String): Int =
    if (category == "Simple") R.string.summary_weapons_simple else R.string.summary_weapons_martial

@Composable
private fun Spellcasting(sheet: CharacterSheet) {
    SectionTitle(stringResource(R.string.summary_spellcasting), Modifier.padding(top = 12.dp))
    sheet.spellcasting.forEach { line ->
        BodyLine(
            stringResource(
                R.string.summary_casting_line,
                stringResource(line.ability.labelRes),
                line.saveDc.value,
                signed(line.attackBonus.value),
            ),
        )
    }
    val slots =
        sheet.spellSlots.mapIndexedNotNull { index, slots -> slots.value.takeIf { it > 0 }?.let { index + 1 to it } }
    if (slots.isNotEmpty()) {
        BodyLine(
            stringResource(
                R.string.summary_spell_slots,
                slots.joinToString(", ") { (level, count) -> "$level: $count" },
            ),
        )
    }
    sheet.pactMagic?.let { BodyLine(stringResource(R.string.summary_pact_slots, it.slots.value, it.slotLevel)) }
}

@Composable
private fun Features(
    sheet: CharacterSheet,
    rules: CharacterRules,
    onOpenEntry: (EntryId) -> Unit,
) {
    SectionTitle(stringResource(R.string.summary_features), Modifier.padding(top = 12.dp))
    sheet.features.forEach { feature ->
        val label = rules.featureLabels[feature]
        val name = label?.name ?: EntryId(feature.value).fallbackName()
        EntryLine(name, label?.entryId, onOpenEntry)
    }
}

@Composable
private fun Spells(
    character: SavedCharacter,
    rules: CharacterRules,
    onOpenEntry: (EntryId) -> Unit,
) {
    val selections = character.log?.selections.orEmpty()
    val picked = rules.choices.filter { it.topic in spellTopics }.flatMap { selections[it.id].orEmpty() }
    val spells = (picked.map(::EntryId) + rules.grantedSpells.map { it.spellId }).distinct()
    if (spells.isEmpty()) return
    SectionTitle(stringResource(R.string.summary_spells), Modifier.padding(top = 12.dp))
    spells.forEach { id ->
        EntryLine(rules.entries[id]?.name ?: character.names[id] ?: id.fallbackName(), id, onOpenEntry)
    }
}

private val spellTopics =
    setOf(ChoiceTopic.Spells, ChoiceTopic.Cantrips, ChoiceTopic.ClassSpells, ChoiceTopic.Spellbook)

@Composable
private fun Equipment(
    rules: CharacterRules,
    sheet: CharacterSheet,
    onOpenEntry: (EntryId) -> Unit,
) {
    SectionTitle(stringResource(R.string.summary_equipment), Modifier.padding(top = 12.dp))
    sheet.weaponAttacks.forEach { attack ->
        val name = rules.entries[EntryId(attack.weaponId)]?.name ?: EntryId(attack.weaponId).fallbackName()
        val bonus = signed(attack.damageBonus)
        BodyLine(stringResource(R.string.summary_attack, name, signed(attack.attackBonus), attack.damage, bonus))
    }
    rules.inventory.filterNot { it.unpicked }.forEach { line -> EntryLine(line.label(), line.entryId, onOpenEntry) }
    if (rules.coinsCp > 0) BodyLine(coinsLabel(rules.coinsCp))
}

@Composable
private fun EntryLine(
    text: String,
    entryId: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        entryId?.let { id -> InfoButton(text, { onOpenEntry(id) }) }
    }
}

@Composable
private fun BodyLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

@Composable
private fun LabeledLine(
    label: String,
    value: String,
) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
        Text("$label: ", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private val previewSummary: SummaryUiState.Ready
    get() {
        val log =
            CharacterLog(
                RulesEdition.Edition2024,
                listOf(
                    Decision.SetAbilityScores(
                        AbilityScoreMethod.StandardArray,
                        AbilityScores.of(15, 14, 13, 8, 12, 10),
                    ),
                ),
            )
        val character = SavedCharacter(1, "Aria", log, emptyMap(), 0, 0)
        return SummaryUiState.Ready(character, CharacterRules.Empty, CharacterRules.Empty.evaluate(log))
    }

@PreviewLightDark
@Composable
private fun SummaryPreview() {
    FiveeTheme(dynamicColor = false) {
        CharacterSummaryScreen(previewSummary, {}, {}, {})
    }
}

@Preview(widthDp = 1000, heightDp = 700)
@Composable
private fun SummaryWidePreview() {
    FiveeTheme(dynamicColor = false) {
        CharacterSummaryScreen(previewSummary, {}, {}, {})
    }
}

@PreviewLightDark
@Composable
private fun SummaryUnavailablePreview() {
    FiveeTheme(dynamicColor = false) {
        CharacterSummaryScreen(SummaryUiState.Unavailable, {}, {}, {})
    }
}
