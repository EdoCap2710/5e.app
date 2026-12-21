package io.github.edocap2710.fiveeapp.core.rules

/**
 * A character as the ordered log of the player's decisions. The sheet is always recomputed from it
 * ([RulesEngine]), so undo, level-up and data updates stay consistent.
 *
 * [Decision.GainClassLevel] decisions add up in order; for every other decision the latest one on the
 * same subject replaces the earlier ones.
 */
data class CharacterLog(
    val edition: RulesEdition,
    val decisions: List<Decision> = emptyList(),
    /** Not a rule but what the player is offered; null for the books of the app's settings. */
    val books: CharacterBooks? = null,
) {
    operator fun plus(decision: Decision): CharacterLog = copy(decisions = decisions + decision)

    /** The class of each character level, in the order the levels were taken. */
    val levels: List<ClassLevel>
        get() {
            val reached = mutableMapOf<String, Int>()
            return decisions.filterIsInstance<Decision.GainClassLevel>().map { level ->
                val classLevel = (reached[level.classId] ?: 0) + 1
                reached[level.classId] = classLevel
                ClassLevel(level.classId, classLevel)
            }
        }

    /**
     * The log as it was at character level [level]: the later class levels are left out. Decisions that only
     * those levels allow stay in the log, where the engine ignores them and reports them as problems.
     */
    fun upToLevel(level: Int): CharacterLog {
        var taken = 0
        return copy(decisions = decisions.filter { it !is Decision.GainClassLevel || ++taken <= level })
    }
}

/**
 * The books a character is built from: those of the ready-made choice [preset], by its id, or [sources] as the
 * player turned them on. With a preset, [sources] are the books it had when it was chosen.
 */
data class CharacterBooks(
    val preset: String? = null,
    val sources: Set<String> = emptySet(),
)

/** The level [level] of the class [classId]: what a level of the character is, and the slot of an improvement. */
data class ClassLevel(
    val classId: String,
    val level: Int,
)

/** One decision of the player. Ids refer to the [RulesCatalog]. */
sealed interface Decision {
    /** Base scores before any increase, and the method that produced them. */
    data class SetAbilityScores(
        val method: AbilityScoreMethod,
        val scores: AbilityScores,
    ) : Decision

    /** The species; [size] picks one of its sizes when it offers several. */
    data class ChooseSpecies(
        val speciesId: String,
        val size: Size? = null,
    ) : Decision

    data class ChooseBackground(
        val backgroundId: String,
    ) : Decision

    /** 2024: +2 and +1, or +1 to three, among the background's abilities. */
    data class SetBackgroundAbilityIncreases(
        val increases: Map<Ability, Int>,
    ) : Decision

    /** One more level in [classId]; the first level of the character always takes the hit die's maximum. */
    data class GainClassLevel(
        val classId: String,
        val hitPoints: HitPointGain = HitPointGain.Average,
    ) : Decision

    data class ChooseSubclass(
        val classId: String,
        val subclassId: String,
    ) : Decision

    /** What the player takes at an Ability Score Improvement level of a class. */
    data class ImproveAbilities(
        val classId: String,
        val classLevel: Int,
        val improvement: Improvement,
    ) : Decision

    /** The options picked for a choice offered by the character's class, species, background or features. */
    data class MakeChoice(
        val choiceId: ChoiceId,
        val options: List<String>,
    ) : Decision

    /** What the character wears and wields; ids refer to [RulesCatalog.armor], shields and weapons. */
    data class Equip(
        val armorId: String? = null,
        val shieldId: String? = null,
        val weaponIds: List<String> = emptyList(),
    ) : Decision

    /** Everything the character carries; once there it stands for [Equip] and the starting equipment. */
    data class SetInventory(
        val inventory: Inventory,
    ) : Decision

    /**
     * Attacks as the player wrote them: [corrections] to computed ones by their key, and [added] ones. The engine
     * keeps them as they are, for the sheet.
     */
    data class SetAttacks(
        val corrections: Map<String, AttackText> = emptyMap(),
        val added: List<AttackText> = emptyList(),
    ) : Decision

    /** Replaces a computed value by hand; a null [value] removes the override. */
    data class Override(
        val key: StatKey,
        val value: Int?,
    ) : Decision
}

/** Hit points gained at a level after the first. */
sealed interface HitPointGain {
    /** The fixed value: half the hit die plus one. */
    data object Average : HitPointGain

    data class Rolled(
        val value: Int,
    ) : HitPointGain
}

/** The use of an Ability Score Improvement. */
sealed interface Improvement {
    /** +2 to one ability or +1 to two (the 2024 Ability Score Improvement feat works the same way). */
    data class Increase(
        val increases: Map<Ability, Int>,
    ) : Improvement

    /** A feat instead, with the choices it offers picked here so a repeatable feat can be taken again. */
    data class Feat(
        val featId: FeatureId,
        val choices: Map<ChoiceId, List<String>> = emptyMap(),
    ) : Improvement
}

/** A computed value that can be overridden by hand. */
sealed interface StatKey {
    /** Overriding a score also changes everything computed from it. */
    data class AbilityScore(
        val ability: Ability,
    ) : StatKey

    data object ProficiencyBonus : StatKey

    data class SavingThrow(
        val ability: Ability,
    ) : StatKey

    data class SkillBonus(
        val skill: Skill,
    ) : StatKey

    /** Passive Perception, Investigation or Insight. */
    data class Passive(
        val skill: Skill,
    ) : StatKey

    data object Initiative : StatKey

    data object MaxHitPoints : StatKey

    data object ArmorClass : StatKey

    /** Walking speed; a speed equal to it changes with it. */
    data object Speed : StatKey

    data class SpecialSpeed(
        val mode: SpeedMode,
    ) : StatKey

    data class HitDice(
        val die: HitDie,
    ) : StatKey

    data class SpellSaveDc(
        val classId: String,
    ) : StatKey

    data class SpellAttackBonus(
        val classId: String,
    ) : StatKey

    data class SpellSlots(
        val slotLevel: Int,
    ) : StatKey

    data object PactSlots : StatKey

    data object CarryingCapacity : StatKey

    data object DragLiftPush : StatKey
}
