package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetWeaponTraining
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStart
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderUiState
import io.github.edocap2710.fiveeapp.feature.characters.builder.equipmentProblem
import io.github.edocap2710.fiveeapp.feature.characters.builder.isCopiedSpells
import io.github.edocap2710.fiveeapp.feature.characters.builder.pendingText
import io.github.edocap2710.fiveeapp.feature.characters.builder.problemText
import io.github.edocap2710.fiveeapp.feature.characters.builder.startOf
import io.github.edocap2710.fiveeapp.feature.characters.builder.step
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.labelRes

/** How proficient a check is, in words: what the mark beside it means. */
@get:StringRes
internal val ProficiencyLevel.labelRes: Int
    get() =
        when (this) {
            ProficiencyLevel.None -> R.string.sheet_mark_none
            ProficiencyLevel.Half -> R.string.sheet_mark_half
            ProficiencyLevel.Proficient -> R.string.sheet_mark_proficient
            ProficiencyLevel.Expertise -> R.string.sheet_mark_expertise
        }

@get:StringRes
private val WeaponProperty.labelRes: Int
    get() =
        when (this) {
            WeaponProperty.Ammunition -> R.string.sheet_property_ammunition
            WeaponProperty.Finesse -> R.string.sheet_property_finesse
            WeaponProperty.Heavy -> R.string.sheet_property_heavy
            WeaponProperty.Light -> R.string.sheet_property_light
            WeaponProperty.Loading -> R.string.sheet_property_loading
            WeaponProperty.Reach -> R.string.sheet_property_reach
            WeaponProperty.Thrown -> R.string.sheet_property_thrown
            WeaponProperty.TwoHanded -> R.string.sheet_property_two_handed
            WeaponProperty.Versatile -> R.string.sheet_property_versatile
        }

/** "Simple weapons", "Martial weapons (Finesse, Light)", "Longsword". */
@Composable
internal fun SheetWeaponTraining.label(): String =
    when (this) {
        is SheetWeaponTraining.Kind -> {
            weapon.name
        }

        is SheetWeaponTraining.Category -> {
            val category = stringResource(category.labelRes)
            if (properties.isEmpty()) {
                category
            } else {
                stringResource(R.string.sheet_weapons_with, category, propertyNames(properties))
            }
        }

        is SheetWeaponTraining.MeleeWithout -> {
            weaponsWithout(category, properties)
        }
    }

@get:StringRes
private val WeaponCategory.labelRes: Int
    get() =
        when (this) {
            WeaponCategory.Simple -> R.string.summary_weapons_simple
            WeaponCategory.Martial -> R.string.summary_weapons_martial
        }

@Composable
private fun propertyNames(properties: Set<WeaponProperty>): String =
    properties.sorted().map { stringResource(it.labelRes) }.joinToString(", ")

/** Where the builder adds a spell copied into the spellbook, for a character that has one. */
internal fun SheetUiState.Ready.copySpellStart(): BuilderStart? =
    rules.choices.firstOrNull { it.isCopiedSpells }?.let { BuilderStart(it.level, it.step, it.id.value) }

/** "Martial weapons (melee, not Two-Handed, Heavy)". */
@Composable
internal fun weaponsWithout(
    category: WeaponCategory,
    properties: Set<WeaponProperty>,
): String =
    stringResource(R.string.choice_weapons_without, stringResource(category.labelRes), propertyNames(properties))

/** The name of a sense of the data; one the app does not know is shown as it is. */
@Composable
internal fun senseLabel(id: String): String =
    when (id) {
        "darkvision" -> stringResource(R.string.summary_darkvision)
        "blindsight" -> stringResource(R.string.sheet_sense_blindsight)
        "tremorsense" -> stringResource(R.string.sheet_sense_tremorsense)
        "truesight" -> stringResource(R.string.sheet_sense_truesight)
        else -> id.replaceFirstChar { it.titlecase() }
    }

