package io.github.edocap2710.fiveeapp.core.rules

/** Stable id of a feature, feat or trait; the key of the effect registry ([CuratedEffects]). */
@JvmInline
value class FeatureId(
    val value: String,
) {
    override fun toString(): String = value
}

/** Stable id of a choice offered by a class, species, background, feat or feature. */
@JvmInline
value class ChoiceId(
    val value: String,
) {
    override fun toString(): String = value
}

/** Hit die of a class. [average] is the fixed hit point gain per level instead of rolling. */
enum class HitDie(
    val sides: Int,
) {
    D6(6),
    D8(8),
    D10(10),
    D12(12),
    ;

    val average: Int get() = sides / 2 + 1
}

/** What a kind of choice picks; option ids are interpreted accordingly. */
enum class ChoiceKind {
    /** A skill proficiency; options are [Skill.id]s. */
    Skill,

    /** Expertise in a skill ([Skill.id]) or a tool (tool id) the character is proficient in. */
    Expertise,

    /** A saving throw proficiency; options are [Ability.id]s. */
    SavingThrow,

    /** [ChoiceDefinition.count] different abilities ([Ability.id]s) each increase by [ChoiceDefinition.amount]. */
    AbilityIncrease,

    /** A tool proficiency; options are tool ids. */
    Tool,

    /** A skill or a tool proficiency (2024 Skilled): an option that is a [Skill.id] is a skill, any other a tool id. */
    SkillOrTool,

    /** A language; options are language ids. */
    Language,

    /** A feature, feat or optional feature (fighting style, invocation…); options are [FeatureId]s. */
    Feature,

    /** Anything the engine does not compute with; kept as picked. */
    Other,
}

/**
 * A choice: pick [count] different options. An empty [options] list means any option of the [kind]
 * (any skill, any ability, …). [amount] and [maximum] only apply to [ChoiceKind.AbilityIncrease].
 */
data class ChoiceDefinition(
    val id: ChoiceId,
    val kind: ChoiceKind,
    val count: Int = 1,
    val options: List<String> = emptyList(),
    val amount: Int = 1,
    val maximum: Int = ABILITY_SCORE_CAP,
    /** The player may leave it empty or half made (replacing a spell at a level up): nothing is pending then. */
    val optional: Boolean = false,
    /** Picks the player has since replaced: they still fill the choice but no longer count. */
    val replaced: Set<String> = emptySet(),
)

/** What a source (class level, species, background, feat) gives a character. */
data class Grants(
    val savingThrows: Set<Ability> = emptySet(),
    val skills: Set<Skill> = emptySet(),
    /** Skills with expertise, as far as the character is proficient in them. */
    val expertise: Set<Skill> = emptySet(),
    val armor: Set<ArmorTraining> = emptySet(),
    val weapons: Set<WeaponProficiency> = emptySet(),
    val tools: Set<String> = emptySet(),
    val languages: Set<String> = emptySet(),
    /** Fixed increases, such as a 2014 species' +2 Constitution; capped at [ABILITY_SCORE_CAP]. */
    val abilityIncreases: Map<Ability, Int> = emptyMap(),
    val features: List<FeatureId> = emptyList(),
    val choices: List<ChoiceDefinition> = emptyList(),
)

/** Minimum ability scores: met if any alternative in [anyOf] is met in full. Empty means no requirement. */
data class AbilityRequirement(
    val anyOf: List<Map<Ability, Int>>,
) {
    /** True if [scores] meet the requirement. */
    fun isMetBy(scores: AbilityScores): Boolean =
        anyOf.isEmpty() || anyOf.any { minimums -> minimums.all { (ability, minimum) -> scores[ability] >= minimum } }

    companion object {
        val None = AbilityRequirement(emptyList())

        /** Every listed minimum, e.g. Strength 13 and Charisma 13 for a paladin. */
        fun allOf(vararg minimums: Pair<Ability, Int>): AbilityRequirement =
            AbilityRequirement(listOf(minimums.toMap()))

        /** Any one listed minimum, e.g. Strength 13 or Dexterity 13 for a fighter. */
        fun anyOf(vararg minimums: Pair<Ability, Int>): AbilityRequirement =
            AbilityRequirement(minimums.map { mapOf(it) })
    }
}

/**
 * How a class's levels count towards spell slots.
 *
 * Multiclassed, a [Half] caster counts half its levels, rounded down in 2014 and up in 2024; an
 * [Artificer] counts half rounded up in both; a [Third] caster counts a third, rounded down. A single
 * casting class uses its own table, which equals the full caster table at its levels divided by 2 or
 * 3, rounded up. [Pact] magic has its own slots and never mixes with the others.
 */
