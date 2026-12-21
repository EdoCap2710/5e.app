package io.github.edocap2710.fiveeapp.feature.characters

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.data.rules.DAMAGE_TYPES
import io.github.edocap2710.fiveeapp.core.data.rules.FAVORED_ENEMIES
import io.github.edocap2710.fiveeapp.core.data.rules.FAVORED_HUMANOIDS
import io.github.edocap2710.fiveeapp.core.data.rules.FAVORED_TERRAINS
import io.github.edocap2710.fiveeapp.core.data.rules.ItemLine
import io.github.edocap2710.fiveeapp.core.data.rules.OPTION_LANGUAGE
import io.github.edocap2710.fiveeapp.core.data.rules.OPTION_SKILL
import io.github.edocap2710.fiveeapp.core.data.rules.WeaponLabels
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStep
import io.github.edocap2710.fiveeapp.feature.characters.builder.isCopiedSpells
import io.github.edocap2710.fiveeapp.feature.characters.builder.isReplacement
import io.github.edocap2710.fiveeapp.feature.characters.builder.step

/*
 * Localised labels of the rules' vocabulary. Content (entry names) stays in English like the rest of the
 * compendium; the words of the character sheet itself (abilities, skills, sizes) are translated.
 */

@get:StringRes
internal val Ability.labelRes: Int
    get() =
        when (this) {
            Ability.Strength -> R.string.characters_ability_str
            Ability.Dexterity -> R.string.characters_ability_dex
            Ability.Constitution -> R.string.characters_ability_con
            Ability.Intelligence -> R.string.characters_ability_int
            Ability.Wisdom -> R.string.characters_ability_wis
            Ability.Charisma -> R.string.characters_ability_cha
        }

@get:StringRes
internal val Ability.shortRes: Int
    get() =
        when (this) {
            Ability.Strength -> R.string.characters_ability_str_short
            Ability.Dexterity -> R.string.characters_ability_dex_short
            Ability.Constitution -> R.string.characters_ability_con_short
            Ability.Intelligence -> R.string.characters_ability_int_short
            Ability.Wisdom -> R.string.characters_ability_wis_short
            Ability.Charisma -> R.string.characters_ability_cha_short
        }

@get:StringRes
internal val Skill.labelRes: Int
    get() =
        when (this) {
            Skill.Acrobatics -> R.string.characters_skill_acrobatics
            Skill.AnimalHandling -> R.string.characters_skill_animal_handling
            Skill.Arcana -> R.string.characters_skill_arcana
            Skill.Athletics -> R.string.characters_skill_athletics
            Skill.Deception -> R.string.characters_skill_deception
            Skill.History -> R.string.characters_skill_history
            Skill.Insight -> R.string.characters_skill_insight
            Skill.Intimidation -> R.string.characters_skill_intimidation
            Skill.Investigation -> R.string.characters_skill_investigation
            Skill.Medicine -> R.string.characters_skill_medicine
            Skill.Nature -> R.string.characters_skill_nature
            Skill.Perception -> R.string.characters_skill_perception
            Skill.Performance -> R.string.characters_skill_performance
            Skill.Persuasion -> R.string.characters_skill_persuasion
            Skill.Religion -> R.string.characters_skill_religion
            Skill.SleightOfHand -> R.string.characters_skill_sleight_of_hand
            Skill.Stealth -> R.string.characters_skill_stealth
            Skill.Survival -> R.string.characters_skill_survival
        }

@get:StringRes
internal val SpeedMode.labelRes: Int
    get() =
        when (this) {
            SpeedMode.Burrow -> R.string.speed_burrow
            SpeedMode.Climb -> R.string.speed_climb
            SpeedMode.Fly -> R.string.speed_fly
            SpeedMode.Swim -> R.string.speed_swim
        }

/** The speed with its number in feet, without the unit: it goes under the walking speed, which has it. */
@get:StringRes
internal val SpeedMode.feetRes: Int
    get() =
        when (this) {
            SpeedMode.Burrow -> R.string.speed_burrow_feet
            SpeedMode.Climb -> R.string.speed_climb_feet
            SpeedMode.Fly -> R.string.speed_fly_feet
            SpeedMode.Swim -> R.string.speed_swim_feet
        }

