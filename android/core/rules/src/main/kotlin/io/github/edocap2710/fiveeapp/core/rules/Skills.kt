package io.github.edocap2710.fiveeapp.core.rules

/** The eighteen skills with the ability each uses; [id] is the stable id used in choices and data. */
enum class Skill(
    val id: String,
    val ability: Ability,
) {
    Acrobatics("acrobatics", Ability.Dexterity),
    AnimalHandling("animal-handling", Ability.Wisdom),
    Arcana("arcana", Ability.Intelligence),
    Athletics("athletics", Ability.Strength),
    Deception("deception", Ability.Charisma),
    History("history", Ability.Intelligence),
    Insight("insight", Ability.Wisdom),
    Intimidation("intimidation", Ability.Charisma),
    Investigation("investigation", Ability.Intelligence),
    Medicine("medicine", Ability.Wisdom),
    Nature("nature", Ability.Intelligence),
    Perception("perception", Ability.Wisdom),
    Performance("performance", Ability.Charisma),
    Persuasion("persuasion", Ability.Charisma),
    Religion("religion", Ability.Intelligence),
    SleightOfHand("sleight-of-hand", Ability.Dexterity),
    Stealth("stealth", Ability.Dexterity),
    Survival("survival", Ability.Wisdom),
    ;

    companion object {
        /** The skill with this [id], or null. */
        fun fromId(id: String): Skill? = entries.firstOrNull { it.id == id }
    }
}

/** How much of the proficiency bonus a check adds. */
enum class ProficiencyLevel {
    None,

    /** Half the bonus, from features such as Jack of All Trades (rounded down unless the feature says up). */
    Half,
    Proficient,

    /** Twice the bonus. */
    Expertise,
    ;

    /** The bonus this level adds for a character with [proficiencyBonus]. */
    fun bonus(
        proficiencyBonus: Int,
        roundHalfUp: Boolean = false,
    ): Int =
        when (this) {
            None -> 0
            Half -> if (roundHalfUp) (proficiencyBonus + 1) / 2 else proficiencyBonus / 2
            Proficient -> proficiencyBonus
            Expertise -> 2 * proficiencyBonus
        }
}
