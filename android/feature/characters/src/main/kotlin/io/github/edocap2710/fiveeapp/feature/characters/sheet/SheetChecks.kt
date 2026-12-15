package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSkill
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.shortRes
import java.text.Collator

private val SkillColumnWidth = 160.dp

/** The eighteen skills in the order of their names in the app's language, down one or two columns, with what their marks mean. */
@Composable
internal fun SkillsCard(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val collator = remember(locale) { Collator.getInstance(locale) }
    val skills =
        sheet.skills
            .map { it to stringResource(it.skill.labelRes) }
            .sortedWith { a, b -> collator.compare(a.second, b.second) }
    SheetCard(stringResource(R.string.sheet_section_skills), modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            val needed = SkillColumnWidth * LocalDensity.current.fontScale
            val columns = if (maxWidth >= needed * 2) 2 else 1
            val rows = skills.size / columns
            Column {
                repeat(rows) { row ->
                    // Cells of a row share its height, so both columns stay in line when a name wraps.
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(columns) { column ->
                            val (skill, name) = skills[column * rows + row]
                            SkillRow(skill, name, actions, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
        MarkLegend(
            showHalf = sheet.skills.any { it.check.proficiency == ProficiencyLevel.Half },
            modifier = Modifier.cardInset().padding(top = 8.dp),
        )
    }
}

@Composable
private fun SkillRow(
    skill: SheetSkill,
    name: String,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val number = skill.check.bonus
    val level = skill.check.proficiency
    val description =
        listOf(numberDescription(name, number), stringResource(level.labelRes)).joinToString(", ")
    val action = stringResource(R.string.sheet_correct)
    Row(
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = action, role = Role.Button) { actions.onCorrect(listOf(number.key)) }
            .clearAndSetSemantics { contentDescription = description }
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProficiencyMark(level)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(skill.skill.ability.shortRes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CorrectedText(
            text = number.text,
            computedText = number.computedText.takeIf { number.isOverridden },
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** What the marks beside skills and saving throws mean. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkLegend(
    showHalf: Boolean,
    modifier: Modifier = Modifier,
) {
    val levels =
        listOfNotNull(
            ProficiencyLevel.Half.takeIf { showHalf },
            ProficiencyLevel.Proficient,
            ProficiencyLevel.Expertise,
        )
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        levels.forEach { level ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProficiencyMark(level, describe = false)
                Text(
                    stringResource(level.labelRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Passive Perception, Investigation and Insight, and the senses of the species. */
@Composable
internal fun SensesCard(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    SheetCard(stringResource(R.string.sheet_passives), modifier) {
        BalancedGrid(
            cells =
                sheet.passives.map { passive ->
                    { cell: Modifier ->
                        NumberTile(
                            stringResource(passive.skill.labelRes),
                            passive.score,
                            actions,
                            cell,
                            description = passive.score.key.label(sheet),
                        )
                    }
                },
            columns = listOf(3, 1),
            minCellWidth = 88.dp,
            modifier = Modifier.cardInset(),
        )
        if (sheet.senses.isNotEmpty()) {
            Column(Modifier.cardInset().padding(top = 12.dp)) {
                SubHeading(stringResource(R.string.sheet_senses))
                sheet.senses.forEach { sense ->
                    Text(
                        stringResource(
                            R.string.sheet_number,
                            senseLabel(sense.id),
                            stringResource(R.string.summary_feet, sense.feet),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

/** Armour, weapons, weapon masteries, tools and languages. */
@Composable
internal fun ProficienciesCard(
    sheet: CharacterSheetModel,
    modifier: Modifier = Modifier,
) {
    val known = sheet.proficiencies
    val expertise = stringResource(R.string.sheet_mark_expertise)
    val tools =
        known.tools.map {
            if (it.expertise) stringResource(R.string.sheet_weapons_with, it.tool.name, expertise) else it.tool.name
        }
    SheetCard(stringResource(R.string.sheet_proficiencies), modifier) {
        Column(Modifier.cardInset(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Known(stringResource(R.string.summary_armor), known.armor.map { stringResource(it.labelRes) })
            Known(stringResource(R.string.summary_weapons), known.weapons.map { it.label() })
            if (known.masteries.isNotEmpty()) {
                Known(stringResource(R.string.builder_topic_weapon_mastery), known.masteries.map { it.name })
            }
            Known(stringResource(R.string.summary_tools), tools)
            Known(stringResource(R.string.summary_languages), known.languages.map { it.name })
        }
    }
}

@Composable
private fun Known(
    label: String,
    values: List<String>,
) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            values.joinToString(", ").ifEmpty { "—" },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
