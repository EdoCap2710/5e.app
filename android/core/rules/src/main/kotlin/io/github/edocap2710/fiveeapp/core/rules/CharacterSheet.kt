package io.github.edocap2710.fiveeapp.core.rules

/** A computed value and the player's override of it, if any. */
data class StatValue<T : Number>(
    val computed: T,
    val override: T? = null,
) {
    /** The value to show and use. */
    val value: T get() = override ?: computed

    val isOverridden: Boolean get() = override != null
}

/** Levels in one class, in the order the classes were first taken. */
data class ClassSummary(
    val classId: String,
    val level: Int,
    val subclassId: String?,
)

data class AbilityLine(
    val score: StatValue<Int>,
    val modifier: Int,
)

/** A saving throw or a skill: how proficient the character is and the total bonus. */
data class CheckLine(
    val proficiency: ProficiencyLevel,
    val bonus: StatValue<Int>,
)

/** Spell save DC and spell attack bonus of one casting class. */
data class SpellcastingLine(
    val classId: String,
    val ability: Ability,
    val saveDc: StatValue<Int>,
    val attackBonus: StatValue<Int>,
)

data class PactMagicLine(
    val slots: StatValue<Int>,
    val slotLevel: Int,
)

/** An attack with an equipped weapon. */
data class WeaponAttack(
    val weaponId: String,
    val ability: Ability,
    val proficient: Boolean,
    val attackBonus: Int,
    val damage: String,
    val damageBonus: Int,
)

data class ProficiencySummary(
    val armor: Set<ArmorTraining>,
    val weapons: Set<WeaponProficiency>,
    val tools: Set<String>,
    val toolExpertise: Set<String>,
    val languages: Set<String>,
)

/** Everything the engine computes from a [CharacterLog]. Values carry their manual override, if any. */
data class CharacterSheet(
    val edition: RulesEdition,
    /** Total of all class levels; 0 before the first level is taken. */
    val characterLevel: Int,
    val classes: List<ClassSummary>,
    val speciesId: String?,
    val backgroundId: String?,
    val size: Size,
    val abilities: Map<Ability, AbilityLine>,
    val proficiencyBonus: StatValue<Int>,
    val savingThrows: Map<Ability, CheckLine>,
    val skills: Map<Skill, CheckLine>,
    val passivePerception: StatValue<Int>,
    val passiveInvestigation: StatValue<Int>,
    val passiveInsight: StatValue<Int>,
    val initiative: StatValue<Int>,
    val maxHitPoints: StatValue<Int>,
    /** Hit dice per die size, for multiclass characters with mixed dice. */
    val hitDice: Map<HitDie, StatValue<Int>>,
    val armorClass: StatValue<Int>,
    /** Walking speed in feet. */
    val speed: StatValue<Int>,
    val spellcasting: List<SpellcastingLine>,
    /** Spell slots per level, index 0 being 1st level; Pact Magic is in [pactMagic]. */
    val spellSlots: List<StatValue<Int>>,
    val pactMagic: PactMagicLine?,
    val carryingCapacity: StatValue<Double>,
    val dragLiftPush: StatValue<Double>,
    val proficiencies: ProficiencySummary,
    /** Active features, feats and traits, for showing their text; only some have a computed effect. */
    val features: List<FeatureId>,
    /** Choices of kind [ChoiceKind.Other], as picked. */
    val otherChoices: Map<ChoiceId, List<String>>,
    val weaponAttacks: List<WeaponAttack>,
)

/** The result of evaluating a log: the sheet, what breaks the rules, and what is still to decide. */
data class Evaluation(
    val sheet: CharacterSheet,
    val problems: List<RulesProblem>,
    val pending: List<PendingDecision>,
)