@get:StringRes
internal val Size.labelRes: Int
    get() =
        when (this) {
            Size.Tiny -> R.string.characters_size_tiny
            Size.Small -> R.string.characters_size_small
            Size.Medium -> R.string.characters_size_medium
            Size.Large -> R.string.characters_size_large
            Size.Huge -> R.string.characters_size_huge
            Size.Gargantuan -> R.string.characters_size_gargantuan
        }

@get:StringRes
internal val ArmorTraining.labelRes: Int
    get() =
        when (this) {
            ArmorTraining.Light -> R.string.characters_armor_light
            ArmorTraining.Medium -> R.string.characters_armor_medium
            ArmorTraining.Heavy -> R.string.characters_armor_heavy
            ArmorTraining.Shield -> R.string.characters_armor_shields
        }

@get:StringRes
internal val RulesEdition.labelRes: Int
    get() =
        when (this) {
            RulesEdition.Edition2014 -> R.string.characters_edition_2014
            RulesEdition.Edition2024 -> R.string.characters_edition_2024
        }

@get:StringRes
internal val BuilderStep.labelRes: Int
    get() =
        when (this) {
            BuilderStep.Edition -> R.string.builder_step_edition
            BuilderStep.Class -> R.string.builder_step_class
            BuilderStep.Species -> R.string.builder_step_species
            BuilderStep.Background -> R.string.builder_step_background
            BuilderStep.Abilities -> R.string.builder_step_abilities
            BuilderStep.Choices -> R.string.builder_step_choices
            BuilderStep.Equipment -> R.string.builder_step_equipment
            BuilderStep.Spells -> R.string.builder_step_spells
            BuilderStep.Levels -> R.string.level_step_levels
            BuilderStep.Roleplay -> R.string.details_title
            BuilderStep.Details -> R.string.builder_step_details
            BuilderStep.LevelClass -> R.string.level_step_class
            BuilderStep.Subclass -> R.string.builder_subclass
            BuilderStep.Improvement -> R.string.level_step_improvement
            BuilderStep.Recap -> R.string.level_step_recap
        }

@get:StringRes
internal val ChoiceTopic.labelRes: Int
    get() =
        when (this) {
            ChoiceTopic.Skills -> R.string.builder_topic_skills
            ChoiceTopic.Expertise -> R.string.builder_topic_expertise
            ChoiceTopic.Tools -> R.string.builder_topic_tools
            ChoiceTopic.Languages -> R.string.builder_topic_languages
            ChoiceTopic.SkillsOrTools -> R.string.builder_topic_skills_or_tools
            ChoiceTopic.Proficiencies -> R.string.builder_topic_proficiencies
            ChoiceTopic.Weapons -> R.string.builder_topic_weapons
            ChoiceTopic.SavingThrows -> R.string.builder_topic_saves
            ChoiceTopic.Resistances -> R.string.builder_topic_resistances
            ChoiceTopic.Feats -> R.string.builder_topic_feats
            ChoiceTopic.OptionalFeatures -> R.string.builder_topic_optional_features
            ChoiceTopic.AbilityIncrease -> R.string.builder_topic_ability_increase
            ChoiceTopic.Alternative -> R.string.builder_topic_alternative
            ChoiceTopic.FeatureOption -> R.string.builder_topic_feature_option
            ChoiceTopic.WeaponMastery -> R.string.builder_topic_weapon_mastery
            ChoiceTopic.FeatureWeapons -> R.string.builder_topic_weapons
            ChoiceTopic.Plans -> R.string.choice_plans
            ChoiceTopic.KnownForms -> R.string.choice_forms
            ChoiceTopic.OptionalClassFeatures -> R.string.choice_optional_features
            ChoiceTopic.CustomOrigin -> R.string.choice_custom_origin
            ChoiceTopic.ProficiencySwap -> R.string.choice_proficiency_swap
            ChoiceTopic.SpellAbility -> R.string.builder_topic_spell_ability
            ChoiceTopic.Spells -> R.string.builder_topic_spells
            ChoiceTopic.Cantrips -> R.string.builder_topic_cantrips
            ChoiceTopic.ClassSpells -> R.string.builder_topic_class_spells
            ChoiceTopic.Replaced -> R.string.level_topic_replaced
            ChoiceTopic.Spellbook -> R.string.builder_topic_spellbook
            ChoiceTopic.EquipmentOption -> R.string.builder_topic_equipment_option
            ChoiceTopic.EquipmentItem -> R.string.builder_topic_equipment_item
            ChoiceTopic.EquipmentMode -> R.string.builder_topic_equipment_mode
            ChoiceTopic.Gold -> R.string.builder_topic_gold
        }

