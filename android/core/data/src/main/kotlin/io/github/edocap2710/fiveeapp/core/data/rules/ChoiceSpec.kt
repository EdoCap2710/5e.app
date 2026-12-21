package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.ABILITY_SCORE_CAP
import io.github.edocap2710.fiveeapp.core.rules.ChoiceDefinition
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ChoiceKind
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Skill

/** What a choice is about; decides how the builder groups and titles it and which engine kind it has. */
enum class ChoiceTopic(
    val kind: ChoiceKind,
) {
    Skills(ChoiceKind.Skill),
    Expertise(ChoiceKind.Expertise),
    Tools(ChoiceKind.Tool),
    Languages(ChoiceKind.Language),
    SkillsOrTools(ChoiceKind.SkillOrTool),

    /** Mixed proficiencies the engine cannot apply (kept as picked). */
    Proficiencies(ChoiceKind.Other),
    Weapons(ChoiceKind.Other),
    SavingThrows(ChoiceKind.SavingThrow),

    /** Damage resistances, immunities and vulnerabilities, condition immunities. */
    Resistances(ChoiceKind.Other),
    Feats(ChoiceKind.Feature),

    /** A slot of optional features or feats named by the data ([ChoiceSpec.label]): fighting style, invocations. */
    OptionalFeatures(ChoiceKind.Feature),
    AbilityIncrease(ChoiceKind.AbilityIncrease),

    /** Which of several alternatives of a grant the character gets; options are 1-based indexes. */
    Alternative(ChoiceKind.Other),

    /** A choice a class feature describes in prose only (Divine Order, …); [ChoiceSpec.label] names it. */
    FeatureOption(ChoiceKind.Other),
    WeaponMastery(ChoiceKind.Other),

    /** Weapons a feature is about (a kensei's, a Dedicated Weapon); [ChoiceSpec.label] is one of [WeaponLabels]. */
    FeatureWeapons(ChoiceKind.Other),

    /** The magic item plans of a 2024 artificer. */
    Plans(ChoiceKind.Other),

    /** The beasts a 2024 druid can turn into. */
    KnownForms(ChoiceKind.Other),

    /** Class features the player may take or not (Tasha's), some in place of a standard one. */
    OptionalClassFeatures(ChoiceKind.Other),

    /** 2014: whether the origin is customized (Tasha's); its only option is [CUSTOM_ORIGIN]. */
    CustomOrigin(ChoiceKind.Other),

    /** 2014: a weapon or tool in place of a proficiency of the species. */
    ProficiencySwap(ChoiceKind.Other),

    /** The ability of spells granted by a species, feat or background. */
    SpellAbility(ChoiceKind.Other),

    /** Spells picked for a species, feat or background. */
    Spells(ChoiceKind.Other),
    Cantrips(ChoiceKind.Other),

    /** Spells known or prepared by a class. */
    ClassSpells(ChoiceKind.Other),
    Spellbook(ChoiceKind.Other),

    /** A spell or option given up at a level up for the one picked in the choice that follows ([ChoiceSpec.id]). */
    Replaced(ChoiceKind.Other),

    /** One option of a starting equipment group; options are the group's labels. */
    EquipmentOption(ChoiceKind.Other),

    /** One item of a pool in the starting equipment ("a martial weapon"). */
    EquipmentItem(ChoiceKind.Other),

    /** 2014: the class's equipment or its starting gold; options [EQUIPMENT_ITEMS] and [EQUIPMENT_GOLD]. */
    EquipmentMode(ChoiceKind.Other),

    /** 2014: the rolled starting gold, in gold pieces. */
    Gold(ChoiceKind.Other),
    ;

    companion object {
        /** Topics whose picks say how a feature or feat is set: they are listed beside its name. */
        val FEATURE_PICKS = setOf(FeatureOption, FeatureWeapons, Plans, KnownForms)

        const val EQUIPMENT_ITEMS = "items"
        const val EQUIPMENT_GOLD = "gold"
        const val CUSTOM_ORIGIN = "custom"

        /** The label of the plan of a 2024 Armorer that must be an armour. */
        const val ARMOR_PLAN = "Armor"
    }
}

/** One option of a choice: its stored [value] and, for entries, the [entryId] to open and its [name]. */
data class ChoiceOption(
    val value: String,
    val name: String? = null,
    val entryId: EntryId? = null,
    /** Source book of the entry. */
    val source: String? = null,
    /** What an equipment option contains. */
    val items: List<ItemLine> = emptyList(),
    /** Coins an equipment option contains, in copper pieces. */
    val coinsCp: Int = 0,
    /** The entry's one-line description in the compendium ("Level 3 Evocation"), in the content's language. */
    val detail: String? = null,
    /** 0 for a cantrip; null when the option is no spell. */
    val spellLevel: Int? = null,
    /** The standard feature an optional one replaces, by name. */
    val replaces: String? = null,
) {
    companion object {
        /** A skill, linked to its entry in the core book of [edition]. */
        fun of(
            skill: Skill,
            edition: RulesEdition,
        ): ChoiceOption {
            val book = if (edition == RulesEdition.Edition2014) "phb" else "xphb"
            return ChoiceOption(skill.id, entryId = EntryId("skill:${skill.id.replace('-', ' ')}|$book"))
        }
    }
}

/**
 * A choice the builder offers, as the engine's [ChoiceDefinition] plus what the screen needs to show it.
 * [anyOption] means the engine accepts any option (expertise in any proficiency, a gold amount); the
 * screen then offers [options] if it has any, or asks for a value.
 */
data class ChoiceSpec(
    val id: ChoiceId,
    val topic: ChoiceTopic,
    val count: Int,
    val options: List<ChoiceOption>,
    /** The class, species, background or feat that offers the choice. */
    val sourceId: EntryId,
    val sourceName: String,
    /** A name from the data (the slot "Eldritch Invocations", an alternative's name), if any. */
    val label: String? = null,
    val anyOption: Boolean = false,
    val amount: Int = 1,
    val maximum: Int = ABILITY_SCORE_CAP,
    /** The character level that brings the choice; 1 for the species, the background and their feats. */
    val level: Int = 1,
    /** The player may leave it empty. */
    val optional: Boolean = false,
    /** Picks replaced at a later level: they stay picked here but the character no longer has them. */
    val replaced: Set<String> = emptySet(),
    /** Set for the choices of a feat taken at an Ability Score Improvement: their picks are stored with it. */
    val improvement: ClassLevel? = null,
    /**
     * What the pick stands in place of: a proficiency or cantrip the character already has, or for an [optional]
     * choice something of the species that may be swapped.
     */
    val insteadOf: ChoiceOption? = null,
    /** A skill the character already has can be picked too: it becomes expertise. */
    val raisesKnown: Boolean = false,
) {
    fun toDefinition(): ChoiceDefinition =
        ChoiceDefinition(
            id = id,
            kind = topic.kind,
            count = count,
            options = if (anyOption) emptyList() else options.map { it.value },
            amount = amount,
            maximum = maximum,
            optional = optional,
            replaced = replaced,
        )
}
