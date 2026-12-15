package io.github.edocap2710.fiveeapp.core.rules

/** What a [RulesProblem.UnknownReference] points at. */
enum class ReferenceKind { Class, Subclass, Species, Background, Feat, Armor, Shield, Weapon }

/** Something in a decision log that breaks the rules. The sheet is still computed, ignoring or clamping it. */
sealed interface RulesProblem {
    data class UnknownReference(
        val kind: ReferenceKind,
        val id: String,
    ) : RulesProblem

    data class InvalidStandardArray(
        val scores: AbilityScores,
    ) : RulesProblem

    data class PointBuyOverBudget(
        val spent: Int,
        val budget: Int,
    ) : RulesProblem

    /** A base score outside what its [AbilityScoreMethod] can produce. */
    data class AbilityScoreOutOfRange(
        val ability: Ability,
        val score: Int,
        val allowed: IntRange,
    ) : RulesProblem

    /** An increase would raise [ability] to [score], above [cap]; the score stops at the cap. */
    data class AbilityAboveCap(
        val ability: Ability,
        val score: Int,
        val cap: Int,
    ) : RulesProblem

    data class SizeNotAvailable(
        val speciesId: String,
        val size: Size,
    ) : RulesProblem

    /** Not +2/+1 or +1/+1/+1 among the background's abilities, or a background without ability increases. */
    data class InvalidBackgroundIncreases(
        val increases: Map<Ability, Int>,
    ) : RulesProblem

    /** More class levels than [MAX_CHARACTER_LEVEL]; the extra levels are ignored. */
    data class TooManyLevels(
        val levels: Int,
    ) : RulesProblem

    /**
     * Multiclassing into [classId] needs the requirement of every current class and of the new one;
     * [unmetClassId]'s requirement is not met by the scores at that point of the log.
     */
    data class MulticlassPrerequisiteNotMet(
        val classId: String,
        val unmetClassId: String,
        val requirement: AbilityRequirement,
    ) : RulesProblem

    data class HitPointRollOutOfRange(
        val classId: String,
        val classLevel: Int,
        val value: Int,
        val die: HitDie,
    ) : RulesProblem

    /** The subclass belongs to another class, or the class has not reached its subclass level. */
    data class SubclassNotAvailable(
        val classId: String,
        val subclassId: String,
    ) : RulesProblem

    /** The class does not give an improvement at that level, or has not reached it. */
    data class AbilityScoreImprovementNotAvailable(
        val classId: String,
        val classLevel: Int,
    ) : RulesProblem

    /** Not +2 to one ability or +1 to two. */
    data class InvalidAbilityScoreImprovement(
        val classId: String,
        val classLevel: Int,
        val increases: Map<Ability, Int>,
    ) : RulesProblem

    /** A non-repeatable feat taken more than once. */
    data class DuplicateFeat(
        val featId: FeatureId,
    ) : RulesProblem

    /** A choice that none of the character's sources offers. */
    data class ChoiceNotAvailable(
        val choiceId: ChoiceId,
    ) : RulesProblem

    /** More options than the choice allows; only the first [allowed] count. */
    data class TooManyOptions(
        val choiceId: ChoiceId,
        val chosen: Int,
        val allowed: Int,
    ) : RulesProblem

    data class OptionNotAllowed(
        val choiceId: ChoiceId,
        val option: String,
    ) : RulesProblem

    data class DuplicateOption(
        val choiceId: ChoiceId,
        val option: String,
    ) : RulesProblem

    /** Expertise in a skill or tool the character is not proficient in. */
    data class ExpertiseWithoutProficiency(
        val choiceId: ChoiceId,
        val option: String,
    ) : RulesProblem

    /** Something about what the character wears, wields or carries. The player may keep it that way. */
    sealed interface Equipment : RulesProblem

    /** More than one suit of armour worn; only the best one counts. */
    data class SeveralArmors(
        val count: Int,
    ) : Equipment

    /** More than one shield worn; only the best one counts. */
    data class SeveralShields(
        val count: Int,
    ) : Equipment

    /** A shield and a weapon in the same hand. */
    data object ShieldInOffHand : Equipment

    /** Armour or a shield ([itemId]) worn without the training. */
    data class ArmorWithoutTraining(
        val itemId: String,
    ) : Equipment

    data class TooManyAttuned(
        val count: Int,
        val limit: Int,
    ) : Equipment

    /** Two copies of the item [itemId] attuned; they count once. */
    data class AttunedTwice(
        val itemId: String,
    ) : Equipment

    /** Weights in pounds. */
    data class TooMuchWeight(
        val weight: Double,
        val capacity: Double,
    ) : Equipment
}

/** A decision the player still has to make; not an error. */
sealed interface PendingDecision {
    data object AbilityScores : PendingDecision

    data object Species : PendingDecision

    data object SpeciesSize : PendingDecision

    data object Background : PendingDecision

    data object BackgroundAbilityIncreases : PendingDecision

    data object FirstClassLevel : PendingDecision

    data class Subclass(
        val classId: String,
    ) : PendingDecision

    data class AbilityScoreImprovement(
        val classId: String,
        val classLevel: Int,
    ) : PendingDecision

    /** [remaining] more options to pick for the choice [choiceId]. */
    data class Choice(
        val choiceId: ChoiceId,
        val kind: ChoiceKind,
        val remaining: Int,
    ) : PendingDecision
}