/**
 * The title of a choice: its topic, and the data's name when it has one ("Fighting Style"). What a level
 * replaces is named by what it replaces ("Replace a cantrip").
 */
@Composable
internal fun ChoiceSpec.title(): String {
    val path = id.value.substringAfter("#swap:", "")
    val name = label
    val swapped = swapNames[path.substringBefore(':')]?.let { stringResource(it) }
    val own = choiceNames[name]
    return when {
        isCopiedSpells -> stringResource(R.string.choice_copied_spells)
        topic == ChoiceTopic.Replaced && swapped != null -> stringResource(R.string.level_replace_option, swapped)
        topic == ChoiceTopic.Replaced && path.startsWith("cantrips:") -> stringResource(R.string.level_replace_cantrip)
        topic == ChoiceTopic.Replaced && step == BuilderStep.Spells -> stringResource(R.string.level_replace_spell)
        topic == ChoiceTopic.Replaced -> stringResource(R.string.level_replace_option, name.orEmpty())
        isReplacement -> stringResource(R.string.level_replacement)
        own != null && topic in namedByApp -> stringResource(own)
        name != null && topic in namedByData -> name
        else -> stringResource(topic.labelRes)
    }
}

/** Topics whose label is a name of the rules; on the others it only qualifies the title. */
private val namedByData = setOf(ChoiceTopic.OptionalFeatures, ChoiceTopic.FeatureOption, ChoiceTopic.FeatureWeapons)

/** Topics whose labels the app translates ([choiceNames]). */
private val namedByApp = setOf(ChoiceTopic.FeatureWeapons, ChoiceTopic.Plans)

private val choiceNames: Map<String?, Int> =
    mapOf(
        WeaponLabels.KENSEI_MELEE to R.string.choice_kensei_melee,
        WeaponLabels.KENSEI_RANGED to R.string.choice_kensei_ranged,
        WeaponLabels.KENSEI to R.string.choice_kensei,
        WeaponLabels.ONE_HANDED to R.string.choice_one_handed,
        ChoiceTopic.ARMOR_PLAN to R.string.choice_armor_plan,
    )

/** What the level replaces, by the path of its choices, when it is no option slot named by the data. */
private val swapNames =
    mapOf(
        "plans" to R.string.choice_plans,
        "forms" to R.string.choice_forms,
        "expertise" to R.string.builder_topic_expertise,
    )

/** What the player should know of an optional choice before making it. */
@get:StringRes
internal val ChoiceSpec.hint: Int?
    get() =
        when {
            topic == ChoiceTopic.OptionalClassFeatures -> R.string.choice_optional_hint
            isCopiedSpells -> R.string.choice_copied_hint
            else -> null
        }

/** What this optional choice swaps for something else: a language, a weapon of a customized origin. */
internal val ChoiceSpec.swapped: ChoiceOption? get() = insteadOf?.takeIf { optional }

/** What the label adds to the title: an alternative's name, the schools a spell must be of, Mystic Arcanum. */
internal val ChoiceSpec.qualifier: String? get() =
    label?.takeIf {
        topic !in namedByData + namedByApp &&
            !topicNamesItself
    }

private val ChoiceSpec.topicNamesItself: Boolean
    get() =
        topic == ChoiceTopic.Gold ||
            topic == ChoiceTopic.Alternative ||
            (topic == ChoiceTopic.Replaced && step == BuilderStep.Choices)

/** How an option is shown: skills, abilities and fixed keywords localised, entries by name. */
@Composable
internal fun ChoiceOption.label(): String = labelRes?.let { stringResource(it) } ?: ownName

/** [label] for code that is not composable, such as the filter of a lazy list. */
@Composable
internal fun rememberOptionLabels(): (ChoiceOption) -> String {
    val resources = LocalResources.current
    return remember(resources) { { option -> option.labelRes?.let(resources::getString) ?: option.ownName } }
}

private val ChoiceOption.ownName: String get() = name?.readable() ?: value.replaceFirstChar { it.titlecase() }

