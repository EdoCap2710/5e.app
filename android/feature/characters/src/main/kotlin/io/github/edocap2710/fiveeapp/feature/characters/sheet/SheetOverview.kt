package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAbility
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetEntry
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.ui.theme.LocalFiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.feetRes
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.portrait.CharacterPortrait
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PortraitPicture
import io.github.edocap2710.fiveeapp.feature.characters.shortRes

private val FrameWidth = 1.5.dp
private val InnerFrameWidth = 0.75.dp
private val InnerFrameInset = 4.dp
private const val INNER_FRAME_ALPHA = 0.6f
private val IdentityPadding = 16.dp

/** Who the character is, on the theme's header card: classes with their levels, species, background, size. */
@Composable
internal fun IdentityCard(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val decor = LocalFiveeDecor.current
    val frame = decor.headerFrame
    OrnamentedCard(decor.cards.header, modifier.fillMaxWidth(), entrance = true) {
        Surface(
            shape = decor.headerShape,
            color = decor.headerContainer.takeOrElse { MaterialTheme.colorScheme.surfaceContainer },
            border = if (frame.isSpecified) BorderStroke(FrameWidth, frame) else null,
        ) {
            val innerFrame = decor.headerInnerFrameShape
            val padding =
                if (innerFrame != null && frame.isSpecified) {
                    Modifier
                        .padding(InnerFrameInset)
                        .border(InnerFrameWidth, frame.copy(alpha = INNER_FRAME_ALPHA), innerFrame)
                        .padding(IdentityPadding - InnerFrameInset)
                } else {
                    Modifier.padding(IdentityPadding)
                }
            Column(Modifier.cardTexture(decor.cards.header.texture).then(padding)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    sheet.portrait?.let { portrait ->
                        CharacterPortrait(
                            picture = PortraitPicture.Saved(portrait),
                            name = sheet.name,
                            size = 88.dp,
                            shape = MaterialTheme.shapes.large,
                            description = stringResource(R.string.portrait_of, sheet.name),
                        )
                    }
                    LevelBadge(sheet.characterLevel)
                    Classes(sheet, actions, Modifier.weight(1f))
                }
                HorizontalDivider(
                    Modifier.padding(top = 12.dp),
                    color = decor.headerRule.takeOrElse { MaterialTheme.colorScheme.outlineVariant },
                )
                Origins(sheet, actions)
            }
        }
    }
}

@Composable
private fun headerLabel(): Color =
    LocalFiveeDecor.current.headerLabel.takeOrElse { MaterialTheme.colorScheme.onSurfaceVariant }

@Composable
private fun LevelBadge(level: Int) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
        Column(
            Modifier
                .widthIn(min = 72.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.sheet_level),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                level.toString(),
                style = MaterialTheme.typography.headlineMedium.asNumber(),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Classes(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        if (sheet.classes.isEmpty()) {
            Text(stringResource(R.string.characters_no_class), style = MaterialTheme.typography.titleLarge)
        }
        sheet.classes.forEach { line ->
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                LinkText(
                    stringResource(R.string.sheet_class_level, line.entry.name, line.level),
                    line.entry,
                    actions,
                    large = true,
                )
                line.subclass?.let { LinkText(it.name, it, actions) }
            }
        }
        Text(
            stringResource(sheet.edition.labelRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (sheet.characterLevel in 1 until MAX_CHARACTER_LEVEL) {
            FilledTonalButton(onClick = actions.onLevelUp, modifier = Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.level_up))
            }
        }
    }
}

/** The name of an entry in running text: tinted like the links of the compendium, at least 32dp to tap. */
@Composable
private fun LinkText(
    text: String,
    entry: SheetEntry,
    actions: SheetActions,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val label = stringResource(R.string.builder_open_entry, entry.name)
    Box(
        modifier
            .clickable(onClickLabel = label, role = Role.Button) { actions.onOpenEntry(entry.id) }
            .heightIn(min = 32.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text,
            style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            color = if (large) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
        )
    }
}

/** Species, background and size side by side. */
@Composable
private fun Origins(
    sheet: CharacterSheetModel,
    actions: SheetActions,
) {
    val cells =
        listOf<@Composable (Modifier) -> Unit>(
            { Origin(stringResource(R.string.builder_step_species), sheet.species, actions, it) },
            { Origin(stringResource(R.string.builder_step_background), sheet.background, actions, it) },
            { cell ->
                Column(cell.padding(top = 10.dp)) {
                    OriginLabel(stringResource(R.string.builder_size))
                    Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.CenterStart) {
                        Text(stringResource(sheet.size.labelRes), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            },
        )
    BalancedGrid(cells, columns = listOf(3, 1), minCellWidth = 68.dp)
}

@Composable
private fun OriginLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = headerLabel(),
    )
}

@Composable
private fun Origin(
    label: String,
    entry: SheetEntry?,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(top = 10.dp)) {
        OriginLabel(label)
        if (entry == null) {
            Text("—", style = MaterialTheme.typography.bodyLarge)
        } else {
            LinkText(entry.name, entry, actions)
        }
    }
}

/** Lines shown of a long list of open decisions; the builder has the rest. */
private const val MAX_LINES = 4

/** What is still to decide and what breaks the rules; each line leads to where the builder puts it right. */
@Composable
internal fun OpenPointsCard(
    pending: List<OpenPoint>,
    problems: List<OpenPoint>,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (problems.isNotEmpty()) {
                OpenPoints(stringResource(R.string.builder_problems), problems, actions, warning = true)
            }
            if (pending.isNotEmpty()) {
                val gap = if (problems.isEmpty()) 0.dp else 8.dp
                OpenPoints(
                    stringResource(R.string.builder_still_to_decide),
                    pending,
                    actions,
                    warning = false,
                    Modifier.padding(top = gap),
                )
            }
            val start = (problems + pending).firstNotNullOfOrNull { it.start }
            if (start == null) return@Column
            TextButton(
                onClick = { actions.onDecide(start) },
                colors =
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(R.string.sheet_open_builder))
            }
        }
    }
}