enum class CasterProgression { Full, Half, Third, Pact, Artificer }

/** A class's or subclass's Spellcasting (or Pact Magic) feature, gained at class level [firstLevel]. */
data class Spellcasting(
    val ability: Ability,
    val progression: CasterProgression,
    val firstLevel: Int = 1,
)

/** A class's rules data. */
data class ClassDefinition(
    val id: String,
    val hitDie: HitDie,
    /** Proficiencies (saving throws included) and choices of a character whose first class this is. */
    val startingGrants: Grants,
    /** Required in both the current classes and the new one to multiclass. */
    val multiclassRequirement: AbilityRequirement = AbilityRequirement.None,
    /** What a character gets when this class is not their first one. */
    val multiclassGrants: Grants = Grants(),
    val spellcasting: Spellcasting? = null,
    val subclassLevel: Int = 3,
    /** Class levels that give an Ability Score Improvement (or, in 2024, a feat). */
    val abilityScoreImprovementLevels: Set<Int> = emptySet(),
    /** Features and choices gained at each class level. */
    val progression: Map<Int, Grants> = emptyMap(),
)

/** A subclass's rules data; [spellcasting] makes a third caster such as the Eldritch Knight. */
data class SubclassDefinition(
    val id: String,
    val classId: String,
    val progression: Map<Int, Grants> = emptyMap(),
    val spellcasting: Spellcasting? = null,
)

/** A species (race) with its sizes to choose from and its walking speed in feet. */
data class SpeciesDefinition(
    val id: String,
    val sizes: Set<Size> = setOf(Size.Medium),
    val speed: Int = 30,
    val grants: Grants = Grants(),
    /** What its body does to the numbers: wings, scales, a shell. */
    val effect: FeatureEffect? = null,
)

/** A background; [abilityOptions] are the three abilities a 2024 background can increase (empty in 2014). */
data class BackgroundDefinition(
    val id: String,
    val abilityOptions: Set<Ability> = emptySet(),
    val grants: Grants = Grants(),
)

/** A feat; its id is the [FeatureId] it becomes once taken. */
data class FeatDefinition(
    val id: FeatureId,
    val grants: Grants = Grants(),
    val repeatable: Boolean = false,
)

/** Everything the engine can look up by id: the per-book content mapped onto the rules model. */
class RulesCatalog(
    classes: Collection<ClassDefinition> = emptyList(),
    subclasses: Collection<SubclassDefinition> = emptyList(),
    species: Collection<SpeciesDefinition> = emptyList(),
    backgrounds: Collection<BackgroundDefinition> = emptyList(),
    feats: Collection<FeatDefinition> = emptyList(),
    armor: Collection<Armor> = emptyList(),
    shields: Collection<Shield> = emptyList(),
    weapons: Collection<Weapon> = emptyList(),
    items: Collection<ItemDefinition> = emptyList(),
    /** The ability of spells that come from no class, by the species, background or feat that gives them. */
    val spellSources: Map<String, Ability> = emptyMap(),
    /**
     * Feats taken as an Ability Score Improvement, by the class level that gave it. Two takings of a repeatable
     * feat differ in their choices, so each slot has its own definition; a slot without one uses [feats].
     */
    val improvementFeats: Map<ClassLevel, FeatDefinition> = emptyMap(),
    /**
     * What a repeatable feat gives the second time it is taken, the third and so on, each with its own choices: the
     * species and the background can both give Skilled. The first time is in [feats].
     */
    val repeatedFeats: Map<FeatureId, List<FeatDefinition>> = emptyMap(),
) {
    val classes: Map<String, ClassDefinition> = classes.associateBy { it.id }
    val subclasses: Map<String, SubclassDefinition> = subclasses.associateBy { it.id }
    val species: Map<String, SpeciesDefinition> = species.associateBy { it.id }
    val backgrounds: Map<String, BackgroundDefinition> = backgrounds.associateBy { it.id }
    val feats: Map<FeatureId, FeatDefinition> = feats.associateBy { it.id }
    val armor: Map<String, Armor> = armor.associateBy { it.id }
    val shields: Map<String, Shield> = shields.associateBy { it.id }
    val weapons: Map<String, Weapon> = weapons.associateBy { it.id }
    val items: Map<String, ItemDefinition> = items.associateBy { it.id }
}