/** What a computed number is called when it stands alone, as in the dialog that corrects it. */
@Composable
internal fun StatKey.label(sheet: CharacterSheetModel): String =
    when (this) {
        is StatKey.AbilityScore -> {
            stringResource(R.string.sheet_ability_score, stringResource(ability.labelRes))
        }

        is StatKey.SavingThrow -> {
            stringResource(R.string.sheet_saving_throw, stringResource(ability.labelRes))
        }

        is StatKey.SkillBonus -> {
            stringResource(skill.labelRes)
        }

        is StatKey.Passive -> {
            stringResource(R.string.sheet_passive_of, stringResource(skill.labelRes))
        }

        is StatKey.HitDice -> {
            stringResource(R.string.sheet_hit_dice_of, die.sides)
        }

        is StatKey.SpellSaveDc -> {
            ofClass(stringResource(R.string.sheet_save_dc), classId, sheet)
        }

        is StatKey.SpellAttackBonus -> {
            ofClass(stringResource(R.string.sheet_spell_attack), classId, sheet)
        }

        is StatKey.SpellSlots -> {
            stringResource(
                R.string.sheet_slots_of_level,
                stringResource(R.string.sheet_spell_slots),
                stringResource(R.string.sheet_spell_level, slotLevel),
            )
        }

        StatKey.ProficiencyBonus -> {
            stringResource(R.string.summary_proficiency_bonus)
        }

        StatKey.Initiative -> {
            stringResource(R.string.summary_initiative)
        }

        StatKey.MaxHitPoints -> {
            stringResource(R.string.summary_hit_points)
        }

        StatKey.ArmorClass -> {
            stringResource(R.string.summary_armor_class)
        }

        StatKey.Speed -> {
            stringResource(R.string.summary_speed)
        }

        is StatKey.SpecialSpeed -> {
            stringResource(mode.labelRes)
        }

        StatKey.PactSlots -> {
            stringResource(R.string.sheet_pact_slots)
        }

        StatKey.CarryingCapacity -> {
            stringResource(R.string.sheet_carrying_capacity)
        }

        StatKey.DragLiftPush -> {
            stringResource(R.string.sheet_drag_lift_push)
        }
    }

/** The class, species or feat is named only when there are several to tell apart. */
@Composable
private fun ofClass(
    label: String,
    classId: String,
    sheet: CharacterSheetModel,
): String {
    val casting = sheet.casting + sheet.grantedCasting
    val source = casting.firstOrNull { it.source.id.value == classId }?.source
    return if (casting.size < 2 || source == null) {
        label
    } else {
        stringResource(R.string.sheet_of_class, label, source.name)
    }
}

/** A number read aloud: its name, its value and, when corrected by hand, what the rules gave. */
@Composable
internal fun numberDescription(
    label: String,
    number: SheetNumber,
    text: String = number.text,
    computedText: String = number.computedText,
): String =
    if (number.isOverridden) {
        stringResource(R.string.sheet_number_corrected, label, text, computedText)
    } else {
        stringResource(R.string.sheet_number, label, text)
    }

/** A line of the card of open points, and where the builder settles it; null for the equipment of the sheet. */
internal data class OpenPoint(
    val text: String,
    val start: BuilderStart?,
)

/** What is still to decide, in words, in the order of the levels. */
@Composable
internal fun SheetUiState.Ready.pendingLines(): List<OpenPoint> {
    val state = BuilderUiState(log = log, rules = rules)
    return pending
        .map { it to startOf(it, log, rules) }
        .sortedBy { (_, start) -> start.level }
        .mapNotNull { (decision, start) -> pendingText(decision, state)?.let { OpenPoint(it, start) } }
}

/** What is wrong with the equipment, in words. */
@Composable
internal fun SheetUiState.Ready.equipmentProblems(): List<String> {
    val state = BuilderUiState(log = log, rules = rules)
    return problems.filterIsInstance<RulesProblem.Equipment>().map { equipmentProblem(it, state) }.distinct()
}

/** The rules problems, in words. */
@Composable
internal fun SheetUiState.Ready.problemLines(): List<OpenPoint> {
    val state = BuilderUiState(log = log, rules = rules)
    return problems
        .map { problem ->
            val start = if (problem is RulesProblem.Equipment) null else startOf(problem, log, rules)
            OpenPoint(problemText(problem, state), start)
        }.distinctBy { it.text }
}

/** How to correct a number, and how many are. */
@Composable
internal fun correctionsHint(count: Int): String =
    listOfNotNull(
        stringResource(R.string.sheet_correct_hint),
        pluralStringResource(R.plurals.sheet_corrected_count, count, count).takeIf { count > 0 },
    ).joinToString(" ")