@Composable
private fun OpenPoints(
    title: String,
    lines: List<OpenPoint>,
    actions: SheetActions,
    warning: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (warning) Icons.Filled.Warning else Icons.Filled.Edit,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        }
        lines.take(MAX_LINES).forEach { point ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { point.start?.let(actions.onDecide) ?: actions.onShowEquipment() }
                    .heightIn(min = 48.dp)
                    .padding(start = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(point.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
        val more = lines.size - MAX_LINES
        if (more > 0) {
            Text(
                pluralStringResource(R.plurals.sheet_more_decisions, more, more),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 28.dp),
            )
        }
    }
}

/** Armor Class, Hit Points and the other numbers looked up most, and how to correct them. */
@Composable
internal fun Vitals(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val cells =
        listOf<@Composable (Modifier) -> Unit>(
            { NumberTile(stringResource(R.string.summary_armor_class), sheet.armorClass, actions, it) },
            { NumberTile(stringResource(R.string.summary_hit_points), sheet.hitPoints, actions, it) },
            { HitDiceTile(sheet, actions, it) },
            { NumberTile(stringResource(R.string.summary_initiative), sheet.initiative, actions, it) },
            { SpeedTile(sheet, actions, it) },
            { NumberTile(stringResource(R.string.summary_proficiency_bonus), sheet.proficiencyBonus, actions, it) },
        )
    Column(modifier) {
        BalancedGrid(cells, columns = listOf(6, 3, 2), minCellWidth = 104.dp)
        Spacer(Modifier.size(8.dp))
        Text(
            correctionsHint(sheet.numbers.count { it.isOverridden }),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The hit dice, one line per size; all of them are corrected together. */
@Composable
private fun HitDiceTile(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.sheet_hit_dice)
    val description =
        sheet.hitDice
            .map { numberDescription(label, it.count, it.text, it.computedText) }
            .ifEmpty { listOf(label) }
            .joinToString(", ")
    val several = sheet.hitDice.size > 1
    val correct = { actions.onCorrect(sheet.hitDice.map { it.count.key }) }
    ValueTile(label, description, onClick = correct.takeIf { sheet.hitDice.isNotEmpty() }, modifier) {
        if (sheet.hitDice.isEmpty()) Text("—", style = MaterialTheme.typography.headlineSmall.asNumber())
        sheet.hitDice.forEach { dice ->
            CorrectedText(
                text = dice.text,
                computedText = dice.computedText.takeIf { dice.count.isOverridden },
                style =
                    if (several) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
            )
        }
    }
}

/** The walking speed and, under it, the others the character has; all of them are corrected together. */
@Composable
private fun SpeedTile(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.summary_speed)
    val walking = sheet.speed
    val walkingText = stringResource(R.string.summary_feet, walking.value)
    val others = sheet.specialSpeeds.map { it to stringResource(it.mode.feetRes, it.feet.value) }
    val descriptions =
        listOf(numberDescription(label, walking, walkingText)) +
            others.map { (speed, _) ->
                val feet = stringResource(R.string.summary_feet, speed.feet.value)
                numberDescription(stringResource(speed.mode.labelRes), speed.feet, feet)
            }
    ValueTile(
        label = label,
        description = descriptions.joinToString(", "),
        onClick = { actions.onCorrect(listOf(walking.key) + sheet.specialSpeeds.map { it.feet.key }) },
        modifier = modifier,
    ) {
        CorrectedText(
            text = walkingText,
            computedText = walking.computedText.takeIf { walking.isOverridden },
            style = MaterialTheme.typography.headlineSmall,
        )
        others.forEach { (speed, text) ->
            CorrectedText(
                text = text,
                computedText = speed.feet.computedText.takeIf { speed.feet.isOverridden },
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** The six abilities, always in full rows: six, three or two of them. */
@Composable
internal fun Abilities(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    BalancedGrid(
        sheet.abilities.map { ability -> { cell: Modifier -> AbilityTile(ability, sheet, actions, cell) } },
        columns = listOf(6, 3, 2),
        minCellWidth = 96.dp,
        modifier = modifier,
    )
}

@Composable
private fun AbilityTile(
    ability: SheetAbility,
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(ability.ability.labelRes)
    val save = ability.save
    val description =
        stringResource(
            R.string.sheet_ability_description,
            name,
            ability.modifier,
            ability.score.text,
            save.bonus.text,
            stringResource(save.proficiency.labelRes),
        )
    val corrections =
        listOf(ability.score, save.bonus).filter { it.isOverridden }.map { numberDescription(it.key.label(sheet), it) }
    TileSurface(
        description = (listOf(description) + corrections).joinToString(". "),
        onClick = { actions.onCorrect(listOf(ability.score.key, save.bonus.key)) },
        modifier = modifier,
    ) {
        Text(
            stringResource(ability.ability.shortRes),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = headerLabel(),
        )
        Text(ability.modifier, style = MaterialTheme.typography.headlineMedium.asNumber())
        CorrectedText(
            text = ability.score.text,
            computedText = ability.score.computedText.takeIf { ability.score.isOverridden },
            style = MaterialTheme.typography.titleMedium,
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProficiencyMark(save.proficiency)
            Text(
                stringResource(R.string.sheet_save_short),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CorrectedText(
                text = save.bonus.text,
                computedText = save.bonus.computedText.takeIf { save.bonus.isOverridden },
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}
