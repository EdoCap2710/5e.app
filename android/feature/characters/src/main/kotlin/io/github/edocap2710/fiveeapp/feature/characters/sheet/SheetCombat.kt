package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetCasting
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSlots
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpell
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpellLevel
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.labelRes

/** Above this font scale a row puts its numbers under its name instead of beside it. */
private const val STACK_FONT_SCALE = 1.3f

/** The attacks with the weapons the character wields. */
@Composable
internal fun AttacksCard(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    SheetCard(stringResource(R.string.sheet_section_attacks), modifier) {
        if (sheet.attacks.isEmpty()) {
            Note(stringResource(R.string.sheet_no_attacks), Modifier.cardInset())
        }
        sheet.attacks.forEachIndexed { index, attack ->
            if (index > 0) RowDivider()
            AttackRow(attack, actions)
        }
    }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(Modifier.cardInset(), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun AttackRow(
    attack: SheetAttack,
    actions: SheetActions,
) {
    val label = stringResource(R.string.builder_open_entry, attack.name)
    val numbers: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LabelledValue(attack.attackBonus, stringResource(R.string.sheet_to_hit), AttackBonusWidth)
            LabelledValue(attack.damage ?: "—", attack.damageType ?: stringResource(R.string.sheet_damage), DamageWidth)
        }
    }
    val stacked = LocalDensity.current.fontScale > STACK_FONT_SCALE
    Row(
        Modifier
            .clickable(onClickLabel = label, role = Role.Button) { actions.onOpenEntry(attack.entryId) }
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .cardInset()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(attack.name, style = MaterialTheme.typography.titleMedium)
            val details =
                listOfNotNull(
                    stringResource(R.string.sheet_mark_none).takeUnless { attack.proficient },
                    attack.properties,
                    attack.mastery?.let { stringResource(R.string.sheet_mastery, it) },
                )
            if (details.isNotEmpty()) {
                Text(
                    details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (stacked) numbers()
        }
        if (!stacked) numbers()
    }
}

/** The numbers of all attacks line up in columns, which widen with the font. */
private val AttackBonusWidth = 64.dp
private val DamageWidth = 80.dp

/** A value over what it is. */
@Composable
private fun LabelledValue(
    value: String,
    label: String,
    width: Dp,
) {
    Column(Modifier.width(width * LocalDensity.current.fontScale), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.asNumber())
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The spellcasting numbers of each class, then the slots; Pact Magic slots are apart, as they never mix. */
@Composable
internal fun SpellcastingCard(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    SheetCard(stringResource(R.string.summary_spellcasting), modifier) {
        Column(Modifier.cardInset(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            sheet.casting.forEach { CastingNumbers(it, sheet, actions) }
            if (sheet.spellSlots.isNotEmpty()) {
                SlotRow(stringResource(R.string.sheet_spell_slots), sheet.spellSlots, sheet, actions)
            }
            sheet.pactSlots?.let { SlotRow(stringResource(R.string.sheet_pact_slots), listOf(it), sheet, actions) }
        }
    }
}

@Composable
private fun CastingNumbers(
    casting: SheetCasting,
    sheet: CharacterSheetModel,
    actions: SheetActions,
) {
    val ability = stringResource(casting.ability.labelRes)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SubHeading(casting.source.name)
        val cells =
            listOf<@Composable (Modifier) -> Unit>(
                {
                    val score = StatKey.AbilityScore(casting.ability)
                    ValueTile(
                        label = ability,
                        description = stringResource(R.string.sheet_number, ability, casting.modifier),
                        onClick = { actions.onCorrect(listOf(score)) },
                        modifier = it,
                    ) { Text(casting.modifier, style = MaterialTheme.typography.headlineSmall.asNumber()) }
                },
                {
                    NumberTile(
                        stringResource(R.string.sheet_save_dc),
                        casting.saveDc,
                        actions,
                        it,
                        description = casting.saveDc.key.label(sheet),
                    )
                },
                {
                    NumberTile(
                        stringResource(R.string.sheet_spell_attack),
                        casting.attackBonus,
                        actions,
                        it,
                        description = casting.attackBonus.key.label(sheet),
                    )
                },
            )
        BalancedGrid(cells, columns = listOf(3, 1), minCellWidth = 88.dp)
        casting.preparedDaily?.let { Note(pluralStringResource(R.plurals.sheet_prepared_daily, it, it)) }
    }
}

/** How many slots of each level, in one or two even rows. */
@Composable
private fun SlotRow(
    title: String,
    slots: List<SheetSlots>,
    sheet: CharacterSheetModel,
    actions: SheetActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SubHeading(title)
        BalancedGrid(
            cells =
                slots.map { slot ->
                    { cell: Modifier ->
                        val level = stringResource(R.string.sheet_spell_level_short, slot.level)
                        NumberTile(level, slot.count, actions, cell, description = slotDescription(slot, sheet))
                    }
                },
            columns = if (slots.size <= MIN_SLOT_COLUMNS) listOf(MIN_SLOT_COLUMNS, 2) else slotColumns(slots.size),
            minCellWidth = 48.dp,
        )
    }
}

/** Few slot levels keep the width of four, so one level does not fill the card. */
private const val MIN_SLOT_COLUMNS = 4

/** One, two or three rows as even as they can be. */
private fun slotColumns(levels: Int): List<Int> = (1..3).map { rows -> (levels + rows - 1) / rows }

@Composable
private fun slotDescription(
    slot: SheetSlots,
    sheet: CharacterSheetModel,
): String =
    if (slot.count.key == StatKey.PactSlots) {
        stringResource(
            R.string.sheet_slots_of_level,
            slot.count.key.label(sheet),
            stringResource(R.string.sheet_spell_level, slot.level),
        )
    } else {
        slot.count.key.label(sheet)
    }

/** The spells of one level; each opens its entry. */
@Composable
internal fun SpellsCard(
    group: SheetSpellLevel,
    showSources: Boolean,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    SheetCard(spellLevelTitle(group.level), modifier) {
        group.spells.forEachIndexed { index, spell ->
            if (index > 0) RowDivider()
            EntryRow(
                name = spell.entry.name,
                entryId = spell.entry.id,
                actions = actions,
                details = spellDetails(spell, showSources).ifEmpty { null },
                muted = !spell.ready,
                modifier = Modifier.semantics(mergeDescendants = true) {},
            )
        }
    }
}

@Composable
internal fun spellLevelTitle(level: Int): String =
    if (level == 0) {
        stringResource(R.string.builder_topic_cantrips)
    } else {
        stringResource(R.string.sheet_spell_level, level)
    }

/** "Action · 60 feet · Concentration · Wizard". */
@Composable
private fun spellDetails(
    spell: SheetSpell,
    showSources: Boolean,
): String =
    listOfNotNull(
        stringResource(R.string.sheet_not_prepared).takeUnless { spell.ready },
        spell.castingTime,
        spell.range,
        stringResource(R.string.sheet_concentration).takeIf { spell.concentration },
        stringResource(R.string.sheet_ritual).takeIf { spell.ritual },
        spell.sources.joinToString(", ").takeIf { showSources },
    ).joinToString(" · ")