@get:StringRes
private val ChoiceOption.labelRes: Int?
    get() =
        Skill.fromId(value)?.labelRes ?: Ability.fromId(value)?.labelRes ?: when (value) {
            ChoiceTopic.EQUIPMENT_ITEMS -> R.string.builder_equipment_items

            ChoiceTopic.EQUIPMENT_GOLD -> R.string.builder_equipment_gold

            OPTION_SKILL -> R.string.builder_topic_skills

            OPTION_LANGUAGE -> R.string.builder_topic_languages

            FAVORED_HUMANOIDS -> R.string.level_enemy_humanoids

            in FAVORED_ENEMIES, in FAVORED_TERRAINS, in DAMAGE_TYPES -> keywordLabels.getValue(value)

            // Armour training of the species that a customized origin may swap.
            "light" -> ArmorTraining.Light.labelRes

            "medium" -> ArmorTraining.Medium.labelRes

            "heavy" -> ArmorTraining.Heavy.labelRes

            "shield" -> ArmorTraining.Shield.labelRes

            else -> null
        }

/** The name of a version of an entry as one says it: "Magic Initiate; Cleric" is Magic Initiate (Cleric). */
internal fun String.readable(): String {
    val parts = split("; ")
    return if (parts.size == 2 && '(' !in this) "${parts[0]} (${parts[1]})" else this
}

/** Creature types and terrains a 2014 ranger favors, damage types of an Elemental Adept. */
private val keywordLabels: Map<String, Int> =
    mapOf(
        "aberration" to R.string.level_enemy_aberration,
        "beast" to R.string.level_enemy_beast,
        "celestial" to R.string.level_enemy_celestial,
        "construct" to R.string.level_enemy_construct,
        "dragon" to R.string.level_enemy_dragon,
        "elemental" to R.string.level_enemy_elemental,
        "fey" to R.string.level_enemy_fey,
        "fiend" to R.string.level_enemy_fiend,
        "giant" to R.string.level_enemy_giant,
        "monstrosity" to R.string.level_enemy_monstrosity,
        "ooze" to R.string.level_enemy_ooze,
        "plant" to R.string.level_enemy_plant,
        "undead" to R.string.level_enemy_undead,
        "arctic" to R.string.level_terrain_arctic,
        "coast" to R.string.level_terrain_coast,
        "desert" to R.string.level_terrain_desert,
        "forest" to R.string.level_terrain_forest,
        "grassland" to R.string.level_terrain_grassland,
        "mountain" to R.string.level_terrain_mountain,
        "swamp" to R.string.level_terrain_swamp,
        "underdark" to R.string.level_terrain_underdark,
        "acid" to R.string.choice_damage_acid,
        "cold" to R.string.choice_damage_cold,
        "fire" to R.string.choice_damage_fire,
        "lightning" to R.string.choice_damage_lightning,
        "thunder" to R.string.choice_damage_thunder,
    )

/** A modifier or bonus with its sign: `+2`, `−1`. */
internal fun signed(value: Int): String = if (value >= 0) "+$value" else "−${-value}"

/** Coins in copper pieces as gold, silver and copper pieces ("15 gp 5 sp"). */
@Composable
internal fun coinsLabel(copper: Int): String {
    val gold = copper / CP_PER_GP
    val silver = copper % CP_PER_GP / CP_PER_SP
    val rest = copper % CP_PER_SP
    val parts =
        listOfNotNull(
            gold.takeIf { it > 0 || copper == 0 }?.let { stringResource(R.string.characters_coins_gp, it) },
            silver.takeIf { it > 0 }?.let { stringResource(R.string.characters_coins_sp, it) },
            rest.takeIf { it > 0 }?.let { stringResource(R.string.characters_coins_cp, it) },
        )
    return parts.joinToString(" ")
}

private const val CP_PER_GP = 100
private const val CP_PER_SP = 10

/** One line of equipment: "8 × Javelin", or a placeholder for an item still to pick. */
@Composable
internal fun ItemLine.label(): String {
    val name = if (unpicked) stringResource(R.string.builder_item_of_choice) else name
    return if (quantity > 1) stringResource(R.string.characters_item_quantity, quantity, name) else name
}

/** "Choose 2", "Choose 1". */
@Composable
internal fun chooseLabel(count: Int): String = pluralStringResource(R.plurals.builder_choose, count, count)

/** A readable name for an entry id that is not loaded: `item:thieves' tools|phb` → `Thieves' Tools`. */
internal fun EntryId.fallbackName(): String =
    value
        .substringAfter(':')
        .substringBefore('|')
        .split(' ')
        .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } }
