package io.github.edocap2710.fiveeapp.core.sheet

/** The six abilities, in the order the sheets list them. */
enum class Ability { Strength, Dexterity, Constitution, Intelligence, Wisdom, Charisma }

/** The 18 skills, in alphabetical (2014 sheet) order, with the ability each one uses. */
enum class Skill(
    val ability: Ability,
) {
    Acrobatics(Ability.Dexterity),
    AnimalHandling(Ability.Wisdom),
    Arcana(Ability.Intelligence),
    Athletics(Ability.Strength),
    Deception(Ability.Charisma),
    History(Ability.Intelligence),
    Insight(Ability.Wisdom),
    Intimidation(Ability.Charisma),
    Investigation(Ability.Intelligence),
    Medicine(Ability.Wisdom),
    Nature(Ability.Intelligence),
    Perception(Ability.Wisdom),
    Performance(Ability.Charisma),
    Persuasion(Ability.Charisma),
    Religion(Ability.Intelligence),
    SleightOfHand(Ability.Dexterity),
    Stealth(Ability.Dexterity),
    Survival(Ability.Wisdom),
}

/** The armour training marks of the 2024 sheet. */
enum class ArmorTraining { Light, Medium, Heavy, Shields }

/** Columns of an attack row; the 2014 sheet has no [Notes] column. */
enum class AttackColumn { Name, AttackBonus, Damage, Notes }

/** Text columns of a row of the 2024 spell list. */
enum class SpellColumn { Level, Name, CastingTime, Range, Notes }

/** Marks of a row of the 2024 spell list. */
enum class SpellTag { Concentration, Ritual, Material }

/**
 * One box of an official character sheet, named by what it means rather than by its PDF field.
 *
 * A sheet maps only the fields it has (see [SheetTemplate]); values for the others are ignored. Rows, slots and
 * indices are 0-based; spell levels run from 0 (cantrips) to 9.
 */
sealed interface SheetField {
    /** A box that holds text. */
    sealed interface Text : SheetField

    /** A box that is either marked or empty: proficiency, death save, prepared spell and the like. */
    sealed interface Mark : SheetField
}

/** Text boxes that occur at most once per sheet. */
enum class SheetText : SheetField.Text {
    CharacterName,
    PlayerName,

    /** 2014: class and level in one box. */
    ClassAndLevel,

    /** 2024: class name. */
    Class,

    /** 2024: subclass name. */
    Subclass,

    /** 2024: character level. */
    Level,
    Background,
    Species,
    Alignment,
    ExperiencePoints,

    /** 2024: creature size. */
    Size,
    ArmorClass,

    /** 2024: the lower box of the armour class shield, above the Shield mark. */
    ShieldBonus,
    Initiative,
    Speed,
    ProficiencyBonus,
    PassivePerception,
    HitPointMaximum,
    HitPointsCurrent,
    HitPointsTemporary,
    HitDiceTotal,

    /** 2014: hit dice left. */
    HitDiceCurrent,

    /** 2024: hit dice spent. */
    HitDiceSpent,
    PersonalityTraits,
    Ideals,
    Bonds,
    Flaws,

    /** 2014: free text under the attack rows. */
    AttacksAndSpellcasting,

    /** 2014: armour, weapon and tool proficiencies plus languages in one box. */
    OtherProficienciesAndLanguages,

    /** 2024: weapon proficiencies. */
    WeaponProficiencies,

    /** 2024: tool proficiencies. */
    ToolProficiencies,

    /** 2024: languages. */
    Languages,
    Equipment,

    /** 2014: features and traits; text that does not fit continues in "Additional features & traits". */
    FeaturesAndTraits,

    /** 2024: class features, in two columns. */
    ClassFeatures,

    /** 2024: species traits. */
    SpeciesTraits,

    /** 2024: feats. */
    Feats,
    CopperPieces,
    SilverPieces,
    ElectrumPieces,
    GoldPieces,
    PlatinumPieces,
    Age,
    Height,
    Weight,
    Eyes,
    Skin,
    Hair,

    /** 2024: appearance as free text. */
    Appearance,
    AlliesAndOrganizations,
    FactionName,

    /** 2014: backstory; 2024: backstory and personality. */
    Backstory,
    Treasure,

    /** 2014: spellcasting class. */
    SpellcastingClass,
    SpellcastingAbility,

    /** 2024: spellcasting ability modifier. */
    SpellcastingModifier,
    SpellSaveDc,
    SpellAttackBonus,
}

/** Marks that occur at most once per sheet. */
enum class SheetMark : SheetField.Mark {
    Inspiration,

    /** 2024: the Shield mark under the armour class. */
    ShieldEquipped,
}

/** Ability score, e.g. "15". */
data class AbilityScore(
    val ability: Ability,
) : SheetField.Text

/** Ability modifier, e.g. "+2". */
data class AbilityModifier(
    val ability: Ability,
) : SheetField.Text

/** Saving throw bonus. */
data class SavingThrowBonus(
    val ability: Ability,
) : SheetField.Text

/** Saving throw proficiency mark. */
data class SavingThrowProficiency(
    val ability: Ability,
) : SheetField.Mark

/** Skill bonus. */
data class SkillBonus(
    val skill: Skill,
) : SheetField.Text

/** Skill proficiency mark (the sheets have no separate expertise mark). */
data class SkillProficiency(
    val skill: Skill,
) : SheetField.Mark

/** 2024: armour training mark. */
data class ArmorTrainingMark(
    val training: ArmorTraining,
) : SheetField.Mark

/** Death save success mark [index] (0 to 2). */
data class DeathSaveSuccess(
    val index: Int,
) : SheetField.Mark {
    init {
        require(index in 0..2) { "death save index out of range: $index" }
    }
}

/** Death save failure mark [index] (0 to 2). */
data class DeathSaveFailure(
    val index: Int,
) : SheetField.Mark {
    init {
        require(index in 0..2) { "death save index out of range: $index" }
    }
}

/** One cell of the attack table. */
data class AttackCell(
    val row: Int,
    val column: AttackColumn,
) : SheetField.Text {
    init {
        require(row >= 0) { "negative attack row: $row" }
    }
}

/** Number of spell slots of a level (1 to 9). */
data class SpellSlotsTotal(
    val level: Int,
) : SheetField.Text {
    init {
        require(level in 1..9) { "spell slot level out of range: $level" }
    }
}

/** 2014: spell slots of a level (1 to 9) already expended, as text. */
data class SpellSlotsExpended(
    val level: Int,
) : SheetField.Text {
    init {
        require(level in 1..9) { "spell slot level out of range: $level" }
    }
}

/** 2024: the expended mark [index] of a spell slot level (1 to 9). */
data class SpellSlotExpendedMark(
    val level: Int,
    val index: Int,
) : SheetField.Mark {
    init {
        require(level in 1..9) { "spell slot level out of range: $level" }
        require(index >= 0) { "negative slot index: $index" }
    }
}

/** 2014: name of the spell in [row] of the block of [level] (0 = cantrips). */
data class SpellByLevelName(
    val level: Int,
    val row: Int,
) : SheetField.Text {
    init {
        require(level in 0..9) { "spell level out of range: $level" }
        require(row >= 0) { "negative spell row: $row" }
    }
}

/** 2014: prepared mark of the spell in [row] of the block of [level] (1 to 9; cantrips have none). */
data class SpellByLevelPrepared(
    val level: Int,
    val row: Int,
) : SheetField.Mark {
    init {
        require(level in 1..9) { "spell level out of range: $level" }
        require(row >= 0) { "negative spell row: $row" }
    }
}

/** 2024: one text cell of the spell list. */
data class SpellListCell(
    val row: Int,
    val column: SpellColumn,
) : SheetField.Text {
    init {
        require(row >= 0) { "negative spell row: $row" }
    }
}

/** 2024: one mark (concentration, ritual, material) of the spell list. */
data class SpellListTag(
    val row: Int,
    val tag: SpellTag,
) : SheetField.Mark {
    init {
        require(row >= 0) { "negative spell row: $row" }
    }
}

/** 2024: name of the magic item attuned in [slot]. */
data class AttunedItem(
    val slot: Int,
) : SheetField.Text {
    init {
        require(slot >= 0) { "negative attunement slot: $slot" }
    }
}

/** 2024: mark next to the attunement [slot]. */
data class AttunedItemMark(
    val slot: Int,
) : SheetField.Mark {
    init {
        require(slot >= 0) { "negative attunement slot: $slot" }
    }
}
