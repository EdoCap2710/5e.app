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

/** Damage dice (or a flat number) and what is added to them. */
data class DamageRoll(
    val dice: String,
    val bonus: Int,
)

/** What a bonus to attack or damage rolls is made of. */
enum class BonusSource { Ability, Proficiency, Magic, Feature }

/** The shot of a ranged weapon with magic ammunition the character carries. */
data class AmmunitionShot(
    val itemId: String,
    /** The [InventoryLine.key] of the ammunition. */
    val line: Int,
    val attackBonus: Int,
    val damage: DamageRoll,
)

/** An attack with a weapon in use, or an unarmed strike ([UNARMED_STRIKE]). */
data class WeaponAttack(
    val weaponId: String,
    val ability: Ability,
    val proficient: Boolean,
    val attackBonus: Int,
    val damage: String,
    val damageBonus: Int,
    val damageType: String? = null,
    /** The damage of a versatile weapon in two hands, if both are free. */
    val twoHanded: DamageRoll? = null,
    /** The damage of a melee weapon when thrown, if it is not the same. */
    val thrown: DamageRoll? = null,
    /** The extra attack of two-weapon fighting. */
    val offHand: Boolean = false,
    /** The [InventoryLine.key] of the weapon, if it comes from an inventory. */
    val line: Int? = null,
    /** The bonus action strike with the other end of a polearm. */
    val polearmStrike: Boolean = false,
    /** Attacks the Attack action has with this weapon; 1 for those that take a bonus action. */
    val attacksPerAction: Int = 1,
    /** A magic weapon that does nothing magic until its wielder is attuned to it. */
    val unattuned: Boolean = false,
    /** What else a hit can deal. */
    val extras: List<AttackExtra> = emptyList(),
    /** With each kind of magic ammunition carried. */
    val ammunition: List<AmmunitionShot> = emptyList(),
    /** What [attackBonus] is made of; parts of 0 are left out. */
    val attackParts: Map<BonusSource, Int> = emptyMap(),
    /** What [damageBonus] is made of. */
    val damageParts: Map<BonusSource, Int> = emptyMap(),
) {
    companion object {
        const val UNARMED_STRIKE = "unarmed strike"
    }
}

/** What the character carries, in numbers. */
data class LoadSummary(
    /** Pounds, coins included. */
    val weight: Double = 0.0,
    /** Items the character is attuned to. */
    val attuned: Int = 0,
    val attunementLimit: Int = ATTUNEMENT_LIMIT,
)

/** Magic items a character can be attuned to at once, unless a feature says more (both editions). */
const val ATTUNEMENT_LIMIT = 3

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
    /** The numbers of spells that come from no class: [SpellcastingLine.classId] is what gives them. */
    val grantedSpellcasting: List<SpellcastingLine> = emptyList(),
    val load: LoadSummary = LoadSummary(),
    /** Speeds other than walking, in feet: only those the character has or that were set by hand. */
    val specialSpeeds: Map<SpeedMode, StatValue<Int>> = emptyMap(),
)

/** The result of evaluating a log: the sheet, what breaks the rules, and what is still to decide. */
data class Evaluation(
    val sheet: CharacterSheet,
    val problems: List<RulesProblem>,
    val pending: List<PendingDecision>,
)
